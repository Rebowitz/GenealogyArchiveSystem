package org.genealogyarchive.candidate;

import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Collection;

/**
 * D4-51D, Assignment 99 s.6: the candidate works only on what a test set up to be thrown away. That is shown by the things themselves,
 * not by a setting: the database has the test prefix in its name and, as its comment, a token that only its DBA can write, and next to
 * each storage root lies a file with the same token. The candidate creates none of these, and has no option to do without them. An archive
 * made by the installers has none.
 */
public final class DisposableFixture {

    public static final String DATABASE_PREFIX = "gas_test_";
    public static final String TOKEN_PREFIX = "gas-disposable-fixture:";
    public static final String FILE_SUFFIX = ".gas-disposable-fixture";

    private DisposableFixture() {
    }

    public static Path witness(Path storageRoot) {
        return storageRoot.resolveSibling(storageRoot.getFileName() + FILE_SUFFIX);
    }

    /** @throws CandidateRefused unless the database and every root are of one disposable fixture; reads only */
    public static void require(DataSource database, Collection<Path> storageRoots) {
        String[] found = JdbcClient.create(database).sql("SELECT current_database(), coalesce(shobj_description(oid, 'pg_database'), '')"
                + " FROM pg_database WHERE datname = current_database()").query((rs, n) -> new String[] {rs.getString(1), rs.getString(2)}).single();
        if (!found[0].startsWith(DATABASE_PREFIX) || !found[1].matches(TOKEN_PREFIX + "[0-9a-f-]{36}")) {
            throw new CandidateRefused("Database " + found[0] + " is not a disposable test database. The candidate is for development only");
        }
        for (Path root : storageRoots) {
            Path witness = witness(root);
            try {
                if (!Files.isRegularFile(witness, LinkOption.NOFOLLOW_LINKS) || !Files.readString(witness, StandardCharsets.UTF_8).strip().equals(found[1])) {
                    throw new CandidateRefused("Storage root " + root + " is not disposable test storage of database " + found[0]);
                }
            } catch (IOException e) {
                throw new CandidateRefused(witness + " cannot be read", e);
            }
        }
    }
}
