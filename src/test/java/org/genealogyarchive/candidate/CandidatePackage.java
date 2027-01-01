package org.genealogyarchive.candidate;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.jar.Attributes;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import java.util.stream.Stream;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Makes the candidate's application file for the disposable installed-service tests: the product's file as it was built, plus the test
 * classes named here, with another entry point. The product's own file is only read. Nothing builds this for a release.
 *
 * <p>Arguments: the product's file, the test classes' directory, the file to write.
 */
public final class CandidatePackage {

    private static final String CLASSES = "BOOT-INF/classes/";
    private static final String BASE = "org/genealogyarchive/";
    /** With their nested classes. Fixtures, faults and synthetic identities are not among them. */
    static final List<String> TYPES = List.of("candidate/AttemptRecord", "candidate/Candidate", "candidate/CandidateCorpus",
            "candidate/CandidateInstallation", "candidate/CandidateMain", "candidate/CandidateRefused", "candidate/CandidateRuntime",
            "candidate/DisposableFixture", "candidate/EffectsInProgress", "candidate/ExitWitness", "candidate/HostActions", "candidate/InstalledMaintenanceHost",
            "candidate/ProtectedFiles", "candidate/Proxies", "candidate/RunningExecutable", "boot/CandidateProcesses", "data/ownership/OwnedOperationEffects",
            "platform/installation/CandidateMechanisms");
    static final List<String> RESOURCES = List.of("candidate/corpus.sha256", "db/architecture-c/V0027__architecture_c_control_schema.sql");

    private CandidatePackage() {
    }

    public static void main(String[] args) throws IOException {
        write(Path.of(args[0]), Path.of(args[1]), Path.of(args[2]));
    }

    static void write(Path product, Path testClasses, Path target) throws IOException {
        Map<String, Path> added = new TreeMap<>();
        for (String type : TYPES) {
            Path file = testClasses.resolve(BASE + type + ".class");
            String nested = file.getFileName().toString().replace(".class", "$");
            try (Stream<Path> siblings = Files.list(file.getParent())) {
                siblings.filter(f -> f.equals(file) || f.getFileName().toString().startsWith(nested))
                        .forEach(f -> added.put(CLASSES + testClasses.relativize(f).toString().replace('\\', '/'), f));
            }
            if (!added.containsKey(CLASSES + BASE + type + ".class")) {
                throw new IOException(file + " is missing");
            }
        }
        RESOURCES.forEach(r -> added.put(CLASSES + r, testClasses.resolve(r)));
        try (JarFile in = new JarFile(product.toFile()); ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(target))) {
            Manifest manifest = in.getManifest();
            manifest.getMainAttributes().put(new Attributes.Name("Start-Class"), CandidateMain.class.getName());
            ByteArrayOutputStream text = new ByteArrayOutputStream();
            manifest.write(text);
            put(out, JarFile.MANIFEST_NAME, text.toByteArray(), false);
            for (var e : (Iterable<java.util.jar.JarEntry>) in.stream()::iterator) {
                if (e.getName().equals(JarFile.MANIFEST_NAME)) {
                    continue;
                }
                if (added.containsKey(e.getName())) {
                    throw new IOException("The product contains " + e.getName());
                }
                try (InputStream content = in.getInputStream(e)) {
                    // The nested libraries are read in place, so they have to stay uncompressed.
                    put(out, e.getName(), content.readAllBytes(), e.getMethod() == ZipEntry.STORED);
                }
            }
            for (var e : added.entrySet()) {
                put(out, e.getKey(), Files.readAllBytes(e.getValue()), false);
            }
        }
    }

    private static void put(ZipOutputStream out, String name, byte[] content, boolean stored) throws IOException {
        ZipEntry e = new ZipEntry(name);
        if (stored) {
            CRC32 crc = new CRC32();
            crc.update(content);
            e.setMethod(ZipEntry.STORED);
            e.setSize(content.length);
            e.setCrc(crc.getValue());
        }
        out.putNextEntry(e);
        out.write(content);
        out.closeEntry();
    }
}
