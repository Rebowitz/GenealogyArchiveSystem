package org.genealogyarchive.candidate;

import org.genealogyarchive.config.InstallationConfig;
import org.genealogyarchive.config.InstallationConfigLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

/**
 * What an installation of the candidate is configured to be: the product's installation file, and next to it
 * {@value #FILE_NAME} with what the product has no setting for. There is no default for any value of it.
 *
 * @param expectedArchiveId empty until the bootstrap or the transition has written it
 */
public record CandidateInstallation(InstallationConfig config, Path file, String installationId, Optional<UUID> expectedArchiveId, Path fence) {

    public static final String FILE_NAME = "candidate.properties";
    static final String EXPECTED_ARCHIVE = "archive.expectedId";
    private static final Set<String> KEYS = Set.of("installation.id", EXPECTED_ARCHIVE, "fence");

    static CandidateInstallation load(Path configFile, Map<String, String> environment) {
        Path absolute = configFile.toAbsolutePath();
        Path file = absolute.resolveSibling(FILE_NAME);
        Properties p = properties(file, KEYS);
        String expected = p.getProperty(EXPECTED_ARCHIVE);
        try {
            return new CandidateInstallation(InstallationConfigLoader.load(absolute, environment), file, required(p, "installation.id", file),
                    Optional.ofNullable(expected).map(UUID::fromString), Path.of(required(p, "fence", file)));
        } catch (IllegalArgumentException e) {
            throw new CandidateRefused(file + " is not valid", e);
        }
    }

    /** Key and value lines without escapes: a Windows path is written as it is. */
    static Properties properties(Path file, Set<String> allowed) {
        Properties p = new Properties();
        try (Reader in = new java.io.StringReader(Files.readString(file, StandardCharsets.UTF_8).replace("\\", "\\\\"))) {
            p.load(in);
        } catch (IOException e) {
            throw new CandidateRefused(file + " cannot be read", e);
        }
        Set<String> unknown = new TreeSet<>(p.stringPropertyNames());
        unknown.removeAll(allowed);
        if (!unknown.isEmpty()) {
            throw new CandidateRefused(file + " has unknown entries: " + unknown);
        }
        return p;
    }

    static String required(Properties p, String key, Path file) {
        String value = p.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new CandidateRefused(file + " lacks " + key);
        }
        return value.strip();
    }
}
