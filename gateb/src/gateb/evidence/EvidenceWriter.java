package gateb.evidence;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY evidence writer (plan §4.6, §9; D4-37 AU-10). Writes {@code events.jsonl} in a run directory under
 * {@code test-evidence/gate-b/<item>/<cell>/<run-id>/}. File names never end in {@code .log} (the repository's
 * {@code .gitignore} excludes those). Registered secret values are redacted before anything is written.
 * Each event records a sequence number, {@code System.nanoTime()} and the wall clock.
 */
public final class EvidenceWriter implements AutoCloseable {

    private final Path runDir;
    private final BufferedWriter out;
    private final List<String> secrets = new ArrayList<>();
    private long seq;

    public EvidenceWriter(Path runDir) throws IOException {
        this.runDir = runDir;
        Files.createDirectories(runDir);
        this.out = Files.newBufferedWriter(runDir.resolve("events.jsonl"), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
    }

    public Path runDir() {
        return runDir;
    }

    /** Values that must never appear in evidence (passwords, tokens). */
    public synchronized void registerSecret(String value) {
        if (value != null && value.length() >= 4) {
            secrets.add(value);
        }
    }

    public synchronized void event(String type, Map<String, ?> data) throws IOException {
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("seq", ++seq);
        e.put("mono_ns", System.nanoTime());
        e.put("wall", Instant.now().toString());
        e.put("type", type);
        e.put("data", data);
        out.write(redact(Json.write(e)));
        out.write('\n');
        out.flush();
    }

    String redact(String s) {
        String r = s;
        for (String secret : secrets) {
            r = r.replace(secret, "[REDACTED]");
        }
        return r;
    }

    @Override
    public synchronized void close() throws IOException {
        out.close();
    }

    /** Minimal JSON encoder for maps, lists, strings, numbers, booleans and null. */
    public static final class Json {
        private Json() {
        }

        public static String write(Object v) {
            StringBuilder b = new StringBuilder();
            append(b, v);
            return b.toString();
        }

        private static void append(StringBuilder b, Object v) {
            if (v == null) {
                b.append("null");
            } else if (v instanceof Number || v instanceof Boolean) {
                b.append(v);
            } else if (v instanceof Map<?, ?> m) {
                b.append('{');
                boolean first = true;
                for (Map.Entry<?, ?> en : m.entrySet()) {
                    if (!first) {
                        b.append(',');
                    }
                    first = false;
                    string(b, String.valueOf(en.getKey()));
                    b.append(':');
                    append(b, en.getValue());
                }
                b.append('}');
            } else if (v instanceof Iterable<?> it) {
                b.append('[');
                boolean first = true;
                for (Object o : it) {
                    if (!first) {
                        b.append(',');
                    }
                    first = false;
                    append(b, o);
                }
                b.append(']');
            } else {
                string(b, v.toString());
            }
        }

        private static void string(StringBuilder b, String s) {
            b.append('"');
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                switch (c) {
                    case '"' -> b.append("\\\"");
                    case '\\' -> b.append("\\\\");
                    case '\n' -> b.append("\\n");
                    case '\r' -> b.append("\\r");
                    case '\t' -> b.append("\\t");
                    default -> {
                        if (c < 0x20) {
                            b.append(String.format("\\u%04x", (int) c));
                        } else {
                            b.append(c);
                        }
                    }
                }
            }
            b.append('"');
        }
    }
}
