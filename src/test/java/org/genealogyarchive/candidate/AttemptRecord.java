package org.genealogyarchive.candidate;

import org.genealogyarchive.data.ownership.BackendId;
import org.genealogyarchive.data.ownership.MaintenanceHost.Attempted;
import org.genealogyarchive.data.ownership.MaintenanceHost.Exit;
import org.genealogyarchive.data.ownership.MaintenanceHost.Reopening;
import org.genealogyarchive.data.ownership.MaintenanceRefused;
import org.genealogyarchive.migration.MigrationCorpus;
import org.genealogyarchive.platform.SafeFiles;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

/**
 * The host's own record of maintenance attempts (contract s.7.4): one file, only ever appended to, locked by one process from its opening
 * until that process ends. Each entry is forced to the disk before the call returns, and carries the digest of itself together
 * with all entries before it.
 *
 * <p>An end that is not a complete entry can only be the note a former process was writing when it ended. Nothing it was about to
 * do had begun, so it is cut off. Any other entry that does not have its digest means that the record cannot be relied on: refused.
 * It holds no secret. That whole entries are missing at the end, or that the file is new because the former one is gone, cannot be seen from the
 * file itself. So an exit found in it gives authority only if the {@link ExitWitness}, a separate file elsewhere, names the same one.
 */
final class AttemptRecord {

    static final String FILE_NAME = "attempts";
    /** For good: closing any channel to the file would release the lock on Linux. */
    private static final List<AttemptRecord> HELD = new ArrayList<>();

    /** A byte that never exists: on Windows, nobody could read what is locked, not even to look at the record or to back it up. */
    private static final long LOCKED = Long.MAX_VALUE - 1;

    private final Path file;
    private final FileChannel channel;
    private final FileLock lock;
    private String digest = "";
    private boolean failed;
    private final Set<BackendId> sessions = new HashSet<>();
    private final Map<UUID, Attempted> transitions = new HashMap<>();
    private Exit exit;
    /** What the witness said when {@link #exit} began. */
    private String exitValue;
    private final ExitWitness witness;

    private AttemptRecord(Path file, FileChannel channel, FileLock lock, ExitWitness witness) {
        this.witness = witness;
        this.file = file;
        this.channel = channel;
        this.lock = lock;
    }

    /** @throws MaintenanceRefused if another process has it, or it is damaged */
    static AttemptRecord hold(Path directory, ExitWitness witness) {
        Path file = directory.resolve(FILE_NAME);
        try {
            SafeFiles.requirePlainDirectory(directory);
            boolean created = !Files.exists(file, LinkOption.NOFOLLOW_LINKS);
            FileChannel channel = FileChannel.open(file, Set.of(StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE,
                    LinkOption.NOFOLLOW_LINKS));
            FileLock lock;
            try {
                lock = channel.tryLock(LOCKED, 1, false);
            } catch (OverlappingFileLockException e) {
                lock = null; // this process has it already, through another channel, which has to stay open; so does this one
            }
            AttemptRecord record = new AttemptRecord(file, channel, lock, witness);
            HELD.add(record);
            if (lock == null) {
                throw new MaintenanceRefused("The attempt record is in use by another maintenance run");
            }
            if (created) {
                channel.force(true);
                SafeFiles.flushDirectory(directory);
            }
            record.load();
            return record;
        } catch (IOException e) {
            throw new MaintenanceRefused("The attempt record " + file + " is not usable: " + e.getMessage(), e);
        }
    }

    private void load() throws IOException {
        ByteBuffer all = ByteBuffer.allocate(Math.toIntExact(channel.size()));
        while (all.hasRemaining() && channel.read(all, all.position()) >= 0) {
            // completely
        }
        String text = new String(all.array(), 0, all.position(), StandardCharsets.US_ASCII);
        int complete = text.lastIndexOf('\n') + 1;
        for (String line : text.substring(0, complete).lines().toList()) {
            int space = line.lastIndexOf(' ');
            String entry = space < 0 ? line : line.substring(0, space);
            String expected = MigrationCorpus.sha256((digest + entry).getBytes(StandardCharsets.US_ASCII));
            if (space < 0 || !line.substring(space + 1).equals(expected)) {
                throw new MaintenanceRefused("The attempt record " + file + " is damaged");
            }
            digest = expected;
            apply(entry.split(" ", -1));
        }
        if (complete < text.length()) {
            channel.truncate(complete);
            channel.force(true);
        }
        channel.position(complete);
    }

