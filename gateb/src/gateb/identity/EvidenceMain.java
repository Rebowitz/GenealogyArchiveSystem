package gateb.identity;

import gateb.guard.EvidenceSchedule;
import gateb.guard.OwnerDigestChannel;
import gateb.guard.PersistentGuard;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY D4-44 CP-02 / D4-45 CP-02, CP-05: the host-side evidence verifier. Each subcommand admits its own operation
 * through the persistent-preparation guard (host side, invoked by a script of the bound gateb/vm tree), so the schedule
 * it applies is the one the owner approved for this record; no caller argument names expected members, the retention
 * destination, the receipt digest or the deletion scope. A provision-stage authority (no schedule) admits none of them.
 * <ul>
 *   <li>{@code register <repo> <guest> <vm-guid> <ledger> <record|resume> <script> <case>/a<N>...}: the durable launch
 *       registration (D4-45 CP-02), appended (create/append, DSYNC) to the host authority ledger before the guest starts.</li>
 *   <li>{@code export-verify <repo> <guest> <vm-guid> <export-dir> <ledger> <script>}: the exported {@code exact} and
 *       {@code published} trees against the schedule population and the host registrations; the evidence volume's
 *       top-level listing ({@code VOLUME-ROOT.txt}) must hold no other schedule's directory. Exit 0 VERIFIED or 4.</li>
 *   <li>{@code receipt|cleanup-plan <repo> <workspace> <script> <full|scoped> <guest>=<vm-guid>...}: verify the scope's
 *       exports, every retained member at the destination, then write the canonical receipt for owner review (receipt)
 *       or derive and print the immutable deletion plan (cleanup-plan; requires the owner-approved receipt).</li>
 *   <li>{@code cleanup-start <repo> <workspace> <script> <plan-sha256> <full|scoped> <guest>=<vm-guid>...}: re-derive the
 *       plan now (after confirmation and the final resource admission); refuse unless it is byte-identical; preserve it
 *       create-new at the destination and append {@code CLEANUP-STARTED} durably. PowerShell then consumes that file.</li>
 * </ul>
 * The only replaced effects in the selfcheck are {@link Effects}: the guard admission (owner channel), the retention
 * approval (owner channel), the physical destination location and its volume identity.
 */
public final class EvidenceMain {

    private static final Pattern MANIFEST_LINE = Pattern.compile("([0-9a-f]{64})  exact\\\\(.+)");
    private static final Pattern GUID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
    /** Names a volume root may hold besides the schedule directory. */
    private static final List<String> VOLUME_SYSTEM = List.of("System Volume Information", "$RECYCLE.BIN", "lost+found");

    /** The guard admission of one host operation. */
    @FunctionalInterface
    public interface Admitter {
        PersistentGuard.Verdict admit(Path repo, String operation, String guest, String invokingScript);
    }

    /** The external effects of the verifier (D4-45: the only parts the selfcheck replaces). */
    public record Effects(Admitter admitter, Supplier<OwnerDigestChannel.Reading> retentionApproval, Function<String, Path> destination,
                          Function<Path, String> volumeId) {
    }

    /** Production: the real guard and owner channel, the destination as spelled, the NTFS volume serial. */
    public static final Effects PRODUCTION = new Effects((r, op, g, sc) -> PersistentRequests.admit(r, null, op, g, true, sc),
            () -> OwnerDigestChannel.host(EvidenceSchedule.RETENTION_VARIABLE), Path::of, EvidenceMain::volumeSerial);

    private EvidenceMain() {
    }

    public static void main(String[] args) throws IOException {
        System.exit(run(args, PRODUCTION, System.out));
    }

    /** One subcommand; exit 0 success, 3 authority refused, 4 verification refused, 64 usage. */
    public static int run(String[] a, Effects fx, PrintStream out) throws IOException {
        if (a.length >= 8 && a[0].equals("register")) {
            return register(a, fx, out);
        }
        if (a.length >= 7 && a[0].equals("export-verify")) {
            return exportVerify(a, fx, out);
        }
        if (a.length >= 6 && (a[0].equals("receipt") || a[0].equals("cleanup-plan"))) {
            return retention(a[0], a, 4, null, fx, out);
        }
        if (a.length >= 7 && a[0].equals("cleanup-start")) {
            return retention(a[0], a, 5, a[4], fx, out);
        }
        out.println("usage: EvidenceMain register <repo> <guest> <vm-guid> <ledger> <record|resume> <script> <case/aN>... | export-verify <repo> "
                + "<guest> <vm-guid> <export-dir> <ledger> <script> | receipt|cleanup-plan <repo> <workspace> <script> <full|scoped> <guest>=<guid>... "
                + "| cleanup-start <repo> <workspace> <script> <plan-sha256> <full|scoped> <guest>=<guid>...");
        return 64;
    }

