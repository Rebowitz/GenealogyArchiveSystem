package org.genealogyarchive.platform.installation;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Test-only: another process that takes the fence, since one process can hold it only once and never lets go. The fixture
 * rule stands in for the ownership of root or SYSTEM, which a test cannot give a file.
 */
final class FenceProcess implements AutoCloseable {

    static final HostProtection.Rule FIXTURE = (object, level) -> { };

    private final Process process;
    private final BufferedReader out;
    final String first;

    private FenceProcess(Process process) throws Exception {
        this.process = process;
        this.out = process.inputReader(StandardCharsets.UTF_8);
        this.first = line();
    }

    /** Starts a process that tries to take the fence; {@link #first} is HELD or why not. */
    static FenceProcess start(Path file, String mode) throws Exception {
        return new FenceProcess(java(file.toString(), mode).start());
    }

    private static ProcessBuilder java(String... args) {
        String classes = Stream.of(InstallationFence.class, FenceProcess.class).map(FenceProcess::location)
                .collect(Collectors.joining(System.getProperty("path.separator")));
        List<String> command = new java.util.ArrayList<>(List.of(ProcessHandle.current().info().command().orElseThrow(),
                "-XX:TieredStopAtLevel=1", "-XX:+UseSerialGC", "-Xmx64m", "-cp", classes, FenceProcess.class.getName()));
        command.addAll(List.of(args));
        return new ProcessBuilder(command).redirectError(ProcessBuilder.Redirect.INHERIT);
    }

    private static String location(Class<?> c) {
        try {
            return Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
        } catch (java.net.URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    boolean held() {
        return first.equals("HELD");
    }

    String ask(String command) throws Exception {
        process.outputWriter(StandardCharsets.UTF_8).write(command + "\n");
        process.outputWriter(StandardCharsets.UTF_8).flush();
        return line();
    }

    /** Every wait has a limit; a process that says nothing has failed. */
    private String line() throws Exception {
        String line = CompletableFuture.supplyAsync(() -> {
            try {
                return out.readLine();
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }).get(30, TimeUnit.SECONDS);
        if (line == null) {
            throw new IOException("the fence process ended");
        }
        return line;
    }

    void exitNormally() throws Exception {
        process.outputWriter(StandardCharsets.UTF_8).close();
        ended();
    }

    void kill() throws Exception {
        process.destroyForcibly();
        ended();
    }

    private void ended() throws Exception {
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            throw new AssertionError("the fence process did not end");
        }
    }

    @Override
    public void close() {
        process.destroyForcibly();
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("idle")) {
            System.in.read();
            return;
        }
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        Path file = Path.of(args[0]);
        int[] examined = {0};
        // The fence file itself is examined once before the lock is taken and once after it.
        HostProtection.Rule failsAfterLock = (object, level) -> {
            if (object.equals(file) && ++examined[0] == 2) {
                throw new NotEstablishedException("fails after the lock");
            }
        };
        boolean partial = args[1].equals("PARTIAL");
        InstallationFence fence = null;
        try {
            fence = InstallationFence.hold(file, partial ? InstallationFence.Mode.SHARED : InstallationFence.Mode.valueOf(args[1]),
                    partial ? failsAfterLock : FIXTURE);
            System.out.println("HELD");
        } catch (NotEstablishedException e) {
            System.out.println(e.getMessage());
        }
        for (String command = in.readLine(); command != null; command = in.readLine()) {
            switch (command) {
                case "problem" -> System.out.println(fence.problem().orElse("NONE"));
                case "forget" -> {
                    fence = null;
                    for (int i = 0; i < 5; i++) {
                        System.gc();
                        Thread.sleep(20);
                    }
                    System.out.println("FORGOTTEN");
                }
                case "again" -> {
                    try {
                        InstallationFence.hold(file, InstallationFence.Mode.SHARED, FIXTURE);
                        System.out.println("HELD AGAIN");
                    } catch (NotEstablishedException e) {
                        System.out.println("REFUSED");
                    }
                }
                case "spawn" -> System.out.println(java("idle").redirectInput(ProcessBuilder.Redirect.PIPE).start().pid());
                default -> System.out.println("?");
            }
        }
    }
}
