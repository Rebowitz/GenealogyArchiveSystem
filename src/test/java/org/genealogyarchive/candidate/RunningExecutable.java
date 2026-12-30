package org.genealogyarchive.candidate;

import org.genealogyarchive.data.ownership.MaintenanceRefused;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

/**
 * Finding 100-03: the package this process runs, found by where its own classes were loaded from and by nothing that is configured. Its
 * content is taken when the process begins, and the file has to be the same whenever it is relied on.
 */
final class RunningExecutable {

    private final Path file;
    private final String sha256;

    private RunningExecutable(Path file, String sha256) {
        this.file = file;
        this.sha256 = sha256;
    }

    /** @throws MaintenanceRefused if this process does not run from one file whose content can be read */
    static RunningExecutable capture() {
        return of(RunningExecutable.class);
    }

    static RunningExecutable of(Class<?> loaded) {
        String from;
        try {
            from = loaded.getProtectionDomain().getCodeSource().getLocation().toString().replace(" ", "%20");
        } catch (RuntimeException e) {
            throw new MaintenanceRefused("The executable of this process is not identified: its classes do not say where they are from", e);
        }
        try {
            // Where it really is: the way it was started may go through a link or a short name.
            Path file = containing(from).toRealPath();
            if (!Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                throw new MaintenanceRefused("The executable of this process is not identified: " + file + " is not one package file");
            }
            return new RunningExecutable(file, ProtectedFiles.sha256(file));
        } catch (IOException | IllegalArgumentException e) {
            throw new MaintenanceRefused("The executable of this process is not identified: " + from, e);
        }
    }

    /** {@code file:<jar>}, or the package around the classes of a Spring Boot application, {@code jar:nested:<jar>/!<classes>!/}. */
    static Path containing(String location) {
        if (location.startsWith("jar:nested:")) {
            int end = location.indexOf("/!");
            if (end < 0) {
                throw new IllegalArgumentException(location);
            }
            return Path.of(URI.create("file:" + location.substring("jar:nested:".length(), end)));
        }
        if (location.startsWith("jar:file:")) {
            return Path.of(URI.create(location.substring("jar:".length(), location.indexOf("!/"))));
        }
        return Path.of(URI.create(location));
    }

    Path file() {
        return file;
    }

    /** @throws MaintenanceRefused if the file is no longer what this process began with */
    String sha256() {
        String now;
        try {
            now = ProtectedFiles.sha256(file);
        } catch (IOException e) {
            throw new MaintenanceRefused("The executable of this process, " + file + ", cannot be read any more", e);
        }
        if (!now.equals(sha256)) {
            throw new MaintenanceRefused("The executable of this process, " + file + ", was replaced while it runs");
        }
        return now;
    }
}
