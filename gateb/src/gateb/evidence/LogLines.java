package gateb.evidence;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

/**
 * TEST-ONLY producer-time binding lines (D4-46 Assignments 40 §3 and 42 §2; implemented under Assignment 44). The
 * producer prints these to standard output at the moment of each binding; the hosted job log retains them on the
 * server, independently of the evidence directory. The verifier ({@link FormalEvidenceVerifier}) reads them back from
 * the retained log. One class owns the format for both sides.
 * <p>
 * Every line is one physical line starting with {@code GATEB-}. Fields are separated by single spaces. Identifier fields
 * (item, case, writer, requirement, path, reason) are percent-encoded ({@link #enc}); the final free-text field of
 * {@code GATEB-CASE} (the basis JSON, informative only, bounded to {@value #BASIS_DISPLAY} characters) and of
 * {@code GATEB-RUNJSON} is taken to the end of the line. Integrity is carried by the digests, never by the free text.
 * <pre>
 * GATEB-EV       run cell writer seq line-sha256 chain
 * GATEB-EVEND    run cell writer count chain
 * GATEB-CASE     run cell writer item case outcome ev-seq basis-sha256 basis-json
 * GATEB-OUT      run cell writer item case reqId ev-seq sha256 size path
 * GATEB-ABSENT   run cell writer item case reqId ev-seq reason
 * GATEB-RUNJSON  run cell json
 * GATEB-FILE     run cell path sha256
 * GATEB-MANIFEST run cell path sha256
 * GATEB-MANLINE  run cell manifest-path sha256 path
 * GATEB-RECON    run cell item OK|FAILED count
 * GATEB-COMPLETE run cell manifest=sha256 reconciliation=OK|FAILED exit=n bind=sha256
 * </pre>
 * {@code chain0 = SHA-256("GATEB-EV v1|" run "|" cell "|" writer)}; {@code chainN = SHA-256(chainN-1 || line-sha256N)}
 * over the raw 32-byte digests; {@code line-sha256} is the SHA-256 of the exact UTF-8 bytes of the redacted event line
 * written to {@code events.jsonl}, without its line feed.
 */
public final class LogLines {

    public static final String EV = "GATEB-EV";
    public static final String EVEND = "GATEB-EVEND";
    public static final String CASE = "GATEB-CASE";
    public static final String OUT = "GATEB-OUT";
    public static final String ABSENT = "GATEB-ABSENT";
    public static final String RUNJSON = "GATEB-RUNJSON";
    public static final String FILE = "GATEB-FILE";
    public static final String MANIFEST = "GATEB-MANIFEST";
    public static final String MANLINE = "GATEB-MANLINE";
    public static final String RECON = "GATEB-RECON";
    public static final String COMPLETE = "GATEB-COMPLETE";
    public static final int BASIS_DISPLAY = 2000;

    /** GitHub raw job-log timestamp prefix, removed before parsing. */
    private static final Pattern TIMESTAMP = Pattern.compile("^\\uFEFF?\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?Z ");

    private LogLines() {
    }

    /** A parsed binding line: its kind (for example {@code GATEB-EV}), its decoded fields and its log position. */
    public record Line(String kind, List<String> fields, int position) {
        public String f(int n) {
            return fields.get(n);
        }
    }

    // ---- encoding and digests ----------------------------------------------------------------------------------------

    /** Percent-encodes every character outside {@code [A-Za-z0-9._()*:/,+=@\[\]-]} (UTF-8), so no field holds a space. */
    public static String enc(String s) {
        StringBuilder b = new StringBuilder();
        for (byte by : s.getBytes(StandardCharsets.UTF_8)) {
            int c = by & 0xff;
            if ((c >= 'A' && c <= 'Z') || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || "._()*:/,+=@[]-".indexOf(c) >= 0) {
                b.append((char) c);
            } else {
                b.append('%').append(String.format("%02X", c));
            }
        }
        return b.toString();
    }

