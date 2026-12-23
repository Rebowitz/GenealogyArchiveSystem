package gateb.run;

import gateb.evidence.EvidenceWriter;
import gateb.evidence.LogLines;
import gateb.evidence.Manifest;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * TEST-ONLY run-level records of a formal (or fixture) run child (D4-46 Assignment 40 §3.1 and §3.5): the exclusive
 * run child and binding, {@code run.json} first, and at the end {@code COMPLETION.json}, the run-level manifest and the
 * single {@code GATEB-COMPLETE} line. Shared by {@code GateBRunner} and the evidence-integrity fixtures so that the
 * fixtures exercise the formal code.
 */
public final class FormalRun {

    public static final String RUN_JSON = "run.json";
    public static final String COMPLETION_JSON = "COMPLETION.json";

    private FormalRun() {
    }

    /** Creates the run child exclusively, binds it to {@code log}, and writes and binds {@code run.json}. */
    public static void begin(Path child, String runTag, String cell, Map<String, Object> run, PrintStream log) throws IOException {
        Files.createDirectories(child.getParent());
        Files.createDirectory(child); // exclusive: an existing run child (repeat, copy, replay) refuses before any effect
        EvidenceWriter.bindRunChild(new EvidenceWriter.RunBinding(child, runTag, cell, log));
        String json = LogLines.ascii(EvidenceWriter.Json.write(run)); // ASCII: identical in the file and the log line
        Path rj = child.resolve(RUN_JSON);
        Files.writeString(rj, json + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        log.println(LogLines.line(LogLines.RUNJSON, runTag, cell, json));
        log.println(LogLines.line(LogLines.FILE, runTag, cell, RUN_JSON, Manifest.sha256(rj)));
        log.flush();
    }

    /**
     * The terminal completion record (D4-46 Assignment 46, HI-01). Reconciliation and exit are <b>derived</b> from the
     * dispatch facts, never supplied separately, so the record, the {@code GATEB-COMPLETE} line and the exit cannot
     * disagree; the verifier re-derives every field independently from the bound case and reconciliation lines.
     */
    public record Completion(String label, List<String> items, int scheduledCases, int recordedCases,
                             List<String> reconciliationFailedItems, boolean notImplemented, Map<String, String> vhReport) {
        public Completion {
            items = List.copyOf(items);
            reconciliationFailedItems = List.copyOf(reconciliationFailedItems);
            vhReport = vhReport == null ? Map.of() : Map.copyOf(vhReport);
        }

        public boolean reconOk() {
            return reconciliationFailedItems.isEmpty();
        }

        /** 6 on any reconciliation failure, else 5 when some case in scope is not implemented, else 0. */
        public int exit() {
            return !reconOk() ? 6 : notImplemented ? 5 : 0;
        }

        Map<String, Object> json(String runTag, String cell) {
            Map<String, Object> c = new LinkedHashMap<>();
            c.put("format", FORMAT);
            if (label != null) {
                c.put("label", label);
            }
            c.put("run", runTag);
            c.put("cell", cell);
            c.put("items", items);
            c.put("scheduledCases", scheduledCases);
            c.put("recordedCases", recordedCases);
            c.put("reconciliation", reconOk() ? "OK" : "FAILED");
            c.put("reconciliationFailedItems", reconciliationFailedItems);
            c.put("notImplemented", notImplemented);
            c.put("vhReport", new TreeMap<>(vhReport));
            c.put("exit", exit());
            return c;
        }
    }

    public static final String FORMAT = "GAS-GATEB-COMPLETION v2";

    /**
     * Writes {@code COMPLETION.json} and the run-level manifest, prints {@code GATEB-COMPLETE} as the terminal binding
     * line, and unbinds. Returns the exit status the caller must return.
     */
    public static int complete(Path child, String runTag, String cell, String scopeSha256, Completion completion, PrintStream log)
            throws IOException {
        try {
            Path cj = child.resolve(COMPLETION_JSON);
            Files.writeString(cj, LogLines.ascii(EvidenceWriter.Json.write(completion.json(runTag, cell))) + "\n", StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            log.println(LogLines.line(LogLines.FILE, runTag, cell, COMPLETION_JSON, Manifest.sha256(cj)));
            Path m = Manifest.write(child);
            String msha = Manifest.sha256(m);
            log.println(LogLines.line(LogLines.MANIFEST, runTag, cell, Manifest.NAME, msha));
            log.println(LogLines.line(LogLines.COMPLETE, runTag, cell, "manifest=" + msha, "reconciliation=" + (completion.reconOk() ? "OK" : "FAILED"),
                    "exit=" + completion.exit(), "bind=" + bind(runTag, cell, msha, completion.reconOk(), completion.exit(), scopeSha256)));
            log.flush();
            return completion.exit();
        } finally {
            EvidenceWriter.unbind();
        }
    }

    /** The completion binding digest: ties the run-level manifest, reconciliation and exit to the approved scope. */
    public static String bind(String runTag, String cell, String manifestSha, boolean reconOk, int exit, String scopeSha) {
        return LogLines.sha256Hex("GATEB-COMPLETE v1|" + runTag + "|" + cell + "|" + manifestSha + "|" + (reconOk ? "OK" : "FAILED")
                + "|" + exit + "|" + scopeSha);
    }
}
