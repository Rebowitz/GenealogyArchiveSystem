package org.genealogyarchive.data.ownership;

import org.genealogyarchive.migration.SchemaMigrator;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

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
        Path ownership = MAIN.resolve("java/org/genealogyarchive/data/ownership");
        for (Path f : files(MAIN)) {
            String text = Files.readString(f, StandardCharsets.ISO_8859_1);
            if (f.endsWith("db/migration/V0026__people.sql")) {
                // This applied migration, whose bytes stay, gives the plan's number of the later Mentions migration, in these two comments only.
                for (String planned : List.of("provenance (V0028, with the\n", "invariant triggers (V0028, WP5).\n")) {
                    assertThat(text).containsOnlyOnce(planned);
                    text = text.replace(planned, "");
                }
            }
            assertThat(text).as(f.toString()).doesNotContain("db/architecture-c", "V9200", "V0028");
            if (!f.startsWith(ownership)) {
                assertThat(text).as(f + " must not name the ownership schema").doesNotContain(DEVELOPMENT_NAMES);
            }
        }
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
