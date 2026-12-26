package org.genealogyarchive.platform.installation;

import org.genealogyarchive.platform.HostPlatform;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Reads the operating system's machine identifier (OD-8, D4-34): {@code /etc/machine-id} on Linux, the 64-bit registry
 * view's {@code HKLM\SOFTWARE\Microsoft\Cryptography\MachineGuid} on Windows. There is no other source and no fallback.
 *
 * <p><b>Development only (D4-51).</b> The selection is not verified (V-H is not passed): that the value stays the same over
 * reboots, updates and repairs is not established, and a cloned host can carry the same value (contract s.10.2, C-05).
 * No product code calls this, and a value read here confers nothing.
 */
public final class HostIdentifier {

    private static final Path LINUX_SOURCE = Path.of("/etc/machine-id");
    private static final int MAX_LENGTH = 64;
    private static final Pattern LINUX = Pattern.compile("[0-9a-f]{32}");
    private static final Pattern WINDOWS = Pattern.compile("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}");

    private HostIdentifier() {
    }

    /**
     * The identifier in canonical form (lowercase).
     *
     * @throws NotEstablishedException if it is missing, unreadable, unprotected, malformed or not yet assigned
     */
    public static String read() throws NotEstablishedException {
        return switch (HostPlatform.current()) {
            case LINUX -> readLinux(LINUX_SOURCE, HostProtection.HOST);
            case WINDOWS -> fromWindows(WindowsNativeQuery.machineGuid());
            case OTHER -> throw new NotEstablishedException("Unsupported host platform");
        };
    }

    static String readLinux(Path source, HostProtection.Rule rule) throws NotEstablishedException {
        HostProtection.requireChain(source, rule);
        if (!Files.isRegularFile(source, LinkOption.NOFOLLOW_LINKS)) {
            throw new NotEstablishedException(source + " is not a regular file");
        }
        byte[] content;
        try (InputStream in = Files.newInputStream(source, LinkOption.NOFOLLOW_LINKS)) {
            content = in.readNBytes(MAX_LENGTH);
        } catch (IOException | RuntimeException e) {
            throw new NotEstablishedException(source + " could not be read", e);
        }
        return fromLinux(new String(content, StandardCharsets.ISO_8859_1));
    }

    /** machine-id(5): 32 lowercase hexadecimal characters and a newline; "uninitialized" during a first boot. */
    static String fromLinux(String content) throws NotEstablishedException {
        String id = content.endsWith("\n") ? content.substring(0, content.length() - 1) : content;
        return canonical(id, LINUX);
    }

    static String fromWindows(WindowsNativeQuery.Answer answer) throws NotEstablishedException {
        if (!answer.subject().equals("MachineGuid")) {
            throw new NotEstablishedException("The answer is not about the machine identifier");
        }
        return canonical(answer.value().toLowerCase(Locale.ROOT), WINDOWS);
    }

    /** The value itself is not repeated in the message. */
    private static String canonical(String id, Pattern form) throws NotEstablishedException {
        if (!form.matcher(id).matches() || id.chars().allMatch(c -> c == '0' || c == '-')) {
            throw new NotEstablishedException("The operating system's machine identifier is absent, unassigned or malformed");
        }
        return id;
    }
}