    public static String dec(String s) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '%') {
                if (i + 2 >= s.length()) {
                    throw new IllegalArgumentException("truncated percent escape");
                }
                o.write(Integer.parseInt(s.substring(i + 1, i + 3), 16));
                i += 2;
            } else {
                o.write(c);
            }
        }
        return o.toString(StandardCharsets.UTF_8);
    }

    public static byte[] sha256(byte[] b) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(b);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String hex(byte[] b) {
        return HexFormat.of().formatHex(b);
    }

    public static String sha256Hex(String s) {
        return hex(sha256(s.getBytes(StandardCharsets.UTF_8)));
    }

    public static String chain0(String run, String cell, String writer) {
        return sha256Hex("GATEB-EV v1|" + run + "|" + cell + "|" + writer);
    }

    public static String chainNext(String previousHex, String lineShaHex) {
        HexFormat h = HexFormat.of();
        byte[] p = h.parseHex(previousHex);
        byte[] l = h.parseHex(lineShaHex);
        byte[] both = Arrays.copyOf(p, p.length + l.length);
        System.arraycopy(l, 0, both, p.length, l.length);
        return hex(sha256(both));
    }

    /**
     * JSON text with every character outside printable ASCII written as a {@code \\uXXXX} escape (equivalent JSON). Binding
     * lines are pure ASCII, so the console code page of a hosted runner cannot alter them.
     */
    public static String ascii(String json) {
        StringBuilder b = new StringBuilder(json.length());
        for (int i = 0; i < json.length(); i++) {
            char c = json.charAt(i);
            if (c >= 0x20 && c <= 0x7E) {
                b.append(c);
            } else {
                b.append(String.format("\\u%04x", (int) c));
            }
        }
        return b.toString();
    }

    /** The informative basis text shown on a {@code GATEB-CASE} line (ASCII, bounded; the digest governs integrity). */
    public static String basisDisplay(String basisJson) {
        String one = ascii(basisJson.replace('\r', ' ').replace('\n', ' '));
        return one.length() <= BASIS_DISPLAY ? one
                : one.substring(0, BASIS_DISPLAY) + "...[" + (one.length() - BASIS_DISPLAY) + " more characters; see the chained event]";
    }

    // ---- formatting --------------------------------------------------------------------------------------------------

    public static String line(String kind, Object... fields) {
        StringBuilder b = new StringBuilder(kind);
        for (Object f : fields) {
            b.append(' ').append(f);
        }
        return b.toString();
    }

    // ---- parsing -----------------------------------------------------------------------------------------------------

    /** Number of fields after the kind token, the free-text tail (if any) counted as the last field. */
    private static int fixed(String kind) {
        return switch (kind) {
            case EV -> 6;
            case EVEND -> 5;
            case CASE -> 9;
            case OUT -> 10;
            case ABSENT -> 8;
            case RUNJSON -> 3;
            case FILE, MANIFEST -> 4;
            case MANLINE -> 5;
            case RECON -> 5;
            case COMPLETE -> 6;
            default -> -1;
        };
    }

    private static boolean hasTail(String kind) {
        return kind.equals(CASE) || kind.equals(RUNJSON);
    }

    /** Strips a GitHub log timestamp prefix (if any) and returns the binding line text, or null if it is not one. */
    public static String bindingText(String raw) {
        String t = TIMESTAMP.matcher(raw).replaceFirst("");
        if (t.endsWith("\r")) {
            t = t.substring(0, t.length() - 1);
        }
        return t.startsWith("GATEB-") ? t : null;
    }

    /**
     * Parses every binding line of a log, in order. A line that starts with {@code GATEB-} but is of an unknown kind or
     * has the wrong field count is returned with kind {@code MALFORMED} (the verifier rejects it).
     */
    public static List<Line> parse(List<String> rawLines) {
        List<Line> out = new ArrayList<>();
        int pos = 0;
        for (String raw : rawLines) {
            pos++;
            String t = bindingText(raw);
            if (t == null) {
                continue;
            }
            int sp = t.indexOf(' ');
            String kind = sp < 0 ? t : t.substring(0, sp);
            int n = fixed(kind);
            if (n < 0) {
                out.add(new Line("MALFORMED", List.of(t), pos));
                continue;
            }
            String[] parts = t.split(" ", hasTail(kind) ? n + 1 : -1);
            if (parts.length != n + 1) {
                out.add(new Line("MALFORMED", List.of(t), pos));
                continue;
            }
            List<String> f = new ArrayList<>();
            try {
                for (int i = 1; i < parts.length; i++) {
                    boolean tail = hasTail(kind) && i == parts.length - 1;
                    f.add(tail ? parts[i] : dec(parts[i]));
                }
            } catch (RuntimeException e) {
                out.add(new Line("MALFORMED", List.of(t), pos));
                continue;
            }
            out.add(new Line(kind, List.copyOf(f), pos));
        }
        return out;
    }
}
