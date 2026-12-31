package org.genealogyarchive.candidate;

import org.genealogyarchive.data.ownership.MaintenanceRefused;
import org.genealogyarchive.platform.SafeFiles;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

/**
 * Finding 100-01: says which exit is the present one, apart from the {@link AttemptRecord}, whose last entries can be lost without a trace. It
 * is one file next to the installation's settings with one random value. The value is replaced, durably, before an exit begins and before
 * one is ended, whether finished or overtaken by another entry into maintenance, and each time before anything else happens. So an exit in
 * the record is the present one only if it carries the value found here. If the file is missing or different, nobody may go on with
 * the exit, and complete maintenance is needed.
 *
 * <p>Neither file shows that the whole server was restored to an earlier state. After that, complete maintenance is always needed.
 */
final class ExitWitness {

    static final String FILE_NAME = "maintenance-exit";

    private final Path file;

    ExitWitness(Path directory) {
        this.file = directory.resolve(FILE_NAME);
    }

    /** @return the new value; every exit noted so far has ended */
    String renew() {
        String value = UUID.randomUUID().toString();
        Path next = file.resolveSibling(FILE_NAME + ".new");
        try {
            Files.deleteIfExists(next);
            try (FileChannel out = FileChannel.open(next, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                ProtectedFiles.write(out, ByteBuffer.wrap(value.getBytes(StandardCharsets.US_ASCII)));
                out.force(true);
            }
            SafeFiles.withSharingRetry(() -> Files.move(next, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING),
                    e -> { }); // no operation owns this file
            SafeFiles.flushDirectory(file.getParent());
        } catch (IOException e) {
            throw new MaintenanceRefused("Which exit is the present one could not be recorded in " + file, e);
        }
        return value;
    }

    boolean names(String value) {
        try {
            if (Files.notExists(file, LinkOption.NOFOLLOW_LINKS)) {
                return false;
            }
            SafeFiles.requirePlainFile(file);
            return Files.readString(file, StandardCharsets.US_ASCII).equals(value);
        } catch (IOException e) {
            throw new MaintenanceRefused("Which exit is the present one cannot be read from " + file, e);
        }
    }
}
