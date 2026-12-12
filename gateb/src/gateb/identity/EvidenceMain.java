package gateb.identity;

import gateb.guard.EvidenceSchedule;
import gateb.guard.OwnerDigestChannel;
import gateb.guard.PersistentGuard;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-44 CP-02 (D4-43-IR-02): the host-side evidence verifier for export completeness and cleanup eligibility.
 * Each subcommand admits its own operation through {@link PersistentRequests#admit} (host side, invoked by a script of
 * the bound gateb/vm tree), so the schedule it applies is the one the owner approved for this record; no caller
 * argument names the expected members, the retention destination or the receipt digest.
 * <ul>
 *   <li>{@code export-verify <repo> <guest> <vm-guid> <export-dir> <attachment-ledger> <invoking-script>}: the exported
 *       {@code exact} tree and the sanitized {@code published} tree against the schedule's population for the guest
 *       ({@link EvidenceSchedule#population}), with host attachment provenance for exactly this generation and record.
 *       Exit 0 and {@code VERIFIED} lines, or exit 4 and {@code PROBLEM} lines (the export stays INCOMPLETE).</li>
 *   <li>{@code cleanup-verify <repo> <workspace-root> <invoking-script> <retention-commit|-> <guest>=<vm-guid>...}:
 *       every required export of the scope COMPLETE and re-verified locally and at the schedule's retention destination,
 *       the population re-derived, the owner-approved receipt (and, for a git-backed model, the commit object and its
 *       content), and no ambiguous earlier cleanup. Exit 0 with {@code ELIGIBLE}, else 4.</li>
 *   <li>{@code receipt ...} (same arguments as cleanup-verify): writes the canonical receipt text for the scope to the
 *       destination (create-new) for the owner to review and approve; it is never approved by being written.</li>
 * </ul>
 */
public final class EvidenceMain {

    private static final Pattern MANIFEST_LINE = Pattern.compile("([0-9a-f]{64})  exact\\\\(.+)");

    private EvidenceMain() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length >= 7 && args[0].equals("export-verify")) {
            System.exit(exportVerify(args));
        }
        if (args.length >= 6 && (args[0].equals("cleanup-verify") || args[0].equals("receipt"))) {
            System.exit(cleanup(args));
        }
        System.err.println("usage: EvidenceMain export-verify <repo> <guest> <vm-guid> <export-dir> <ledger> <script> | "
                + "cleanup-verify|receipt <repo> <workspace-root> <script> <commit|-> <guest>=<vm-guid>...");
        System.exit(64);
    }

    /** The export label of a guest's population: {@code <schedule id>-<guest suffix>}. */
    public static String label(EvidenceSchedule.Schedule s, String guest) {
        return s.id() + "-" + guest.replaceFirst("^GAS-GateB-", "");
    }

    static int exportVerify(String[] a) throws IOException {
        Path repo = Path.of(a[1]).toAbsolutePath();
        PersistentGuard.Verdict v = PersistentRequests.admit(repo, null, "export", a[2], true, a[6]);
        Path dest = Path.of(a[4]);
        List<String> ledger = Files.isRegularFile(Path.of(a[5])) ? Files.readAllLines(Path.of(a[5]), StandardCharsets.US_ASCII) : List.of();
        List<String> problems = new ArrayList<>();
        Map<String, byte[]> exact = readTree(dest.resolve("exact"), problems);
        Map<String, byte[]> published = readTree(dest.resolve("published"), problems);
        EvidenceSchedule.Population p = EvidenceSchedule.population(v.schedule(), v.record(), v.recordSha256(), a[2],
                EvidenceSchedule.applicableAttachments(ledger, a[3], v.record().get("generation"), v.recordSha256()), exact, published);
        problems.addAll(p.problems());
        return report(problems, p, "VERIFIED export of " + a[2] + " against schedule " + v.schedule().id() + " sha256 " + v.schedule().sha256());
    }

    static int report(List<String> problems, EvidenceSchedule.Population p, String ok) {
        if (p != null) {
            p.cases().forEach((k, x) -> System.out.println("CASE " + k + " " + x));
            p.attempts().forEach((k, x) -> System.out.println("ATTEMPT " + k + " " + x));
        }
        if (!problems.isEmpty()) {
            problems.forEach(x -> System.out.println("PROBLEM " + x));
            return 4;
        }
        System.out.println(ok);
        return 0;
    }

    static int cleanup(String[] a) throws IOException {
        Path repo = Path.of(a[1]).toAbsolutePath();
        Path root = Path.of(a[2]);
        String commit = a[4].equals("-") ? null : a[4];
        Map<String, String> guests = new TreeMap<>();
        for (int i = 5; i < a.length; i++) {
            String[] kv = a[i].split("=", 2);
            if (kv.length != 2 || guests.put(kv[0], kv[1]) != null) {
                System.out.println("PROBLEM malformed or duplicated scope entry " + a[i]);
                return 4;
            }
        }
        PersistentGuard.Verdict v = null;
        for (String g : guests.keySet()) {
            v = PersistentRequests.admit(repo, null, "cleanup", g, true, a[3]);   // the cleanup authority, per guest
        }
        EvidenceSchedule.Schedule s = v.schedule();
        String scope = guests.size() == 1 ? guests.keySet().iterator().next().replaceFirst("^GAS-GateB-", "") : "all";
        if (guests.size() != 1 && !guests.keySet().equals(new java.util.TreeSet<>(s.guests().keySet()))) {
            System.out.println("PROBLEM a full cleanup names every scheduled guest " + s.guests().keySet());
            return 4;
        }
        Path dest = Path.of(s.header().get("retention_destination")).resolve(s.id());
        List<String> problems = new ArrayList<>();
        Map<String, String> labels = new TreeMap<>();
        Map<String, String> local = new TreeMap<>();
        Map<String, String> retained = new TreeMap<>();
        Map<String, String> attempts = new TreeMap<>();
        List<String> ledger = Files.isRegularFile(root.resolve("Authority").resolve("attachments.txt"))
                ? Files.readAllLines(root.resolve("Authority").resolve("attachments.txt"), StandardCharsets.US_ASCII) : List.of();
        for (var e : guests.entrySet()) {
            String l = label(s, e.getKey());
            labels.put(e.getKey(), l);
            Path exp = root.resolve("Evidence").resolve(l);
            if (!Files.isRegularFile(exp.resolve("COMPLETE")) || Files.exists(exp.resolve("INCOMPLETE"))) {
                problems.add("export " + l + " is absent or not COMPLETE");
                continue;
            }
            List<String> mp = manifestProblems(exp);
            List<String> rp = manifestProblems(dest.resolve(l));
            if (mp.isEmpty()) {
                local.put(l, PersistentGuard.sha256(Files.readAllBytes(exp.resolve("SHA256SUMS-exact.txt"))));
            } else {
                problems.addAll(mp);
            }
            if (rp.isEmpty()) {
                retained.put(l, PersistentGuard.sha256(Files.readAllBytes(dest.resolve(l).resolve("SHA256SUMS-exact.txt"))));
            }
            List<String> tp = new ArrayList<>();
            EvidenceSchedule.Population p = EvidenceSchedule.population(s, v.record(), v.recordSha256(), e.getKey(),
                    EvidenceSchedule.applicableAttachments(ledger, e.getValue(), v.record().get("generation"), v.recordSha256()),
                    readTree(exp.resolve("exact"), tp), readTree(exp.resolve("published"), tp));
            problems.addAll(tp);
            problems.addAll(p.problems());
            p.attempts().forEach((k, x) -> attempts.put(k, x));
            p.cases().forEach((k, x) -> {
                if (x.startsWith(EvidenceSchedule.DEFERRED)) {
                    attempts.put(k + "/deferred", "DEFERRED");
                }
            });
        }
        boolean git = s.header().get("retention_receipt").startsWith("git:");
        Path receiptPath = dest.resolve(EvidenceSchedule.receiptName(s, scope, false));
        if (a[0].equals("receipt")) {
            if (!problems.isEmpty()) {
                return report(problems, null, "");
            }
            Files.createDirectories(dest);
            Files.writeString(receiptPath, EvidenceSchedule.receiptText(s, scope, local, attempts), StandardCharsets.UTF_8,
                    java.nio.file.StandardOpenOption.CREATE_NEW);
            System.out.println("RECEIPT written for owner review: " + receiptPath + " sha256 " + PersistentGuard.sha256(Files.readAllBytes(receiptPath))
                    + (git ? " (commit it as " + EvidenceSchedule.receiptName(s, scope, true) + ")" : "") + "; it is approved only when the owner sets "
                    + EvidenceSchedule.RETENTION_VARIABLE);
            return 0;
        }
        byte[] receipt = Files.isRegularFile(receiptPath, LinkOption.NOFOLLOW_LINKS) ? Files.readAllBytes(receiptPath) : null;
        OwnerDigestChannel.Reading approved = OwnerDigestChannel.host(EvidenceSchedule.RETENTION_VARIABLE);
        EvidenceSchedule.GitObservation obs = git && commit != null ? observeGit(repo, commit, EvidenceSchedule.receiptName(s, scope, true)) : null;
        problems = EvidenceSchedule.retentionProblems(s, scope, receipt, approved.digest(), labels, local, retained, attempts, problems, commit, obs);
        Path cl = dest.resolve("cleanup-ledger.txt");
        if (Files.isRegularFile(cl)) {
            String lp = EvidenceSchedule.ledgerProblem(s, Files.readAllLines(cl, StandardCharsets.US_ASCII), PersistentGuard.sha256(Files.readAllBytes(cl)));
            if (lp != null) {
                problems.add(lp);
            }
        }
        if (problems.isEmpty()) {
            System.out.println("LEDGER " + cl);
        }
        return report(problems, null, "ELIGIBLE cleanup of " + guests.keySet() + " under schedule " + s.id() + " receipt sha256 "
                + PersistentGuard.sha256(receipt));
    }

    /**
     * Every regular file below {@code dir} (relative path with '/'), bounded; a link, reparse point or other object is a
     * problem and nothing is followed. An absent directory is an empty tree.
     */
    public static Map<String, byte[]> readTree(Path dir, List<String> problems) {
        Map<String, byte[]> out = new TreeMap<>();
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) {
            return out;
        }
        try (var w = Files.walk(dir)) {
            for (Path f : w.toList()) {
                BasicFileAttributes at = Files.readAttributes(f, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (at.isSymbolicLink() || at.isOther()) {
                    problems.add("unsafe object type " + f);
                } else if (at.isRegularFile()) {
                    if (out.size() >= 4000 || at.size() > 256L * 1024 * 1024) {
                        problems.add("evidence tree " + dir + " exceeds its bounds");
                        return out;
                    }
                    out.put(dir.relativize(f).toString().replace('\\', '/'), Files.readAllBytes(f));
                }
            }
        } catch (IOException | RuntimeException e) {
            problems.add("evidence tree " + dir + " unreadable: " + e.getClass().getSimpleName());
        }
        return out;
    }

    /** The export's SHA256SUMS-exact.txt re-verifies every file of its exact tree, and lists no other. */
    public static List<String> manifestProblems(Path export) {
        List<String> problems = new ArrayList<>();
        Path m = export.resolve("SHA256SUMS-exact.txt");
        if (!Files.isRegularFile(m, LinkOption.NOFOLLOW_LINKS)) {
            problems.add("no manifest at " + export);
            return problems;
        }
        Map<String, String> listed = new LinkedHashMap<>();
        try {
            for (String l : Files.readAllLines(m, StandardCharsets.US_ASCII)) {
                Matcher x = MANIFEST_LINE.matcher(l);
                if (!x.matches() || listed.put(x.group(2).replace('\\', '/'), x.group(1)) != null) {
                    problems.add("malformed or duplicated manifest line in " + m);
                }
            }
        } catch (IOException e) {
            problems.add("manifest " + m + " unreadable");
            return problems;
        }
        if (listed.isEmpty()) {
            problems.add("empty manifest " + m);
        }
        Map<String, byte[]> tree = readTree(export.resolve("exact"), problems);
        for (var e : listed.entrySet()) {
            byte[] b = tree.get(e.getKey());
            if (b == null) {
                problems.add(export + ": listed file " + e.getKey() + " is missing");
            } else if (!PersistentGuard.sha256(b).equals(e.getValue())) {
                problems.add(export + ": " + e.getKey() + " does not match its manifest digest");
            }
        }
        for (String k : tree.keySet()) {
            if (!listed.containsKey(k)) {
                problems.add(export + ": " + k + " is not listed in the manifest");
            }
        }
        return problems;
    }

    /** The retention commit as git sees it in {@code repo}: object type, origin URL, the receipt's bytes at the commit. */
    public static EvidenceSchedule.GitObservation observeGit(Path repo, String commit, String receiptPath) {
        String type = git(repo, "cat-file", "-t", commit);
        String url = git(repo, "config", "--get", "remote.origin.url");
        byte[] receipt = null;
        if ("commit".equals(type)) {
            String show = git(repo, "show", commit + ":" + receiptPath);
            receipt = show == null ? null : show.getBytes(StandardCharsets.UTF_8);
        }
        return new EvidenceSchedule.GitObservation(type, url, receipt);
    }

    /** One bounded git invocation; null on failure. Output is returned exactly (only one trailing LF trimmed for refs). */
    public static String git(Path repo, String... args) {
        List<String> cmd = new ArrayList<>(List.of("git", "-C", repo.toString()));
        cmd.addAll(List.of(args));
        try {
            Process p = new ProcessBuilder(cmd).redirectError(ProcessBuilder.Redirect.DISCARD).start();
            byte[] out = p.getInputStream().readNBytes(1 << 20);
            if (!p.waitFor(60, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                return null;
            }
            if (p.exitValue() != 0) {
                return null;
            }
            String s = new String(out, StandardCharsets.UTF_8);
            return args[0].equals("show") ? s : s.strip();
        } catch (IOException e) {
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