    private void append(String kind, String... fields) {
        if (failed || !lock.isValid()) {
            throw new MaintenanceRefused("The attempt record can no longer be written by this process");
        }
        String entry = kind + " " + String.join(" ", fields);
        String next = MigrationCorpus.sha256((digest + entry).getBytes(StandardCharsets.US_ASCII));
        try {
            ProtectedFiles.write(channel, ByteBuffer.wrap((entry + " " + next + "\n").getBytes(StandardCharsets.US_ASCII)));
            channel.force(true);
        } catch (IOException e) {
            failed = true; // what is in the file now is not known; the next process reads it
            throw new MaintenanceRefused("The attempt record " + file + " could not be written durably", e);
        }
        digest = next;
        apply(entry.split(" ", -1));
    }

    private void apply(String[] f) {
        try {
            switch (f[0]) {
                case "SESSION" -> sessions.add(new BackendId(Integer.parseInt(f[1]), Instant.parse(f[2])));
                case "TRANSITION" -> {
                    Attempted t = new Attempted(UUID.fromString(f[1]), UUID.fromString(f[2]), f[3], map(f[4]), map(f[5]), map(f[6]), map(f[7]));
                    transitions.put(t.receiptId(), t);
                    if (t.kind().equals("READY")) {
                        exit = new Exit(t, Set.of());
                        exitValue = f[8];
                    }
                }
                case "REOPENED" -> {
                    Set<Reopening> done = new HashSet<>(exit.done());
                    done.add(Reopening.valueOf(f[1]));
                    exit = new Exit(exit.ready(), done);
                }
                case "CLOSED" -> exit = null;
                default -> throw new IllegalArgumentException(f[0]);
            }
        } catch (RuntimeException e) {
            throw new MaintenanceRefused("The attempt record " + file + " has an entry that is not understood", e);
        }
    }

    void session(BackendId backend) {
        append("SESSION", String.valueOf(backend.pid()), backend.startedAt().toString());
    }

    void transition(Attempted t) {
        append("TRANSITION", t.receiptId().toString(), t.attemptId().toString(), t.kind(), text(t.before()), text(t.after()), text(t.receipt()),
                text(t.target()), t.kind().equals("READY") ? witness.renew() : "-");
    }

    void reopened(Reopening action) {
        if (exit().isEmpty()) {
            throw new MaintenanceRefused("No exit is pending");
        }
        append("REOPENED", action.name());
    }

    /** First at the witness, and there also if this record knows of no exit: one that it lost ends as well. */
    void closeExit() {
        witness.renew();
        if (exit != null) {
            append("CLOSED", "-");
        }
    }

    Set<BackendId> sessions() {
        return Set.copyOf(sessions);
    }

    Optional<Attempted> transition(UUID receiptId) {
        return Optional.ofNullable(transitions.get(receiptId));
    }

    /** The exit begun last, if it is established to be the present one. */
    Optional<Exit> exit() {
        return Optional.ofNullable(exit).filter(e -> witness.names(exitValue));
    }

    /** {@code key:value,...}, both in Base64; "-" if empty. */
    private static String text(Map<String, String> values) {
        List<String> all = new ArrayList<>();
        new TreeMap<>(values).forEach((k, v) -> all.add(encode(k) + ":" + encode(v)));
        return all.isEmpty() ? "-" : String.join(",", all);
    }

    private static Map<String, String> map(String text) {
        Map<String, String> values = new HashMap<>();
        if (!text.equals("-")) {
            Arrays.stream(text.split(",")).map(e -> e.split(":", -1)).forEach(e -> values.put(decode(e[0]), decode(e[1])));
        }
        return values;
    }

    private static String encode(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    private static String decode(String s) {
        return new String(Base64.getDecoder().decode(s), StandardCharsets.UTF_8);
    }
}
