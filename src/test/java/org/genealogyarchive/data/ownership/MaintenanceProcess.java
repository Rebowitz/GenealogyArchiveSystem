package org.genealogyarchive.data.ownership;

import com.zaxxer.hikari.HikariDataSource;
import org.genealogyarchive.config.InstallationConfig.DatabaseSettings;
import org.genealogyarchive.config.Secret;
import org.genealogyarchive.data.DataSources;
import org.genealogyarchive.platform.installation.TestFence;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Test-only: maintenance in a process of its own, with the real fence on a fixture file and its durable notes in a directory.
 * It reports each action before doing it and stops at the one it is told to, until the test kills it.
 */
final class MaintenanceProcess implements AutoCloseable {

    private final Process process;
    private final BufferedReader out;

    /** @param stopAt the action to stop at, or "-" */
    MaintenanceProcess(C13Harness h, Path state, String request, String stopAt) throws IOException {
        this(h, state, request, stopAt, true);
    }

    /** @param holdsRecord false only to see what the fence excludes by itself */
    MaintenanceProcess(C13Harness h, Path state, String request, String stopAt, boolean holdsRecord) throws IOException {
        Files.createDirectories(state);
        ProcessBuilder java = new ProcessBuilder(List.of(ProcessHandle.current().info().command().orElseThrow(),
                "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Xmx160m", "-cp", System.getProperty("java.class.path"),
                MaintenanceProcess.class.getName(), h.db.url(), h.roles.adminRole(), h.roles.runtimeRole(), state.toString(), request, stopAt, String.valueOf(holdsRecord)))
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        java.environment().put("GAS_DB_PASSWORD", h.db.password());
        process = java.start();
        out = process.inputReader(StandardCharsets.UTF_8);
    }

    /** The end: STOPPED at the action, DONE, or REFUSED with the reason. */
    String result() throws Exception {
        return CompletableFuture.supplyAsync(() -> {
            try {
                for (String line = out.readLine(); line != null; line = out.readLine()) {
                    if (line.startsWith("STOPPED") || line.startsWith("DONE") || line.startsWith("REFUSED")) {
                        return line;
                    }
                }
                return "ENDED";
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }).get(120, TimeUnit.SECONDS);
    }

    /** Without a chance to close anything. */
    void kill() throws Exception {
        process.destroyForcibly();
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            throw new AssertionError("the maintenance process did not end");
        }
    }

    @Override
    public void close() {
        process.destroyForcibly();
    }

