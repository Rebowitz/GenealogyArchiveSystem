package gateb.evidence;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.PrintStream;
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
 * <p>
 * <b>Producer-time binding (D4-46 Assignment 42 §2.1).</b> A writer created inside a bound run child
 * ({@link #bindRunChild}) prints, in the same synchronized call that writes and flushes each redacted event line,
 * {@code GATEB-EV <run> <cell> <writer> <seq> <line-sha256> <chain>} to the retained job log, and at close
 * {@code GATEB-EVEND <run> <cell> <writer> <count> <chain>} ({@link LogLines}). This covers every observation,
 * including zero-file cases and the nested F-R writer, at the moment it is emitted.
 */
public final class EvidenceWriter implements AutoCloseable {

    /** The bound run child of this process (formal and fixture runs only; null otherwise). */
    public record RunBinding(Path runChild, String run, String cell, PrintStream log) {
    }

    private static volatile RunBinding binding;
    private static final List<EvidenceWriter> BOUND = new ArrayList<>();

    private final Path runDir;
    private final BufferedWriter out;
    private final List<String> secrets = new ArrayList<>();
    private long seq;
    private final RunBinding bound;
    private final String writer;
    private String chain;
    private final List<String> lineDigests = new ArrayList<>();
    private final List<String> types = new ArrayList<>();
    private boolean closed;

    /**
     * Binds every writer created from now on inside {@code runChild} (until {@link #unbind}). Called once by the formal
     * entry point after the run child has been created exclusively; fixtures call it with a captured stream.
     */
    public static synchronized void bindRunChild(RunBinding b) {
        if (binding != null) {
            throw new IllegalStateException("a run child is already bound in this process: " + binding.runChild());
        }
        binding = new RunBinding(b.runChild().toAbsolutePath().normalize(), b.run(), b.cell(), b.log());
        BOUND.clear();
    }

    public static synchronized void unbind() {
        binding = null;
        BOUND.clear();
    }

    public static RunBinding runBinding() {
        return binding;
    }

    /** Every bound writer created under the current binding, in creation order. */
    public static synchronized List<EvidenceWriter> boundWriters() {
        return List.copyOf(BOUND);
    }

    public EvidenceWriter(Path runDir) throws IOException {
        this.runDir = runDir;
        Files.createDirectories(runDir);
        Path file = runDir.resolve("events.jsonl");
        this.out = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        RunBinding b = binding;
        Path abs = file.toAbsolutePath().normalize();
        if (b != null && abs.startsWith(b.runChild())) {
            this.bound = b;
            this.writer = b.runChild().relativize(abs).toString().replace('\\', '/');
            this.chain = LogLines.chain0(b.run(), b.cell(), writer);
            synchronized (EvidenceWriter.class) {
                BOUND.add(this);
            }
        } else {
            this.bound = null;
            this.writer = null;
        }
    }

    public Path runDir() {
        return runDir;
    }

    /** The writer identity (events.jsonl path relative to the run child), or null when unbound. */
    public String writer() {
        return writer;
    }

    public boolean isBound() {
        return bound != null;
    }

    /** The SHA-256 of each event line written, in order (bound writers; the in-process stream check uses it). */
    public synchronized List<String> lineDigests() {
        return List.copyOf(lineDigests);
    }

    /** The event types written with a sequence number greater than {@code seq}, in order. */
    public synchronized List<String> typesAfter(long seq) {
        return List.copyOf(types.subList((int) Math.min(Math.max(seq, 0), types.size()), types.size()));
    }

    public synchronized String chain() {
        return chain;
    }

    public synchronized long count() {
        return seq;
    }

    /** Values that must never appear in evidence (passwords, tokens). */
    public synchronized void registerSecret(String value) {
        if (value != null && value.length() >= 4) {
            secrets.add(value);
        }
    }

    /** Writes one event and returns its sequence number (bound writers also emit {@code GATEB-EV}). */
    public synchronized long event(String type, Map<String, ?> data) throws IOException {
        if (closed) {
            throw new IOException("evidence writer closed: " + runDir);
        }
        Map<String, Object> e = new LinkedHashMap<>();
        e.put("seq", ++seq);
        e.put("mono_ns", System.nanoTime());
        e.put("wall", Instant.now().toString());
        e.put("type", type);
        e.put("data", data);
        String line = redact(Json.write(e));
        out.write(line);
        out.write('\n');
        out.flush();
        types.add(type);
        if (bound != null) {
            String digest = LogLines.sha256Hex(line);
            lineDigests.add(digest);
            chain = LogLines.chainNext(chain, digest);
            bound.log().println(LogLines.line(LogLines.EV, bound.run(), bound.cell(), LogLines.enc(writer), seq, digest, chain));
            bound.log().flush();
        }
        return seq;
    }

    /** The text as this writer would store it (registered secrets replaced). */
    public synchronized String redact(String s) {
        String r = s;
        for (String secret : secrets) {
            r = r.replace(secret, "[REDACTED]");
        }
        return r;
    }

    @Override
    public synchronized void close() throws IOException {
        if (closed) {
            return;
        }
        closed = true;
        out.close();
        if (bound != null) {
            bound.log().println(LogLines.line(LogLines.EVEND, bound.run(), bound.cell(), LogLines.enc(writer), seq, chain));
            bound.log().flush();
        }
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
