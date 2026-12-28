package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.FileOperationRepository;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Test-only (Gate C increment C12, contract s.12.1): another process that renews receiver leases with the product's own
 * single-row renewal, and ends itself at once, without closing anything, when its input ends. Its database session is then
 * left to the server. Nobody signals the process or the session.
 */
final class RenewalProcess implements AutoCloseable {

    static final String APPLICATION = "c12-renewal";

    private final Process process;
    private final BufferedReader out;

    RenewalProcess(String url, String user, String password) throws IOException {
        ProcessBuilder java = new ProcessBuilder(List.of(ProcessHandle.current().info().command().orElseThrow(),
                "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Xmx96m", "-cp", System.getProperty("java.class.path"),
                RenewalProcess.class.getName(), url, user)).redirectError(ProcessBuilder.Redirect.INHERIT);
        java.environment().put("GAS_DB_PASSWORD", password);
        process = java.start();
        out = process.inputReader(StandardCharsets.UTF_8);
    }

    long pid() {
        return process.pid();
    }

    boolean ended() {
        return !process.isAlive();
    }

    void ask(UUID operation) throws IOException {
        process.outputWriter(StandardCharsets.UTF_8).write(operation + "\n");
        process.outputWriter(StandardCharsets.UTF_8).flush();
    }

    /** The outcome of the last renewal asked for; other output of the process is passed over. */
    String answer() throws Exception {
        return java.util.concurrent.CompletableFuture.supplyAsync(() -> {
            try {
                for (String line = out.readLine(); line != null; line = out.readLine()) {
                    if (line.startsWith("RENEWED ")) {
                        return line;
                    }
                }
                return "ENDED";
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }).get(60, TimeUnit.SECONDS);
    }

    void exit() throws Exception {
        process.outputWriter(StandardCharsets.UTF_8).close();
        if (!process.waitFor(60, TimeUnit.SECONDS)) {
            throw new AssertionError("the renewal process did not end");
        }
    }

    /** Only if the test failed before {@link #exit}: ends the test's own child. */
    @Override
    public void close() {
        process.destroyForcibly();
    }

    public static void main(String[] args) throws IOException {
        DriverManagerDataSource ds = new DriverManagerDataSource(args[0] + (args[0].contains("?") ? "&" : "?") + "ApplicationName="
                + APPLICATION, args[1], System.getenv("GAS_DB_PASSWORD"));
        FileOperationRepository operations = new FileOperationRepository(ds);
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        for (String line = in.readLine(); line != null; line = in.readLine()) {
            UUID id = UUID.fromString(line);
            // The wait for the row is the product's, but long, so that a barrier is not taken for a busy row.
            Thread.ofPlatform().start(() -> System.out.println("RENEWED " + id + " "
                    + operations.renewReceiver(id, Duration.ofMinutes(10))));
        }
        Runtime.getRuntime().halt(0);
    }
}