    /** The export label of a guest's population: {@code <schedule id>-<guest suffix>}. */
    public static String label(EvidenceSchedule.Schedule s, String guest) {
        return s.id() + "-" + guest.replaceFirst("^GAS-GateB-", "");
    }

    /** Admission of a host operation that needs the record stage's evidence schedule. */
    static PersistentGuard.Verdict admitWithSchedule(Effects fx, Path repo, String op, String guest, String script, PrintStream out) {
        PersistentGuard.Verdict v = fx.admitter().admit(repo, op, guest, script);
        if (v == null || !v.authorized()) {
            out.println("PROBLEM " + (v == null ? "no admission" : v.detail()));
            return null;
        }
        if (v.schedule() == null) {
            out.println("PROBLEM the admitted authority (stage " + v.record().get("stage") + ") carries no evidence schedule: it grants no "
                    + op + " (provision-stage authority grants no export, retention or cleanup)");
            return null;
        }
        return v;
    }

    static List<String> lines(Path f) throws IOException {
        return Files.isRegularFile(f, LinkOption.NOFOLLOW_LINKS) ? Files.readAllLines(f, StandardCharsets.US_ASCII) : List.of();
    }

    // ---- D4-45 CP-02: durable launch registration ----------------------------------------------------------------------

    static int register(String[] a, Effects fx, PrintStream out) throws IOException {
        Path repo = Path.of(a[1]).toAbsolutePath();
        PersistentGuard.Verdict v = admitWithSchedule(fx, repo, a[5], a[2], a[6], out);
        if (v == null) {
            return 3;
        }
        Path ledger = Path.of(a[4]);
        List<String> attempts = List.of(a).subList(7, a.length);
        String why = EvidenceSchedule.registrationProblem(v.schedule(), v.recordSha256(), a[2], a[3], a[5], attempts, lines(ledger));
        if (why != null) {
            out.println("PROBLEM " + why);
            return 4;
        }
        String line = EvidenceSchedule.launchLine(v.schedule(), v.record(), v.recordSha256(), a[2], a[3], a[5], attempts, Instant.now().toString());
        Files.writeString(ledger, line + "\n", StandardCharsets.US_ASCII, StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE,
                StandardOpenOption.DSYNC);
        List<String> after = lines(ledger);
        if (after.isEmpty() || !after.get(after.size() - 1).equals(line)) {
            out.println("PROBLEM the launch registration did not read back as the ledger's last line");
            return 4;
        }
        out.println("REGISTERED " + line);
        return 0;
    }

    // ---- export ------------------------------------------------------------------------------------------------------

    static int exportVerify(String[] a, Effects fx, PrintStream out) throws IOException {
        Path repo = Path.of(a[1]).toAbsolutePath();
        PersistentGuard.Verdict v = admitWithSchedule(fx, repo, "export", a[2], a[6], out);
        if (v == null) {
            return 3;
        }
        List<String> problems = new ArrayList<>();
        EvidenceSchedule.Population p = verifyExport(v, a[2], a[3], Path.of(a[4]), lines(Path.of(a[5])), problems);
        return report(problems, p, "VERIFIED export of " + a[2] + " against schedule " + v.schedule().id() + " sha256 " + v.schedule().sha256(), out);
    }

    /** The export directory's population (exact, published, the evidence volume's root listing) under this verdict. */
    static EvidenceSchedule.Population verifyExport(PersistentGuard.Verdict v, String guest, String vmGuid, Path dir, List<String> hostLedger,
                                                    List<String> problems) throws IOException {
        Map<String, byte[]> exact = readTree(dir.resolve("exact"), problems);
        Map<String, byte[]> published = readTree(dir.resolve("published"), problems);
        Path root = dir.resolve("VOLUME-ROOT.txt");
        if (!Files.isRegularFile(root, LinkOption.NOFOLLOW_LINKS)) {
            problems.add("no evidence volume root listing VOLUME-ROOT.txt (another schedule's evidence could be concealed)");
        } else {
            for (String n : Files.readAllLines(root, StandardCharsets.UTF_8)) {
                if (!n.isEmpty() && !n.equals(v.schedule().id()) && !VOLUME_SYSTEM.contains(n)) {
                    problems.add("the evidence volume holds " + n + " besides schedule " + v.schedule().id() + ": another schedule's evidence or "
                            + "unexpected content is never concealed (cross-schedule continuation DEFERRED); refused");
                }
            }
        }
        EvidenceSchedule.Population p = EvidenceSchedule.population(v.schedule(), v.record(), v.recordSha256(), guest, vmGuid, hostLedger, exact, published);
        problems.addAll(p.problems());
        return p;
    }

