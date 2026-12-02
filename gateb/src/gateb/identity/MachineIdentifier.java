package gateb.identity;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY prototype of the OS machine identifier read (contract §10.2; D4-34 OD-8 A; plan §5.5 V-H).
 * Sources: Linux {@code /etc/machine-id}; Windows {@code HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid}
 * in the 64-bit registry view, read through the built-in {@code reg.exe} (no new dependency, plan §11.2).
 * No fallback source and no identity file (D4-34). Every unavailable, unreadable or invalid case refuses.
 */
public final class MachineIdentifier {

    public sealed interface Result permits Valid, Refused {
    }

    public record Valid(String source, String value) implements Result {
    }

    public record Refused(String source, String reason) implements Result {
    }

    private static final Pattern LINUX_ID = Pattern.compile("[0-9a-f]{32}");
    private static final Pattern GUID = Pattern.compile(
            "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}", Pattern.CASE_INSENSITIVE);
    private static final Pattern REG_LINE = Pattern.compile("^\\s*MachineGuid\\s+REG_SZ\\s+(\\S*)\\s*$", Pattern.MULTILINE);

    private MachineIdentifier() {
    }

    public static Result read() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.startsWith("windows")) {
            return readWindows();
        }
        if (os.startsWith("linux")) {
            return readLinux(Path.of("/etc/machine-id"));
        }
        return new Refused("none", "unsupported platform: " + os);
    }

    public static Result readLinux(Path file) {
        String src = file.toString();
        byte[] bytes;
        try {
            if (Files.isSymbolicLink(file) && !Files.exists(file)) {
                return new Refused(src, "dangling symbolic link");
            }
            if (!Files.isRegularFile(file)) {
                return new Refused(src, "missing or not a regular file");
            }
            bytes = Files.readAllBytes(file);
        } catch (IOException | SecurityException e) {
            return new Refused(src, "unreadable: " + e.getClass().getSimpleName());
        }
        return parseLinux(src, new String(bytes, StandardCharsets.US_ASCII));
    }

    /** systemd format: 32 lowercase hexadecimal characters and one trailing newline. */
    public static Result parseLinux(String source, String content) {
        if (content.isEmpty()) {
            return new Refused(source, "empty");
        }
        String body = content.endsWith("\n") ? content.substring(0, content.length() - 1) : content;
        if (body.equals("uninitialized")) {
            return new Refused(source, "uninitialized (first boot not complete)");
        }
        if (!LINUX_ID.matcher(body).matches()) {
            return new Refused(source, "malformed");
        }
        if (body.chars().allMatch(c -> c == '0')) {
            return new Refused(source, "all-zero identifier");
        }
        return new Valid(source, body);
    }

    public static Result readWindows() {
        return readWindows("HKLM\\SOFTWARE\\Microsoft\\Cryptography", "MachineGuid");
    }

    /**
     * The same read path for another key and value: used only by the V-H runner to exercise reg.exe's own failure modes
     * (an absent key or value) without touching the real source, which is only ever read.
     */
    public static Result readWindows(String key, String valueName) {
        String src = key + "\\" + valueName + " (64-bit view)";
        String systemRoot = System.getenv("SystemRoot");
        if (systemRoot == null || systemRoot.isBlank()) {
            return new Refused(src, "SystemRoot not set");
        }
        // Absolute path to the system reg.exe: never resolved through PATH.
        Path reg = Path.of(systemRoot, "System32", "reg.exe");
        List<String> cmd = List.of(reg.toString(), "query", key, "/v", valueName, "/reg:64");
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            p.getOutputStream().close();
            byte[] out = p.getInputStream().readAllBytes();
            if (!p.waitFor(10, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return new Refused(src, "reg.exe timed out");
            }
            if (p.exitValue() != 0) {
                return new Refused(src, "reg.exe exit status " + p.exitValue());
            }
            return parseRegQuery(src, new String(out, StandardCharsets.UTF_8));
        } catch (IOException | SecurityException e) {
            return new Refused(src, "reg.exe failed: " + e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Refused(src, "interrupted");
        }
    }

    public static Result parseRegQuery(String source, String output) {
        Matcher m = REG_LINE.matcher(output);
        if (!m.find()) {
            return new Refused(source, "no REG_SZ MachineGuid value in output");
        }
        String value = m.group(1);
        if (m.find()) {
            return new Refused(source, "more than one MachineGuid value in output");
        }
        if (value.isEmpty()) {
            return new Refused(source, "empty");
        }
        if (!GUID.matcher(value).matches()) {
            return new Refused(source, "malformed");
        }
        String canonical = value.toLowerCase(Locale.ROOT);
        if (canonical.equals("00000000-0000-0000-0000-000000000000")) {
            return new Refused(source, "all-zero identifier");
        }
        return new Valid(source, canonical);
    }
}
