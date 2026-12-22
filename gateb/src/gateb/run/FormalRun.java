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
import java.util.Map;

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

    /** Writes {@code COMPLETION.json} and the run-level manifest, prints {@code GATEB-COMPLETE}, and unbinds. */
    public static void complete(Path child, String runTag, String cell, String scopeSha256, Map<String, Object> completion,
                                boolean reconOk, int exit, PrintStream log) throws IOException {
        try {
            Path cj = child.resolve(COMPLETION_JSON);
            Files.writeString(cj, EvidenceWriter.Json.write(completion) + "\n", StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW,
                    StandardOpenOption.WRITE);
            log.println(LogLines.line(LogLines.FILE, runTag, cell, COMPLETION_JSON, Manifest.sha256(cj)));
            Path m = Manifest.write(child);
            String msha = Manifest.sha256(m);
            log.println(LogLines.line(LogLines.MANIFEST, runTag, cell, Manifest.NAME, msha));
            log.println(LogLines.line(LogLines.COMPLETE, runTag, cell, "manifest=" + msha, "reconciliation=" + (reconOk ? "OK" : "FAILED"),
                    "exit=" + exit, "bind=" + bind(runTag, cell, msha, reconOk, exit, scopeSha256)));
            log.flush();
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