    static int report(List<String> problems, EvidenceSchedule.Population p, String ok, PrintStream out) {
        if (p != null) {
            p.cases().forEach((k, x) -> out.println("CASE " + k + " " + x));
            p.attempts().forEach((k, x) -> out.println("ATTEMPT " + k + " " + x));
        }
        if (!problems.isEmpty()) {
            problems.forEach(x -> out.println("PROBLEM " + x));
            return 4;
        }
        out.println(ok);
        return 0;
    }

    // ---- D4-45 CP-05: retention, plan and start --------------------------------------------------------------------------

    /** The verified retention state of one cleanup scope. */
    record Retention(PersistentGuard.Verdict v, EvidenceSchedule.Schedule s, String mode, Map<String, String> guests, Path dest, String volume,
                     List<EvidenceSchedule.Member> members, Map<String, Path> localOf, Map<String, String> attempts, List<String> problems) {
    }

    static int retention(String verb, String[] a, int first, String expectedPlan, Effects fx, PrintStream out) throws IOException {
        Path repo = Path.of(a[1]).toAbsolutePath();
        Path root = Path.of(a[2]);
        String mode = a[first];
        if (!mode.equals("full") && !mode.equals("scoped")) {
            out.println("PROBLEM the cleanup mode must be given explicitly as full or scoped (never inferred from the guests named)");
            return 4;
        }
        Map<String, String> guests = new TreeMap<>();
        for (int i = first + 1; i < a.length; i++) {
            String[] kv = a[i].split("=", 2);
            if (kv.length != 2 || !GUID.matcher(kv[1]).matches() || guests.put(kv[0], kv[1]) != null) {
                out.println("PROBLEM malformed or duplicated scope entry " + a[i]);
                return 4;
            }
        }
        PersistentGuard.Verdict v = null;
        for (String g : guests.keySet()) {
            v = admitWithSchedule(fx, repo, "cleanup", g, a[3], out);   // the cleanup authority, per guest
            if (v == null) {
                return 3;
            }
        }
        if (v == null) {
            out.println("PROBLEM no guest in the cleanup scope");
            return 4;
        }
        Retention r = verifyRetention(v, mode, guests, root, fx);
        if (verb.equals("receipt")) {
            if (!r.problems().isEmpty()) {
                return report(r.problems(), null, "", out);
            }
            Path receipt = r.dest().resolve(r.s().id()).resolve(EvidenceSchedule.receiptName(mode, guests));
            Files.writeString(receipt, receiptText(r), StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE,
                    StandardOpenOption.DSYNC);
            out.println("RECEIPT written for owner review: " + receipt + " sha256 " + PersistentGuard.sha256(Files.readAllBytes(receipt))
                    + "; it is approved only when the owner sets " + EvidenceSchedule.RETENTION_VARIABLE + " after verifying the retained bytes");
            return 0;
        }
        List<String> problems = new ArrayList<>(r.problems());
        Path schedDir = r.dest().resolve(r.s().id());
        Path receiptPath = schedDir.resolve(EvidenceSchedule.receiptName(mode, guests));
        byte[] receipt = Files.isRegularFile(receiptPath, LinkOption.NOFOLLOW_LINKS) ? Files.readAllBytes(receiptPath) : null;
        String receiptSha = receipt == null ? "none" : PersistentGuard.sha256(receipt);
        if (receipt == null) {
            problems.add("no retention receipt " + receiptPath + " at the approved destination");
        } else {
            OwnerDigestChannel.Reading approved = fx.retentionApproval().get();
            if (approved == null || approved.digest() == null || !approved.digest().strip().equals(receiptSha)) {
                problems.add("unapproved or fabricated retention receipt: its SHA-256 " + receiptSha + " is not the owner-approved digest");
            }
            if (!new String(receipt, StandardCharsets.UTF_8).equals(receiptText(r))) {
                problems.add("the retention receipt does not cover exactly this mode, these guests, the destination volume, every retained member and"
                        + " every attempt (wrong receipt scope)");
            }
        }
        Path ledger = schedDir.resolve("cleanup-ledger.txt");
        String lp = EvidenceSchedule.cleanupLedgerProblem(lines(ledger), sha -> {
            try {
                Path pf = schedDir.resolve("cleanup-plan-" + sha + ".txt");
                return Files.isRegularFile(pf, LinkOption.NOFOLLOW_LINKS) ? Files.readAllBytes(pf) : null;
            } catch (IOException e) {
                return null;
            }
        });
        if (lp != null) {
            problems.add(lp);
        }
        EvidenceSchedule.Plan plan = null;
        if (problems.isEmpty()) {
            plan = plan(r, root, receiptSha, Files.isRegularFile(ledger) ? PersistentGuard.sha256(Files.readAllBytes(ledger)) : "none", problems);
        }
        if (!problems.isEmpty()) {
            return report(problems, null, "", out);
        }
        String text = EvidenceSchedule.planText(plan);
        String sha = PersistentGuard.sha256(text.getBytes(StandardCharsets.UTF_8));
        if (verb.equals("cleanup-plan")) {
            text.lines().forEach(l -> out.println("PLAN " + l));
            out.println("PLAN-SHA256 " + sha);
            return 0;
        }
        if (!sha.equals(expectedPlan)) {
            out.println("PROBLEM the deletion plan derived now (" + sha + ") differs from the confirmed plan " + expectedPlan
                    + ": the evidence, retention or workspace state changed after confirmation; nothing removed");
            return 4;
        }
        Path pf = schedDir.resolve("cleanup-plan-" + sha + ".txt");
        Files.writeString(pf, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE, StandardOpenOption.DSYNC);
        Files.writeString(ledger, Instant.now() + " CLEANUP-STARTED plan=" + sha + " mode=" + mode + " scope=" + EvidenceSchedule.scopeName(mode, guests)
                        + " authority=" + v.record().get("record") + " generation=" + v.record().get("generation") + " receipt_sha256=" + receiptSha + "\n",
                StandardCharsets.US_ASCII, StandardOpenOption.CREATE, StandardOpenOption.APPEND, StandardOpenOption.WRITE, StandardOpenOption.DSYNC);
        out.println("PLAN-FILE " + pf);
        out.println("LEDGER " + ledger);
        out.println("STARTED plan " + sha);
        return 0;
    }

