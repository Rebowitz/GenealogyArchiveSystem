package org.genealogyarchive.candidate;

import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.platform.SafeFiles;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * D4-51D, Assignment 99 s.6, finding 100-02: the candidate works only on what a test set up to be thrown away. That is shown by the things
 * themselves, not by a setting: the database has the test prefix in its name and, as its comment, a token that only its DBA can write; both
 * roles have it as their comment; and beside each directory in which something is changed lies a file with the same token. A directory
 * is looked at where it really is, whatever links lead there, and none covers another. The candidate creates none of these marks, and has
 * no option to do without them. An archive made by the installers has none.
 */
public final class DisposableFixture {

    public static final String DATABASE_PREFIX = "gas_test_";
    public static final String TOKEN_PREFIX = "gas-disposable-fixture:";
    public static final String FILE_SUFFIX = ".gas-disposable-fixture";

    /** A database, told from one of the same name on another server or restored later, and the token it carries. */
    record Database(String name, String oid, String server, String token) {
    }

    private DisposableFixture() {
    }

    public static Path witness(Path directory) {
        return directory.resolveSibling(directory.getFileName() + FILE_SUFFIX);
    }

    /** The directories in which the ordinary services change something, by what they are for. */
    static Map<String, Path> directories(InstallationConfig config) {
        Map<String, Path> all = new TreeMap<>();
        config.storageRoots().forEach((volume, root) -> all.put("storage root of volume " + volume, root));
        config.files().stagingDirectory().ifPresent(d -> all.put("staging directory", d));
        config.files().cacheDirectory().ifPresent(d -> all.put("cache directory", d));
        return all;
    }

    /** @throws CandidateRefused unless the database and every directory are of one disposable fixture; reads only */
    static void require(DataSource database, Map<String, Path> directories) {
        requireMarked(database(database), directories);
    }

    /** @throws CandidateRefused unless this is a disposable test database */
    static Database database(DataSource database) {
        Database found = identity(database);
        if (!found.name.startsWith(DATABASE_PREFIX) || !found.token.matches(TOKEN_PREFIX + "[0-9a-f-]{36}")) {
            throw new CandidateRefused("Database " + found.name + " is not a disposable test database. The candidate is for development only");
        }
        return found;
    }

    private static Database identity(DataSource database) {
        return JdbcClient.create(database).sql("SELECT current_database(), oid::text, (SELECT system_identifier::text FROM pg_control_system()),"
                + " coalesce(shobj_description(oid, 'pg_database'), '') FROM pg_database WHERE datname = current_database()")
                .query((rs, n) -> new Database(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4))).single();
    }

    /** Roles belong to the whole server, so a role of another installation could be named for a disposable database. */
    static void requireRoles(DataSource database, Database of, Collection<String> roles) {
        for (String role : roles) {
            List<String> comment = JdbcClient.create(database).sql("SELECT coalesce(shobj_description(oid, 'pg_authid'), '') FROM pg_roles WHERE rolname = :r")
                    .param("r", role).query(String.class).list();
            if (!comment.equals(List.of(of.token))) {
                throw new CandidateRefused("Role " + role + " is not a disposable test role of database " + of.name);
            }
        }
    }

    /** @return where each directory really is */
    static Map<String, Path> requireMarked(Database of, Map<String, Path> directories) {
        Map<String, Path> real = new TreeMap<>();
        directories.forEach((what, directory) -> {
            Path found = real(what, directory);
            Path witness = witness(found);
            try {
                if (!Files.isRegularFile(witness, LinkOption.NOFOLLOW_LINKS)
                        || !Files.readString(witness, StandardCharsets.UTF_8).strip().equals(of.token)) {
                    throw new CandidateRefused("The " + what + ", " + found + ", is not disposable test storage of database " + of.name);
                }
            } catch (IOException e) {
                throw new CandidateRefused(witness + " cannot be read", e);
            }
            real.put(what, found);
        });
        return real;
    }

    /** One that does not exist yet is where it would be made. */
    private static Path real(String what, Path directory) {
        Path absolute = directory.toAbsolutePath().normalize();
        try {
            return Files.exists(absolute, LinkOption.NOFOLLOW_LINKS) ? absolute.toRealPath()
                    : absolute.getParent().toRealPath().resolve(absolute.getFileName());
        } catch (IOException | RuntimeException e) {
            throw new CandidateRefused("Where the " + what + ", " + directory + ", really is cannot be established", e);
        }
    }

    /** A link would lead a change of the file somewhere else than its directory. */
    static void requireNoLink(Path file) {
        try {
            if (Files.exists(file, LinkOption.NOFOLLOW_LINKS) && SafeFiles.isLinkOrReparsePoint(file)) {
                throw new CandidateRefused(file + " is a link; what it leads to is not established as disposable");
            }
        } catch (IOException e) {
            throw new CandidateRefused(file + " cannot be examined", e);
        }
    }

    /** Connections to exactly the database that was examined: each is asked before it is given out, whatever the address leads to by then. */
    static DataSource only(DataSource connections, Database expected) {
        return new DelegatingDataSource(connections) {
            @Override
            public Connection getConnection() throws SQLException {
                Connection c = super.getConnection();
                try {
                    Database found = identity(new SingleConnectionDataSource(c, true));
                    if (!found.equals(expected)) {
                        throw new CandidateRefused("The administrative connection leads to " + found + ", not to the examined " + expected);
                    }
                    if (!c.getAutoCommit()) {
                        c.rollback();
                    }
                    return c;
                } catch (RuntimeException | SQLException e) {
                    c.close();
                    throw e;
                }
            }
        };
    }
}
