package org.genealogyarchive.data.ownership;

import org.genealogyarchive.migration.MigrationCorpus;
import org.genealogyarchive.migration.SchemaMigrator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C4, control 15 (D4-51D), extended to the C5 candidate control migration: the development-only schema is outside the product migration corpus, in the
 * sources and in the compiled product. The packaged JAR and the database side are checked by {@code C4EffectOwnershipIT},
 * and the code dependencies by {@code ArchitectureTest}.
 */
class OwnershipIsolationTest {

    static final String DEVELOPMENT_LOCATION = CandidateControlMigration.LOCATION;
    static final String DEVELOPMENT_MIGRATION = CandidateControlMigration.FILE;
    /** Names that exist only in the development schema. */
    static final List<String> DEVELOPMENT_NAMES = List.of("effect_owner", "effect_interval", "installation_state",
            "maintenance_receipt");

    private static final Path MAIN = Path.of("src/main");
    private static final Path PRODUCT_CLASSES = Path.of("target/classes");
    private static final Path PEOPLE_MIGRATION = MAIN.resolve("resources/db/migration/V0026__people.sql");
    private static final String PEOPLE_MIGRATION_SHA256 = "fd490a8cf0daf41bd1ff03a8cdcd33facf90b54cf6e3e44ff84da587157e8e74";
    /** The two comments of that migration, by their lines. */
    private static final Map<Integer, String> PLANNED = Map.of(
            7, "-- Not here, because later work packages own them: the Mention reference of a Name's provenance (V0028, with the",
            8, "-- mention table), and the restriction protocol with its deferred invariant triggers (V0028, WP5).");

    @Test
    void c4_15_theProductMigrationCorpusIsUnchangedAndHasNoOwnershipSchema() throws IOException {
        for (Path root : List.of(MAIN.resolve("resources/db"), PRODUCT_CLASSES.resolve("db"))) {
            List<Path> files = files(root);
            assertThat(files).as("only the product migration directory").allMatch(f -> f.getParent().equals(root.resolve("migration")));
            assertThat(files.stream().map(f -> f.getFileName().toString().substring(0, 5)).sorted())
                    .as("V0001 to V0027 exactly").isEqualTo(IntStream.rangeClosed(1, 27).mapToObj("V%04d"::formatted).toList());
            for (Path f : files) {
                assertThat(Files.readString(f, StandardCharsets.UTF_8)).as(f.toString()).doesNotContain(DEVELOPMENT_NAMES);
            }
        }
    }

    @Test
    void c4_15_noProductFileCarriesOrNamesTheDevelopmentSchema() throws IOException {
        assertThat(files(PRODUCT_CLASSES)).noneMatch(f -> f.toString().contains("architecture-c")
                || f.getFileName().toString().equals(DEVELOPMENT_MIGRATION));
        scan(Path.of(""));
    }

    /** Every product file below {@code repository}; the controls below use copies. */
    private static void scan(Path repository) throws IOException {
        Path ownership = repository.resolve(MAIN).resolve("java/org/genealogyarchive/data/ownership");
        for (Path f : files(repository.resolve(MAIN))) {
            byte[] content = Files.readAllBytes(f);
            String text = new String(content, StandardCharsets.ISO_8859_1);
            if (f.equals(repository.resolve(PEOPLE_MIGRATION)) && PEOPLE_MIGRATION_SHA256.equals(MigrationCorpus.sha256(content))) {
                text = withoutThePlannedNumber(text);
            }
            assertThat(text).as(f.toString()).doesNotContain("db/architecture-c", "V9200", "V0028");
            if (!f.startsWith(ownership)) {
                assertThat(text).as(f + " must not name the ownership schema").doesNotContain(DEVELOPMENT_NAMES);
            }
        }
    }

    /**
     * V0026 is applied and its bytes stay. Two of its comments give the number that the plan has for the later Mentions migration.
     * They are excused in this one file with these bytes, at their lines, and nowhere else (finding 115-03).
     */
    private static String withoutThePlannedNumber(String people) {
        List<String> lines = new ArrayList<>(people.lines().toList());
        PLANNED.forEach((line, comment) -> {
            assertThat(lines.get(line - 1)).as("line " + line).isEqualTo(comment);
            lines.set(line - 1, comment.replace("V0028", ""));
        });
        return String.join("\n", lines);
    }