    static String receiptText(Retention r) {
        return EvidenceSchedule.receiptText(r.s(), r.v().record(), r.v().recordSha256(), r.mode(), r.guests(), r.volume(), r.members(), r.attempts());
    }

    /** Host ledgers retained with every receipt (attempt registrations and VM identity records), per scope. */
    static final List<String> HOST_LEDGERS = List.of("Authority/attachments.txt", "vm-ids.txt");

    static Retention verifyRetention(PersistentGuard.Verdict v, String mode, Map<String, String> guests, Path root, Effects fx) throws IOException {
        EvidenceSchedule.Schedule s = v.schedule();
        List<String> problems = new ArrayList<>();
        if (mode.equals("full") && !guests.keySet().equals(s.guests().keySet())) {
            problems.add("a full cleanup names exactly every scheduled guest " + s.guests().keySet() + " (named " + guests.keySet() + ")");
        }
        if (mode.equals("scoped") && guests.size() != 1) {
            problems.add("a scoped cleanup names exactly one guest");
        }
        for (var e : guests.entrySet()) {
            EvidenceSchedule.Guest g = s.guests().get(e.getKey());
            if (g == null || !g.vmGuid().equals(e.getValue())) {
                problems.add("guest " + e.getKey() + " " + e.getValue() + " is not the schedule's identified guest");
            }
        }
        // The destination: real, not redirected, its volume identity observed.
        String spelling = s.header().get("retention_destination");
        Path dest = fx.destination().apply(spelling);
        String volume = "unknown";
        String dp = destinationProblem(dest);
        if (dp != null) {
            problems.add(dp);
        } else {
            volume = fx.volumeId().apply(dest);
            if (volume == null || volume.isBlank() || volume.contains("|") || volume.contains("\n")) {
                problems.add("the retention destination's volume identity is unreadable");
                volume = "unknown";
            }
        }
        Path schedDir = dest.resolve(s.id());
        List<String> ledger = lines(root.resolve("Authority").resolve("attachments.txt"));
        List<EvidenceSchedule.Member> members = new ArrayList<>();
        Map<String, Path> localOf = new TreeMap<>();
        Map<String, String> attempts = new TreeMap<>();
        for (var e : guests.entrySet()) {
            String l = label(s, e.getKey());
            Path exp = root.resolve("Evidence").resolve(l);
            if (!Files.isRegularFile(exp.resolve("COMPLETE"), LinkOption.NOFOLLOW_LINKS) || Files.exists(exp.resolve("INCOMPLETE"), LinkOption.NOFOLLOW_LINKS)) {
                problems.add("export " + l + " is absent or not COMPLETE");
                continue;
            }
            problems.addAll(manifestProblems(exp));
            EvidenceSchedule.Population p = verifyExport(v, e.getKey(), e.getValue(), exp, ledger, problems);
            p.attempts().forEach((k, x) -> attempts.put(k, x));
            p.cases().forEach((k, x) -> {
                if (x.startsWith(EvidenceSchedule.DEFERRED)) {
                    attempts.put(k + "/deferred", "DEFERRED");
                }
            });
            for (var f : readTree(exp, problems).entrySet()) {
                String path = "Evidence/" + l + "/" + f.getKey();
                members.add(new EvidenceSchedule.Member(path, PersistentGuard.sha256(f.getValue()), f.getValue().length));
                localOf.put(path, exp.resolve(f.getKey()));
            }
        }
        String host = "HOST-" + EvidenceSchedule.scopeName(mode, guests);
        for (String h : HOST_LEDGERS) {
            Path local = root.resolve(h);
            if (!Files.isRegularFile(local, LinkOption.NOFOLLOW_LINKS)) {
                problems.add("host record " + h + " is absent (attempt and identity records are required preservation members)");
                continue;
            }
            byte[] b = Files.readAllBytes(local);
            String path = host + "/" + Path.of(h).getFileName();
            members.add(new EvidenceSchedule.Member(path, PersistentGuard.sha256(b), b.length));
            localOf.put(path, local);
        }
        // Every required member re-verified at the destination byte-exactly; no unexpected retained member in scope.
        if (dp == null) {
            for (EvidenceSchedule.Member m : members) {
                Path retained = schedDir.resolve(m.path());
                if (!Files.isRegularFile(retained, LinkOption.NOFOLLOW_LINKS)) {
                    problems.add("retained member " + m.path() + " is missing at the destination");
                } else if (!PersistentGuard.sha256(Files.readAllBytes(retained)).equals(m.sha256())) {
                    problems.add("retained member " + m.path() + " differs from the verified local bytes (altered or substituted)");
                }
            }
            List<String> rp = new ArrayList<>();
            for (var e : guests.entrySet()) {
                for (String k : readTree(schedDir.resolve("Evidence").resolve(label(s, e.getKey())), rp).keySet()) {
                    String path = "Evidence/" + label(s, e.getKey()) + "/" + k;
                    if (members.stream().noneMatch(m -> m.path().equals(path))) {
                        problems.add("unexpected retained member " + path + " at the destination (ambiguous retained population)");
                    }
                }
            }
            problems.addAll(rp);
        }
        return new Retention(v, s, mode, guests, dest, volume, members, localOf, attempts, problems);
    }

