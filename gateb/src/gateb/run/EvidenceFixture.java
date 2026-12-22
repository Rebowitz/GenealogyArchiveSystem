package gateb.run;

import gateb.evidence.EvidenceWriter;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * TEST-ONLY evidence-integrity fixture (K-11; D4-46 Assignment 44). Produces a labelled <b>non-evidentiary</b> run child
 * with the formal recording code ({@link RunMode.Cases}, {@link FormalRun}) for item 12.1, whose case A has the two
 * conditional runs. The default producer is the clean one; a fixture supplies its own to place defects. Never writes
 * under {@code test-evidence/gate-b/} and never runs a proof runner.
 */
public final class EvidenceFixture {

    public static final String ITEM = "12.1";

    private EvidenceFixture() {
    }

    @FunctionalInterface
    public interface Producer {
        void produce(RunMode.Cases cases, Path scratch) throws IOException;
    }

    /** A produced fixture: its run child, the binding lines it printed, and the producer's reconciliation result. */
    public record Built(Path child, List<String> log, boolean reconciliationFailed, Map<String, List<String>> defects) {
    }

    public static Path source(Path scratch, String name, String content) throws IOException {
        Path f = scratch.resolve(name);
        Files.writeString(f, content, StandardCharsets.UTF_8);
        return f;
    }

    /** The clean producer: both runs of A analysed and bound, B an adverse FAIL (preserved), C PASS. */
    public static void clean(RunMode.Cases c, Path scratch) throws IOException {
        runA(c, scratch, "success");
        runA(c, scratch, "timeout");
        c.record(ITEM, "A", RunMode.Outcome.PASS, "fixture: both runs analysed");
        c.record(ITEM, "B", RunMode.Outcome.FAIL, "fixture: adverse outcome, preserved");
        c.record(ITEM, "C", RunMode.Outcome.PASS, "fixture: characterisation only \u2014 non-ASCII basis (\u00fc)");
    }

    /** One analysed run of case A: its applicability event and its two bound timelines. */
    public static void runA(RunMode.Cases c, Path scratch, String run) throws IOException {
        c.evidence().event("12.1 A " + run, Map.of("fixture", true, "run", run));
        c.emit(ITEM, "A", run + "-W1-timeline", source(scratch, run + "-W1.tsv", "t\tW1\t" + run + "\n"));
        c.emit(ITEM, "A", run + "-W2-timeline", source(scratch, run + "-W2.tsv", "t\tW2\t" + run + "\n"));
    }

    /** Places an absence claim (fixture access to the package-visible producer call). */
    public static void claim(RunMode.Cases c, String caseId, String reqId, String reason) throws IOException {
        c.absent(ITEM, caseId, reqId, reason);
    }

    public static Map<String, Object> runRecord(String run, String attempt, String cell) {
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("format", "GAS-GATEB-RUN v1");
        r.put("label", RunMode.FIXTURE_LABEL);
        r.put("run", run);
        r.put("attempt", attempt);
        r.put("cell", cell);
        r.put("items", List.of(ITEM));
        r.put("scopeSha256", "fixture-no-scope");
        return r;
    }

    /** Builds one fixture run under {@code parent}; {@code complete=false} leaves it interrupted (no completion). */
    public static Built build(Path parent, String run, String cell, Producer p, boolean complete, PrintStream echo) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream log = echo == null ? new PrintStream(bytes, true, StandardCharsets.UTF_8)
                : new PrintStream(new TeeStream(bytes, echo), true, StandardCharsets.UTF_8);
        String runTag = run + "-1";
        Path child = parent.resolve(runTag + "-" + cell);
        RunMode mode = RunMode.fixture(child, runTag, cell);
        Path scratch = Files.createTempDirectory("gateb-fixture-src");
        boolean failed;
        Map<String, List<String>> defects;
        try {
            FormalRun.begin(mode.runChild(), runTag, cell, runRecord(run, "1", cell), log);
            Path dir = mode.runDir(ITEM, cell, runTag);
            Files.createDirectory(dir);
            RunMode.Cases closed;
            try (EvidenceWriter ev = new EvidenceWriter(dir); RunMode.Cases cases = mode.new Cases(dir, ev, ITEM)) {
                closed = cases;
                p.produce(cases, scratch);
            }
            failed = closed.reconciliationFailed();
            defects = closed.defects();
            if (complete) {
                Map<String, Object> c = new LinkedHashMap<>();
                c.put("format", "GAS-GATEB-COMPLETION v1");
                c.put("label", RunMode.FIXTURE_LABEL);
                c.put("reconciliation", failed ? "FAILED" : "OK");
                FormalRun.complete(mode.runChild(), runTag, cell, "fixture-no-scope", c, !failed, failed ? 6 : 0, log);
            } else {
                EvidenceWriter.unbind();
            }
        } finally {
            if (EvidenceWriter.runBinding() != null) {
                EvidenceWriter.unbind();
            }
        }
        log.flush();
        List<String> lines = new ArrayList<>(List.of(bytes.toString(StandardCharsets.UTF_8).split("\n")));
        return new Built(child, lines, failed, defects);
    }

    private static final class TeeStream extends java.io.OutputStream {
        private final java.io.OutputStream a;
        private final java.io.OutputStream b;

        TeeStream(java.io.OutputStream a, java.io.OutputStream b) {
            this.a = a;
            this.b = b;
        }

        @Override
        public void write(int x) throws IOException {
            a.write(x);
            b.write(x);
        }

        @Override
        public void write(byte[] buf, int off, int len) throws IOException {
            a.write(buf, off, len);
            b.write(buf, off, len);
        }

        @Override
        public void flush() throws IOException {
            a.flush();
            b.flush();
        }
    }

    /**
     * K-11e producer side: {@code EvidenceFixture <parent dir>} prints a clean fixture run's binding lines to standard
     * output (so the hosted job log retains them) and leaves the labelled run child under the parent for upload.
     */
    public static void main(String[] args) throws IOException {
        Path parent = Path.of(args[0]).toAbsolutePath();
        Files.createDirectories(parent);
        System.out.println(RunMode.FIXTURE_LABEL);
        Built b = build(parent, "fixture" + System.currentTimeMillis(), args.length > 1 ? args[1] : "L16", EvidenceFixture::clean, true,
                System.out);
        System.out.println("FIXTURE run child: " + b.child() + " reconciliation=" + (b.reconciliationFailed() ? "FAILED" : "OK"));
        System.exit(b.reconciliationFailed() ? 1 : 0);
    }
}
