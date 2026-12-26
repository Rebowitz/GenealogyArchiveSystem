package org.genealogyarchive.platform.installation;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Two read-only questions Java cannot answer on Windows, put to the operating system's own Windows PowerShell: the machine
 * identifier, and the exact creation time of a process. No dependency and no additional privilege.
 *
 * <p>The executable is admitted before it is started (contract s.5.3 Windows 1): a 64-bit JVM, {@code SystemRoot} and
 * {@code windir} equal to the Windows directory the JVM itself obtained from the system, and the whole path protected. The
 * started image is compared again before the helper receives its go-ahead. Each helper answers one question and ends. One
 * deadline covers start, answer and exit; a late, failed or unexpected answer establishes nothing.
 */
final class WindowsNativeQuery {

    /** What the helper reported. */
    record Answer(String subject, String value) {
    }

    private static final Duration DEADLINE = Duration.ofSeconds(60);
    private static final int MAX_ANSWER = 1024;
    private static final String PREFIX = "GAS-NATIVE/1";

    private static final String MACHINE = script("""
            $key = [Microsoft.Win32.RegistryKey]::OpenBaseKey('LocalMachine', 'Registry64').OpenSubKey('SOFTWARE\\Microsoft\\Cryptography')
            if ($key.GetValueKind('MachineGuid') -ne 'String') { exit 3 }
            $subject = 'MachineGuid'
            $value = $key.GetValue('MachineGuid')
            """);

    /**
     * {@code Process.StartTime} is the creation time of {@code GetProcessTimes} on the handle opened for that process,
     * converted to local time and here back to the same FILETIME; {@link OwnProcess} checks it against the JVM's reading.
     */
    private static final String CREATED = script("""
            $process = [System.Diagnostics.Process]::GetProcessById(@PID@)
            $value = $process.StartTime.ToFileTimeUtc()
            $subject = $process.Id
            """);

    private WindowsNativeQuery() {
    }

    static Answer machineGuid() throws NotEstablishedException {
        return ask(MACHINE);
    }

    static Answer creationTime(long pid) throws NotEstablishedException {
        return ask(CREATED.replace("@PID@", Long.toString(pid)));
    }

    private static String script(String body) {
        return "$ErrorActionPreference = 'Stop'\n"
                + "if ([Console]::In.ReadLine() -ne 'go') { exit 2 }\n"
                + body
                + "[Console]::Out.Write('" + PREFIX + "|' + [Environment]::SystemDirectory + '|' + $subject + '|' + $value + '|end')\n";
    }

    /** The Windows directory, if the environment and the system agree on it. */
    static String windowsDirectory(Map<String, String> environment, String architecture, String libraryPath)
            throws NotEstablishedException {
        Map<String, String> env = ignoringCase(environment);
        String root = env.get("SystemRoot");
        if (!List.of("amd64", "aarch64").contains(architecture) || env.get("PROCESSOR_ARCHITEW6432") != null) {
            throw new NotEstablishedException("Not a native 64-bit process");
        }
        if (root == null || !root.matches("[A-Za-z]:\\\\[^\\\\/;:*?\"<>|]+") || !root.equalsIgnoreCase(env.get("windir"))) {
            throw new NotEstablishedException("SystemRoot and windir do not name one Windows directory");
        }
        // HotSpot's default library path: its own directory, then three entries from GetWindowsDirectory and
        // GetSystemDirectory, then PATH. If it was overridden, the system's own value is not known here.
        String[] library = libraryPath.split(";", -1);
        if (library.length < 4 || !library[1].equalsIgnoreCase(root + "\\Sun\\Java\\bin")
                || !library[2].equalsIgnoreCase(root + "\\System32") || !library[3].equalsIgnoreCase(root)) {
            throw new NotEstablishedException("SystemRoot is not established as the operating system's Windows directory");
        }
        return root;
    }

