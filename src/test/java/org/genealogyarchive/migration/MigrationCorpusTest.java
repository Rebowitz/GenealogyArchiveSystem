package org.genealogyarchive.migration;

import org.genealogyarchive.migration.MigrationCorpus.CorpusRefusedException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Gate C increment C13: which migration files offline maintenance may use at all. */
class MigrationCorpusTest {

    private static final String NAME = "V0001__one.sql";

    @TempDir
    Path temp;

    private static byte[] utf8(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static MigrationCorpus admit(String text) {
        return MigrationCorpus.admit(Map.of(NAME, MigrationCorpus.sha256(utf8(text))), Map.of(NAME, utf8(text)));
    }

    @Test
    void theProductAndCandidateMigrationsAreAdmitted() throws Exception {
        Map<String, byte[]> files = new TreeMap<>();
        for (String dir : new String[] {"src/main/resources/db/migration", "src/test/resources/db/architecture-c"}) {
            try (Stream<Path> all = Files.list(Path.of(dir))) {
                for (Path f : all.toList()) {
                    files.put(f.getFileName().toString(), Files.readAllBytes(f));
                }
            }
        }
        Map<String, String> approved = new TreeMap<>();
        files.forEach((n, b) -> approved.put(n, MigrationCorpus.sha256(b)));
        MigrationCorpus corpus = MigrationCorpus.admit(approved, files);
        assertThat(corpus.lastVersion()).isEqualTo("0028");
        assertThat(corpus.placeholders()).hasSize(12);
        assertThat(corpus.versionUsing("gas_receipt_id")).isEqualTo("0028");
        assertThat(corpus.resources().getResources("V", new String[] {".sql"})).hasSize(28);
        assertThat(corpus.resources().getResources("beforeMigrate", new String[] {".sql"})).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "COPY t FROM STDIN;", "copy t to program 'x';", "COMMIT;", "BEGIN;", "START TRANSACTION;", "ROLLBACK;", "SAVEPOINT a;", "END;",
            "PREPARE TRANSACTION 'x';", "SET search_path = x;", "SET LOCAL standard_conforming_strings = off;", "RESET ALL;", "CALL p();",
            "VACUUM;", "CREATE INDEX CONCURRENTLY i ON t (a);", "CREATE UNIQUE INDEX CONCURRENTLY i ON t (a);", "DROP INDEX CONCURRENTLY i;",
            "ALTER SYSTEM SET a = 1;", "ALTER TYPE t ADD VALUE 'x';", "CREATE DATABASE d;", "DROP DATABASE d;", "ALTER ROLE r LOGIN;",
            "GRANT SELECT ON t TO r;", "REINDEX TABLE t;", "LOCK TABLE t;", "\\connect x", "\\i other.sql", "SELECT 1", "/* COMMIT; */ SELECT 1;",
            "SELECT 'open;", "SELECT $$open;", "SELECT E'a\\'; COMMIT; --';\nCOMMIT;", "SELECT 'a''b'; COMMIT;", "SELECT $a$ ; $a$; COMMIT;",
            "SELECT U&'x';", "SELECT 1; -- end\nCOMMIT;"})
    void whatMayNotRunInAMigrationIsRefused(String text) {
        assertThatThrownBy(() -> admit(text)).isInstanceOf(CorpusRefusedException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"SELECT 'COMMIT; COPY';", "-- COMMIT;\nSELECT 1;", "SELECT $x$ COMMIT; $$ $x$;", "DO $$ BEGIN PERFORM 1; END $$;",
            "SELECT E'a\\'; COMMIT;';", "SELECT \"a;b\" FROM t;", "INSERT INTO t VALUES ('${gas_a}');"})
    void theSameWordsInsideALiteralBodyOrCommentAreNot(String text) {
        assertThat(admit(text).lastVersion()).isEqualTo("0001");
    }