    public static void main(String[] a) throws Exception {
        Path state = Path.of(a[3]);
        Path expected = state.resolve("expected-archive");
        Path notes = state.resolve("sessions");
        Path fenceFile = state.resolve("fence");
        SyntheticMaintenanceHost host = new SyntheticMaintenanceHost() {
            private Supplier<Optional<String>> fence = () -> Optional.of("not taken");
            private java.nio.channels.FileLock record;

            @Override
            public void holdRecord() {
                if (!Boolean.parseBoolean(a[6])) {
                    return;
                }
                try {
                    // Never closed: the end of the process releases it.
                    record = java.nio.channels.FileChannel.open(state.resolve("record"), StandardOpenOption.CREATE, StandardOpenOption.WRITE).tryLock();
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
                if (record == null) {
                    throw new MaintenanceRefused("The attempt record is in use by another process");
                }
                load();
            }

            /** What earlier processes noted; read only once no other can add to it. */
            private void load() {
                try {
                    // What earlier processes did to the synthetic host is still there.
                    Path found = state.resolve("actual");
                    if (Files.exists(found)) {
                        for (String line : Files.readAllLines(found)) {
                            actual.put(line.substring(0, line.indexOf('=')), line.substring(line.indexOf('=') + 1));
                        }
                    }
                    Path ready = state.resolve("exit");
                    if (Files.exists(ready)) {
                        try (var in = new java.io.ObjectInputStream(Files.newInputStream(ready))) {
                            @SuppressWarnings("unchecked")
                            var maps = (List<java.util.Map<String, String>>) in.readObject();
                            exit = new Exit(new Attempted(UUID.fromString(maps.get(1).get("receipt_id")), UUID.fromString(maps.get(1).get("attempt_id")),
                                    "READY", maps.get(0), maps.get(2), maps.get(1), maps.get(3)),
                                    maps.get(4).keySet().stream().map(Reopening::valueOf).collect(java.util.stream.Collectors.toSet()));
                        }
                    }
                } catch (IOException | ClassNotFoundException e) {
                    throw new IllegalStateException(e);
                }
            }

            @Override
            void effect(String what, String value) {
                super.effect(what, value);
                write(state.resolve("actual"), what + "=" + value + "\n");
            }

            private void store() {
                try {
                    if (exit == null) {
                        Files.deleteIfExists(state.resolve("exit"));
                        return;
                    }
                    Attempted t = exit.ready();
                    java.util.Map<String, String> done = new java.util.HashMap<>();
                    exit.done().forEach(d -> done.put(d.name(), ""));
                    Path next = state.resolve("exit.new");
                    try (var out = new java.io.ObjectOutputStream(Files.newOutputStream(next))) {
                        out.writeObject(new java.util.ArrayList<>(List.of(new java.util.HashMap<>(t.before()), new java.util.HashMap<>(t.receipt()),
                                new java.util.HashMap<>(t.after()), new java.util.HashMap<>(t.target()), done)));
                    }
                    Files.move(next, state.resolve("exit"), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }

            @Override
            public void recordTransition(Attempted transition) {
                super.recordTransition(transition);
                store();
            }

            @Override
            public void reopened(Reopening action) {
                super.reopened(action);
                store();
            }

            @Override
            public void closeExit() {
                super.closeExit();
                store();
            }

            @Override
            public String excludeProducers() {
                String s = super.excludeProducers();
                try {
                    fence = TestFence.hold(fenceFile);
                } catch (Exception e) {
                    throw new MaintenanceRefused("The fence is not free: " + e.getMessage(), e);
                }
                return s;
            }

            @Override
            public Optional<String> fenceProblem() {
                return fence.get();
            }

            @Override
            public void configureExpectedArchive(UUID archiveId) {
                super.configureExpectedArchive(archiveId);
                write(expected, archiveId.toString());
            }

            @Override
            public void recordAttempt(BackendId b, String name) {
                write(notes, b.pid() + " " + b.startedAt() + "\n");
                super.recordAttempt(b, name);
            }
        };
        if (Files.exists(expected)) {
            host.expectedArchiveId = UUID.fromString(Files.readString(expected));
        }
        if (Files.exists(notes)) {
            for (String line : Files.readAllLines(notes)) {
                String[] f = line.split(" ");
                host.attempts.put(new BackendId(Integer.parseInt(f[0]), java.time.Instant.parse(f[1])), "earlier");
            }
        }
        host.before = name -> {
            if (name.equals(a[5])) {
                System.out.println("STOPPED " + name);
                try {
                    Thread.sleep(Long.MAX_VALUE);
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            }
        };
        String password = System.getenv("GAS_DB_PASSWORD");
        try (HikariDataSource ds = DataSources.createOnDemand(new DatabaseSettings(a[0], a[1], Secret.of(password), 4), "maintenance")) {
            Maintenance tool = new Maintenance(host, ds, C13Harness.corpus(C13Harness.PRODUCT, C13Harness.CONTROL), a[1], a[2],
                    Duration.ofSeconds(10), Duration.ofMillis(150));
            if (a[4].equals("reopen")) {
                tool.reopen();
            } else {
                tool.run(a[4].equals("bootstrap") ? new Maintenance.Bootstrap("Test Archive") : new Maintenance.Maintain());
            }
            System.out.println("DONE");
        } catch (MaintenanceRefused e) {
            System.out.println("REFUSED " + e.getMessage().replace('\n', ' '));
        }
    }

    private static void write(Path file, String text) {
        try {
            Files.writeString(file, text, StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.SYNC);
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