    /** A source tree of its own with V0026 as it is, then changed by {@code change}, and one more file unless {@code other} is null. */
    private static Path copy(Path temp, UnaryOperator<String> change, String other, String content) throws IOException {
        Path people = temp.resolve(PEOPLE_MIGRATION);
        Files.createDirectories(people.getParent());
        Files.writeString(people, change.apply(Files.readString(PEOPLE_MIGRATION, StandardCharsets.UTF_8)), StandardCharsets.UTF_8);
        if (other != null) {
            Path f = temp.resolve(other);
            Files.createDirectories(f.getParent());
            Files.writeString(f, content, StandardCharsets.UTF_8);
        }
        return temp;
    }

    private static void rejected(Path repository, String file, String what) {
        assertThatThrownBy(() -> scan(repository)).isInstanceOf(AssertionError.class).hasMessageContaining(Path.of(file).getFileName().toString())
                .hasMessageContaining(what);
    }

    @Test
    void c4_15_theAppliedPeopleMigrationIsAcceptedUnchanged(@TempDir Path temp) throws IOException {
        assertThat(MigrationCorpus.sha256(Files.readAllBytes(PEOPLE_MIGRATION))).isEqualTo(PEOPLE_MIGRATION_SHA256);
        scan(copy(temp, s -> s, null, null));
    }

    @Test
    void c4_15_anotherMentionOfTheNumberInThePeopleMigrationIsRejected(@TempDir Path temp) throws IOException {
        rejected(copy(temp, s -> s + "-- V0028\n", null, null), PEOPLE_MIGRATION.toString(), "V0028");
    }

    /** Each of the two texts still stands there once, but one of them in a statement. */
    @Test
    void c4_15_theNumberMovedIntoAStatementIsRejected(@TempDir Path temp) throws IOException {
        String tail = "invariant triggers (V0028, WP5).\n";
        Path repository = copy(temp, s -> s.replace(tail, "invariant triggers.\n") + "SELECT '" + tail + "';\n", null, null);
        assertThat(Files.readString(repository.resolve(PEOPLE_MIGRATION))).containsOnlyOnce(tail).containsOnlyOnce("provenance (V0028, with the\n");
        rejected(repository, PEOPLE_MIGRATION.toString(), "V0028");
    }

    /** The same bytes under a path that only ends like that of the migration. */
    @Test
    void c4_15_aFileWithASimilarPathIsNotExcused(@TempDir Path temp) throws IOException {
        String similar = "src/main/resources/other/db/migration/V0026__people.sql";
        rejected(copy(temp, s -> s, similar, Files.readString(PEOPLE_MIGRATION, StandardCharsets.UTF_8)), similar, "V0028");
    }

    @Test
    void c4_15_theControlSchemaItselfIsRejected(@TempDir Path temp) throws IOException {
        String control;
        try (InputStream in = OwnershipIsolationTest.class.getResourceAsStream("/db/architecture-c/" + DEVELOPMENT_MIGRATION)) {
            control = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        String file = "src/main/resources/db/migration/V0030__later.sql";
        rejected(copy(temp.resolve("file"), s -> s, file, control), file, "effect_owner");
        rejected(copy(temp.resolve("appended"), s -> s + control, null, null), PEOPLE_MIGRATION.toString(), "effect_owner");
    }

    @Test
    void c4_15_theDevelopmentLocationIsNotReachedFromTheProductLocation() {
        assertThat(SchemaMigrator.DEFAULT_LOCATION).isEqualTo("classpath:db/migration");
        assertThat(DEVELOPMENT_LOCATION).as("migration locations are scanned recursively")
                .doesNotStartWith(SchemaMigrator.DEFAULT_LOCATION);
        assertThat(getClass().getResource("/db/architecture-c/" + DEVELOPMENT_MIGRATION)).as("positive control").isNotNull();
        assertThat(getClass().getResource("/db/migration/" + DEVELOPMENT_MIGRATION)).isNull();
    }

    private static List<Path> files(Path root) throws IOException {
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(Files::isRegularFile).toList();
        }
    }
}