    /** Null when the destination exists, is a directory, and neither it nor an ancestor redirects (link, junction, mount). */
    static String destinationProblem(Path dest) {
        try {
            Path abs = dest.toAbsolutePath().normalize();
            if (!Files.exists(abs, LinkOption.NOFOLLOW_LINKS)) {
                return "the retention destination " + dest + " does not exist";
            }
            for (Path p = abs; p != null && p.getNameCount() > 0; p = p.getParent()) {
                BasicFileAttributes at = Files.readAttributes(p, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                if (at.isSymbolicLink() || at.isOther()) {
                    return "the retention destination is redirected at " + p + " (link, junction or reparse point): refused";
                }
            }
            if (!Files.isDirectory(abs, LinkOption.NOFOLLOW_LINKS)) {
                return "the retention destination " + dest + " is not an existing directory";
            }
            String real = abs.toRealPath().toString();
            if (!real.equalsIgnoreCase(abs.toString())) {
                return "the retention destination " + abs + " resolves to " + real + " (redirected or ambiguous spelling): refused";
            }
            return null;
        } catch (IOException | RuntimeException e) {
            return "the retention destination " + dest + " is unreadable: " + e.getClass().getSimpleName();
        }
    }

    /** The NTFS volume serial of the destination (Windows); null when unavailable. */
    static String volumeSerial(Path p) {
        try {
            Object o = Files.getFileStore(p).getAttribute("volume:vsn");
            return o == null ? null : Integer.toHexString((Integer) o);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    /**
     * D4-45 CP-05: the deletion plan derived from the verified retention population. Every target is attributable:
     * guest disks by the disk identifier recorded at creation, guest configuration and state files by the VM GUID in
     * their path, media and authority images and evidence members by SHA-256. Anything unexplained refuses the plan.
     */
    static EvidenceSchedule.Plan plan(Retention r, Path root, String receiptSha, String ledgerSha, List<String> problems) throws IOException {
        EvidenceSchedule.Schedule s = r.s();
        List<String> header = List.of("schedule=" + s.id() + "|" + s.sha256(), "authority=" + r.v().record().get("record") + "|"
                        + r.v().record().get("generation") + "|" + r.v().recordSha256(), "receipt_sha256=" + receiptSha, "mode=" + r.mode(),
                "scope=" + EvidenceSchedule.scopeName(r.mode(), r.guests()), "destination=" + s.header().get("retention_destination") + "|" + r.volume(),
                "ledger_sha256=" + ledgerSha);
        List<String> vms = new ArrayList<>();
        List<String> files = new ArrayList<>();
        List<String> dirs = new ArrayList<>();
        List<String> ids = lines(root.resolve("vm-ids.txt"));
        Map<String, String> memberSha = new TreeMap<>();
        r.members().forEach(m -> memberSha.put(m.path(), m.sha256()));
        for (var e : r.guests().entrySet()) {
            String name = e.getKey();
            String guid = e.getValue();
            String current = last(ids, name);
            boolean retired = ids.contains(name + "-Retired " + guid);
            if (!retired && !guid.equals(current)) {
                problems.add(name + " " + guid + " is neither the current recorded guest (" + current + ") nor retired");
                continue;
            }
            if (!retired) {
                vms.add(name + "|" + guid);
            }
            String folder = name.replaceFirst("^GAS-GateB-", "");
            walk(root, folder, files, dirs, problems, (rel, f) -> {
                String file = f.getFileName().toString();
                String low = file.toLowerCase(Locale.ROOT);
                if (low.endsWith(".vhdx") && file.equalsIgnoreCase(name + ".vhdx")) {
                    return idOf(ids, name + "-System", "disk:");
                }
                if (low.endsWith(".vhdx") && file.equalsIgnoreCase(name + "-Evidence.vhdx")) {
                    return idOf(ids, name + "-Evidence", "disk:");
                }
                if (low.endsWith(".avhdx")) {
                    List<String> ck = ids.stream().filter(x -> x.startsWith(name + "-Checkpoint ")).map(x -> x.split(" ")[1]).toList();
                    return ck.isEmpty() ? null : "disk-in:" + String.join("+", ck);
                }
                if (low.endsWith(".vhdx") || low.endsWith(".vhd") || low.endsWith(".avhd") || low.endsWith(".vhds")) {
                    return null;
                }
                return rel.toLowerCase(Locale.ROOT).contains(guid) ? "vmfile:" + guid : null;
            });
            if (r.mode().equals("scoped")) {
                List<String> ev = children(root.resolve("Evidence"), problems);
                for (String x : ev) {
                    if (x.endsWith("-" + folder) && !x.equals(label(s, name))) {
                        problems.add("Evidence/" + x + " is another export of " + name + " that this receipt does not cover: scoped cleanup cannot separate it"
                                + " from the guest's evidence disk (ambiguous; refused)");
                    }
                }
            }
        }
        if (r.mode().equals("full")) {
            List<String> media = List.of(r.v().record().get("media").split(","));
            walk(root, "ISO", files, dirs, problems, (rel, f) -> {
                String sha = PersistentGuard.sha256(Files.readAllBytes(f));
                String n = f.getFileName().toString();
                return n.equals("SHA256SUMS") || n.equals("SHA256SUMS.gpg") || media.contains(n + ":" + sha) ? "sha256:" + sha : null;
            });
            List<String> authorityImages = ids.stream().filter(x -> x.split(" ")[0].endsWith("-Authority")).map(x -> x.split(" ")[1]).toList();
            walk(root, "Authority", files, dirs, problems, (rel, f) -> {
                String sha = PersistentGuard.sha256(Files.readAllBytes(f));
                String n = f.getFileName().toString();
                if (rel.equals("Authority/attachments.txt")) {
                    String host = "HOST-" + EvidenceSchedule.scopeName(r.mode(), r.guests()) + "/attachments.txt";
                    return sha.equals(memberSha.get(host)) ? "sha256:" + sha : null;
                }
                return n.toLowerCase(Locale.ROOT).endsWith(".iso") && authorityImages.contains(sha) ? "sha256:" + sha : null;
            });
            for (String x : children(root.resolve("Evidence"), problems)) {
                if (r.guests().keySet().stream().noneMatch(g -> label(s, g).equals(x))) {
                    problems.add("Evidence/" + x + " is unexpected, incomplete or out of scope: a full cleanup refuses while it exists (preserved)");
                }
            }
            walk(root, "Evidence", files, dirs, problems, (rel, f) -> {
                String sha = PersistentGuard.sha256(Files.readAllBytes(f));
                return sha.equals(memberSha.get(rel)) ? "sha256:" + sha : null;
            });
            for (String x : children(root, problems)) {
                Path p = root.resolve(x);
                switch (x) {
                    case "Linux", "Windows", "ISO", "Authority", "Evidence", "admitted-generations.txt" -> {
                    }
                    case "vm-ids.txt" -> {
                        String sha = PersistentGuard.sha256(Files.readAllBytes(p));
                        if (sha.equals(memberSha.get("HOST-full/vm-ids.txt"))) {
                            files.add("vm-ids.txt|" + Files.size(p) + "|sha256:" + sha);
                        } else {
                            problems.add("vm-ids.txt differs from its retained copy");
                        }
                    }
                    case "workspace.id" -> files.add("workspace.id|" + Files.size(p) + "|sha256:" + PersistentGuard.sha256(Files.readAllBytes(p)));
                    default -> problems.add("unexpected workspace entry " + x + ": a full cleanup refuses (preserved)");
                }
            }
        }
        return new EvidenceSchedule.Plan(header, vms, files, dirs);
    }

    @FunctionalInterface
    interface Identity {
        String of(String rel, Path file) throws IOException;
    }

    /** Files and directories below {@code root/top} (relative with '/'); links, reparse points and unexplained files refuse. */
    static void walk(Path root, String top, List<String> files, List<String> dirs, List<String> problems, Identity id) throws IOException {
        Path base = root.resolve(top);
        if (!Files.exists(base, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }
        try (var w = Files.walk(base)) {
            for (Path f : w.toList()) {
                BasicFileAttributes at = Files.readAttributes(f, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
                String rel = root.relativize(f).toString().replace('\\', '/');
                if (at.isSymbolicLink() || at.isOther()) {
                    problems.add("unsafe object " + rel + " (link or reparse point): refused, nothing followed");
                } else if (at.isDirectory()) {
                    dirs.add(rel);
                } else {
                    String ident = id.of(rel, f);
                    if (ident == null) {
                        problems.add("unattributable file " + rel + ": not a recorded disk, VM file, approved medium, authority image or verified member"
                                + " (refused; nothing is removed by name)");
                    } else {
                        files.add(rel + "|" + at.size() + "|" + ident);
                    }
                }
            }
        }
    }

    static List<String> children(Path dir, List<String> problems) {
        if (!Files.isDirectory(dir, LinkOption.NOFOLLOW_LINKS)) {
            return List.of();
        }
        try (var st = Files.list(dir)) {
            return st.map(p -> p.getFileName().toString()).sorted().toList();
        } catch (IOException e) {
            problems.add(dir + " unreadable");
            return List.of();
        }
    }

    static String last(List<String> ids, String key) {
        String v = null;
        for (String l : ids) {
            String[] t = l.split(" ");
            if (t.length >= 2 && t[0].equals(key)) {
                v = t[1];
            }
        }
        return v;
    }

    static String idOf(List<String> ids, String key, String prefix) {
        String v = last(ids, key);
        return v == null ? null : prefix + v;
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
}
