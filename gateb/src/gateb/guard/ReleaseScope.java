package gateb.guard;

import gateb.evidence.LogLines;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Pattern;

/**
 * TEST-ONLY immutable canonical release scope {@code gateb/formal/RELEASE.scope} (D4-46 Assignment 40 §2.2; implemented
 * under Assignment 44). Exactly these nine lines, in this order, LF line endings, one trailing newline, nothing else:
 * <pre>
 * GAS-GATEB-SCOPE v1
 * kind=formal|control
 * label=RA-YYYYMMDD-NN            (kind=formal; human reference only)
 * label=RC-YYYYMMDD-NN[-FAILAFTER] (kind=control; FAILAFTER makes the control job fail after its check, for K-4)
 * executable=&lt;40-hex E&gt;
 * cells=L16,L18,W16,W18
 * partition=gateb/formal/partition-&lt;name&gt;.txt
 * partition-sha256=&lt;64-hex git-blob digest&gt;
 * period=&lt;printable text&gt;
 * preserve=&lt;printable text: AU-10 preservation-destination identity&gt;
 * </pre>
 * {@code scope-sha256} is the SHA-256 of these exact bytes as a git blob (never the working tree). Any deviation refuses.
 * Period and destination are bound and displayed only: never a clock window, never a storage permission (C.3(5)).
 */
public final class ReleaseScope {

    public static final String PATH = "gateb/formal/RELEASE.scope";
    public static final String HEADER = "GAS-GATEB-SCOPE v1";
    public static final List<String> CELLS = List.of("L16", "L18", "W16", "W18");
    public static final String CELLS_LINE = "L16,L18,W16,W18";
    private static final String[] KEYS = {"kind", "label", "executable", "cells", "partition", "partition-sha256", "period", "preserve"};
    private static final Pattern FORMAL_LABEL = Pattern.compile("RA-20[0-9]{6}-[0-9]{2}");
    private static final Pattern CONTROL_LABEL = Pattern.compile("RC-20[0-9]{6}-[0-9]{2}(-FAILAFTER)?");
    private static final Pattern HEX40 = Pattern.compile("[0-9a-f]{40}");
    private static final Pattern HEX64 = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern PARTITION = Pattern.compile("gateb/formal/partition-([a-z0-9][a-z0-9-]{0,40})\\.txt");
    private static final Pattern PRINTABLE = Pattern.compile("[\\x20-\\x7E]{1,200}");

    private ReleaseScope() {
    }

    /** A parsed scope. {@code sha256} is the digest of the exact bytes parsed. */
    public record Scope(String kind, String label, String executable, List<String> cells, String partition, String partitionName,
                        String partitionSha256, String period, String preserve, String sha256) {
        public boolean formal() {
            return kind.equals("formal");
        }

        public boolean failAfter() {
            return kind.equals("control") && label.endsWith("-FAILAFTER");
        }
    }

    /** The parsed scope, or the reason for refusal. */
    public record Parsed(Scope scope, String refusal) {
    }

    static Parsed refuse(String why) {
        return new Parsed(null, why);
    }

    public static Parsed parse(byte[] bytes) {
        if (bytes == null) {
            return refuse("no release scope (" + PATH + " absent at the head commit)");
        }
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();
        } catch (CharacterCodingException e) {
            return refuse("scope is not valid UTF-8");
        }
        if (text.indexOf('\r') >= 0 || !text.endsWith("\n") || text.endsWith("\n\n")) {
            return refuse("scope is not canonical (LF only, exactly one trailing newline)");
        }
        String[] lines = text.substring(0, text.length() - 1).split("\n", -1);
        if (lines.length != KEYS.length + 1) {
            return refuse("scope has " + lines.length + " lines; exactly " + (KEYS.length + 1) + " are required (decision-only or extra lines refuse)");
        }
        if (!lines[0].equals(HEADER)) {
            return refuse("scope header is not '" + HEADER + "'");
        }
        String[] v = new String[KEYS.length];
        for (int i = 0; i < KEYS.length; i++) {
            String l = lines[i + 1];
            String prefix = KEYS[i] + "=";
            if (!l.startsWith(prefix)) {
                return refuse("scope line " + (i + 2) + " must be '" + prefix + "...' (fixed key order)");
            }
            v[i] = l.substring(prefix.length());
        }
        String kind = v[0];
        if (!kind.equals("formal") && !kind.equals("control")) {
            return refuse("scope kind '" + kind + "' is neither formal nor control");
        }
        if (kind.equals("formal") ? !FORMAL_LABEL.matcher(v[1]).matches() : !CONTROL_LABEL.matcher(v[1]).matches()) {
            return refuse("scope label '" + v[1] + "' is not a run-authorization identity for kind=" + kind
                    + " (RA-YYYYMMDD-NN formal; RC-YYYYMMDD-NN control); a decision-only value refuses");
        }
        if (!HEX40.matcher(v[2]).matches()) {
            return refuse("scope executable is not a full 40-hex commit");
        }
        if (!v[3].equals(CELLS_LINE)) {
            return refuse("scope cells '" + v[3] + "' are not exactly " + CELLS_LINE + " (subset, superset, duplicate or reorder refuses)");
        }
        var pm = PARTITION.matcher(v[4]);
        if (!pm.matches()) {
            return refuse("scope partition '" + v[4] + "' is not gateb/formal/partition-<name>.txt");
        }
        if (!HEX64.matcher(v[5]).matches()) {
            return refuse("scope partition-sha256 is not 64 lower-case hex");
        }
        if (!PRINTABLE.matcher(v[6]).matches() || !PRINTABLE.matcher(v[7]).matches()) {
            return refuse("scope period and preserve must be printable text (1-200 characters)");
        }
        String sha = LogLines.hex(LogLines.sha256(bytes));
        return new Parsed(new Scope(kind, v[1], v[2], CELLS, v[4], pm.group(1), v[5], v[6], v[7], sha), null);
    }

    /** Renders a canonical scope (used by the release procedure helper and the fixtures). */
    public static String render(String kind, String label, String executable, String partition, String partitionSha, String period,
                                String preserve) {
        return HEADER + "\nkind=" + kind + "\nlabel=" + label + "\nexecutable=" + executable + "\ncells=" + CELLS_LINE + "\npartition="
                + partition + "\npartition-sha256=" + partitionSha + "\nperiod=" + period + "\npreserve=" + preserve + "\n";
    }
}