    /** Windows environment names ignore case; the maps Java gives do not. */
    private static Map<String, String> ignoringCase(Map<String, String> environment) {
        Map<String, String> env = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        env.putAll(environment);
        return env;
    }

    private static Answer ask(String script) throws NotEstablishedException {
        long deadline = System.nanoTime() + DEADLINE.toNanos();
        String root = windowsDirectory(System.getenv(), System.getProperty("os.arch", ""),
                System.getProperty("java.library.path", ""));
        Path executable;
        try {
            // The stored spelling of the names; requireChain refuses if anything on the way is a link.
            executable = Path.of(root, "System32", "WindowsPowerShell", "v1.0", "powershell.exe").toRealPath();
        } catch (IOException | RuntimeException e) {
            throw new NotEstablishedException("The system's Windows PowerShell is not available", e);
        }
        if (!executable.toString().equalsIgnoreCase(root + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe")) {
            throw new NotEstablishedException("The system's Windows PowerShell is reached through a link");
        }
        HostProtection.requireChain(executable, HostProtection.HOST);
        ProcessBuilder builder = new ProcessBuilder(executable.toString(), "-NoLogo", "-NoProfile", "-NonInteractive",
                "-EncodedCommand", Base64.getEncoder().encodeToString(script.getBytes(StandardCharsets.UTF_16LE)))
                .directory(executable.getParent().toFile())
                .redirectError(ProcessBuilder.Redirect.DISCARD);
        restrictEnvironment(builder.environment(), root);
        Process helper = null;
        try {
            helper = builder.start();
            String image = helper.info().command().orElse("");
            if (!image.equalsIgnoreCase(executable.toString())) {
                throw new NotEstablishedException("The started helper is not the admitted executable: '" + image + "'");
            }
            HostProtection.requireChain(executable, HostProtection.HOST);
            Process started = helper;
            FutureTask<byte[]> output = new FutureTask<>(() -> started.getInputStream().readNBytes(MAX_ANSWER + 1));
            Thread.ofPlatform().daemon().name("gas-native-query").start(output);
            try (var in = helper.getOutputStream()) {
                in.write("go\n".getBytes(StandardCharsets.US_ASCII));
            }
            byte[] answer = output.get(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS);
            if (!helper.waitFor(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)) {
                throw new NotEstablishedException("The native helper did not end in time");
            }
            if (helper.exitValue() != 0) {
                throw new NotEstablishedException("The native helper failed with status " + helper.exitValue());
            }
            return parse(new String(answer, StandardCharsets.UTF_8), root + "\\System32");
        } catch (IOException | ExecutionException | TimeoutException | RuntimeException e) {
            throw new NotEstablishedException("The native helper gave no usable answer", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new NotEstablishedException("Interrupted while waiting for the native helper", e);
        } finally {
            if (helper != null) {
                helper.destroyForcibly(); // no effect once it has ended; its output is never read again
            }
        }
    }

    /** Only what the helper needs: nothing inherited can load code into it. */
    static void restrictEnvironment(Map<String, String> env, String root) {
        String temp = ignoringCase(env).get("TEMP");
        env.clear();
        env.put("SystemRoot", root);
        env.put("windir", root);
        env.put("SystemDrive", root.substring(0, 2));
        env.put("PATH", root + "\\System32;" + root);
        if (temp != null) {
            env.put("TEMP", temp);
            env.put("TMP", temp);
        }
    }

    /** Accepts exactly one complete answer, from a helper that sees the same system directory. */
    static Answer parse(String output, String systemDirectory) throws NotEstablishedException {
        String[] f = output.split("\\|", -1);
        if (output.length() > MAX_ANSWER || f.length != 5 || !f[0].equals(PREFIX) || !f[4].equals("end")) {
            throw new NotEstablishedException("The native helper's answer is malformed");
        }
        if (!f[1].equalsIgnoreCase(systemDirectory)) {
            throw new NotEstablishedException("The native helper reports another system directory: '" + f[1] + "'");
        }
        return new Answer(f[2], f[3]);
    }
}
