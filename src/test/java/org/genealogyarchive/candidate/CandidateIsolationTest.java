package org.genealogyarchive.candidate;

import org.genealogyarchive.migration.MigrationCorpus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Gate C increment C14 (D4-51D): the ordinary product has nothing of the candidate, and the candidate's package has nothing of the fixtures. */
class CandidateIsolationTest {

    private static final Path PRODUCT = Path.of("target/classes");
    private static final Path TESTS = Path.of("target/test-classes");

    private static List<String> files(Path root) throws IOException {
        try (Stream<Path> s = Files.walk(root)) {
            return s.filter(Files::isRegularFile).map(f -> root.relativize(f).toString().replace('\\', '/')).toList();
        }
    }

    @Test
    void c14_iso_theProductHasNeitherTheCandidateNorItsMigrationNorAWayToIt() throws IOException {
        List<String> product = files(PRODUCT);
        for (String type : CandidatePackage.TYPES) {
            assertThat(TESTS.resolve("org/genealogyarchive/" + type + ".class")).as("positive control").exists();
            assertThat(product).noneMatch(f -> f.startsWith("org/genealogyarchive/" + type));
        }
        assertThat(product).doesNotContainAnyElementsOf(CandidatePackage.RESOURCES).noneMatch(f -> f.contains("candidate"));
        for (String f : files(Path.of("src/main"))) {
            assertThat(Files.readString(Path.of("src/main", f), StandardCharsets.ISO_8859_1)).as(f)
                    .doesNotContain("genealogyarchive.candidate", "CandidateProcesses", "gas-disposable-fixture", "candidate.properties");
        }
        for (Path outside : List.of(Path.of("deploy"), Path.of("config"), Path.of("pom.xml"))) {
            try (Stream<Path> s = Files.walk(outside)) {
                for (Path f : s.filter(Files::isRegularFile).toList()) {
                    assertThat(Files.readString(f, StandardCharsets.ISO_8859_1)).as(f.toString()).doesNotContain("genealogyarchive.candidate", "CandidatePackage");
                }
            }
        }
    }

    /** The approval is a file of its own; it is not derived from what it approves. */
    @Test
    void c14_iso_theCorpusApprovalNamesTheProductsMigrationsAndTheCandidates() throws IOException {
        TreeSet<String> expected = new TreeSet<>();
        for (Path dir : List.of(Path.of("src/main/resources/db/migration"), Path.of("src/test/resources/db/architecture-c"))) {
            for (String f : files(dir)) {
                expected.add(MigrationCorpus.sha256(Files.readAllBytes(dir.resolve(f))) + "  " + f);
            }
        }
        assertThat(expected).hasSize(27);
        assertThat(Files.readAllLines(Path.of("src/test/resources/candidate/corpus.sha256"))).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void c14_iso_thePackageIsTheUnchangedProductPlusTheNamedClasses(@TempDir Path temp) throws IOException {
        Path product = temp.resolve("product.jar");
        Manifest m = new Manifest();
        m.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        m.getMainAttributes().put(new Attributes.Name("Start-Class"), "the.Product");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(product), m)) {
            out.putNextEntry(new JarEntry("BOOT-INF/classes/a.txt"));
            out.write("unchanged".getBytes(StandardCharsets.UTF_8));
            out.closeEntry();
        }
        Path target = temp.resolve("candidate.jar");
        CandidatePackage.write(product, TESTS, target);
        TreeSet<String> references = new TreeSet<>();
        TreeSet<String> classes = new TreeSet<>();
        try (JarFile jar = new JarFile(target.toFile())) {
            assertThat(jar.getManifest().getMainAttributes().getValue("Start-Class")).isEqualTo(CandidateMain.class.getName());
            assertThat(new String(jar.getInputStream(jar.getEntry("BOOT-INF/classes/a.txt")).readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("unchanged");
            Pattern type = Pattern.compile("org/genealogyarchive/[A-Za-z0-9_/$]+");
            for (JarEntry e : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                classes.add(e.getName().replace("BOOT-INF/classes/", "").replace(".class", ""));
                Matcher found = type.matcher(new String(jar.getInputStream(e).readAllBytes(), StandardCharsets.ISO_8859_1));
                while (found.find()) {
                    references.add(found.group());
                }
            }
        }
        assertThat(classes).hasSizeGreaterThan(CandidatePackage.TYPES.size())
                .noneMatch(c -> c.matches(".*/(Fixture|CandidateFixture|CandidateServices|testsupport).*"));
        // Everything they refer to is the product's or packaged with them, so no fixture or fault is reachable.
        assertThat(references).isNotEmpty().allSatisfy(r -> assertThat(classes.contains(r) || Files.exists(PRODUCT.resolve(r + ".class"))
                || Files.isDirectory(PRODUCT.resolve(r))).as(r).isTrue());
    }
}