    @Test
    void onlyTheApprovedNamesAndBytesAreAdmitted() {
        byte[] sql = utf8("SELECT 1;");
        String digest = MigrationCorpus.sha256(sql);
        assertThatThrownBy(() -> MigrationCorpus.admit(Map.of(NAME, digest), Map.of(NAME, utf8("SELECT 2;")))).hasMessageContaining("content");
        assertThatThrownBy(() -> MigrationCorpus.admit(Map.of(NAME, digest), Map.of())).hasMessageContaining("approved");
        assertThatThrownBy(() -> MigrationCorpus.admit(Map.of(), Map.of())).hasMessageContaining("approved");
        for (String other : new String[] {"R__one.sql", "beforeMigrate.sql", "V0001__one.sql.conf", "V1__one.sql", "U0001__one.sql", "V0002__one.sql"}) {
            assertThatThrownBy(() -> MigrationCorpus.admit(Map.of(other, digest), Map.of(other, sql))).as(other).isInstanceOf(CorpusRefusedException.class);
        }
        assertThatThrownBy(() -> MigrationCorpus.admit(Map.of(NAME, digest, "V0001__two.sql", digest), Map.of(NAME, sql, "V0001__two.sql", sql)))
                .isInstanceOf(CorpusRefusedException.class);
        assertThatThrownBy(() -> admit("\uFEFFSELECT 1;")).hasMessageContaining("byte order mark");
        byte[] latin = {'S', (byte) 0xE9};
        assertThatThrownBy(() -> MigrationCorpus.admit(Map.of(NAME, MigrationCorpus.sha256(latin)), Map.of(NAME, latin))).hasMessageContaining("UTF-8");
    }

    @Test
    void onlyHexadecimalTextIsSubstitutedForExactlyTheNamesUsed() {
        MigrationCorpus corpus = admit("SELECT '${gas_a}';");
        corpus.requireValues(Map.of("gas_a", "00ff"));
        for (Map<String, String> values : java.util.List.of(Map.of("gas_a", "'; COMMIT; --"), Map.of("gas_a", "0"), Map.<String, String>of(),
                Map.of("gas_a", "00", "gas_b", "00"))) {
            assertThatThrownBy(() -> corpus.requireValues(values)).isInstanceOf(CorpusRefusedException.class);
        }
    }

    /** What is executed is what was authenticated: a file found twice is refused, and one changed afterwards is not read again. */
    @Test
    void eachFileComesFromOnePlaceAndIsReadOnce() throws Exception {
        Path a = Files.createDirectories(temp.resolve("a/m"));
        Path b = Files.createDirectories(temp.resolve("b/m"));
        Files.writeString(a.resolve(NAME), "SELECT 1;");
        Map<String, String> approved = Map.of(NAME, MigrationCorpus.sha256(utf8("SELECT 1;")));
        try (URLClassLoader loader = new URLClassLoader(new URL[] {temp.resolve("a").toUri().toURL(), temp.resolve("b").toUri().toURL()}, null)) {
            MigrationCorpus corpus = MigrationCorpus.read(approved, loader, "m/");
            Files.writeString(a.resolve(NAME), "SELECT 2;");
            try (var reader = corpus.resources().getResource(NAME).read()) {
                assertThat(reader.transferTo(java.io.Writer.nullWriter())).isEqualTo(9);
            }
            try (var reader = new java.io.BufferedReader(corpus.resources().getResource(NAME).read())) {
                assertThat(reader.readLine()).isEqualTo("SELECT 1;");
            }
            assertThatThrownBy(() -> MigrationCorpus.read(approved, loader, "m/")).hasMessageContaining("content");
            Files.writeString(b.resolve(NAME), "SELECT 1;");
            assertThatThrownBy(() -> MigrationCorpus.read(approved, loader, "m/")).hasMessageContaining("2 times");
        }
    }

    /** What a pending exit is bound to (finding 94-01): any other content or name is another target. */
    @Test
    void a95_01_theDigestIdentifiesNamesAndContent() {
        String digest = admit("SELECT 1;").digest();
        assertThat(admit("SELECT 1;").digest()).isEqualTo(digest).matches("[0-9a-f]{64}");
        assertThat(admit("SELECT 2;").digest()).isNotEqualTo(digest);
        String other = "V0001__another_name.sql";
        assertThat(MigrationCorpus.admit(Map.of(other, MigrationCorpus.sha256(utf8("SELECT 1;"))), Map.of(other, utf8("SELECT 1;"))).digest()).isNotEqualTo(digest);
        assertThatThrownBy(() -> admit("SELECT 1;").versionUsing("absent")).isInstanceOf(MigrationCorpus.CorpusRefusedException.class);
    }
}
