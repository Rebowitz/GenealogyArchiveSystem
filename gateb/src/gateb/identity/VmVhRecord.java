package gateb.identity;

import gateb.guard.PersistentGuard;
import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY V-H recorder for the owner-hosted VMs (plan §5.5 points 5 and 6; D4-37 AU-4 OD-R3 A). <b>Refuses unless
 * AU-9 is recorded.</b> Run inside a VM after each event of the procedure in {@code gateb/vm/README.md} (Step 7). It
 * reads the machine identifier in a fresh JVM under each account (Linux: the service user and root; Windows: two
 * virtual service accounts through the pinned WinSW, and the administrator) and appends one line per account to the
 * records file:
 * <pre>EVENT=&lt;event&gt; ACCOUNT=&lt;account&gt; RESULT=VALID sha256=&lt;16 hex&gt; SOURCE=&lt;source&gt; AT=&lt;instant&gt;</pre>
 * or {@code RESULT=REFUSED REASON=…}. The identifier itself is never written (only a SHA-256 prefix, which preserves
 * equality). Arguments: repository root, event label, records file; Windows also needs {@code GATEB_WINSW}.
 */
public final class VmVhRecord {

    private static final Pattern MID = Pattern.compile("MACHINE-ID (VALID|REFUSED)( source=(.*?) value=(\\S+))?(.*)$");

    private VmVhRecord() {
    }

    public static void main(String[] args) throws Exception {
        Path repo = Path.of(args[0]).toAbsolutePath();
        if (args.length != 5 || !(args[4].equals("V-H-5") || args[4].equals("V-H-6"))) {
            System.err.println("usage: VmVhRecord <repo> <event> <records> <guest> V-H-5|V-H-6");
            System.exit(64);
        }
        // D4-41 CP-06: the separate persistent-preparation authority (never AU-9).
        PersistentGuard.Verdict admitted = PersistentRequests.admit(repo, args[4], "record", args[3], false, null);
        String event = args[1];
        Path records = Path.of(args[2]);
        PersistentRequests.requireInAttempt(admitted, records);   // D4-44 CP-02
        String authority = "LABEL=" + PersistentGuard.CLASSIFICATION.replace(' ', '_') + " EVENT=" + event + "-authority "
                + PersistentRequests.admissionLine(admitted) + " AT=" + Instant.now() + "\n";
        Files.writeString(records, authority, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        System.out.print(authority);
        HostSetup host = new HostSetup();
        try {
            Path classes = host.subjectClasses(repo.resolve("gateb/target/classes"));
            Path work = host.workDirectory();
            String winsw = System.getenv("GATEB_WINSW");
            Launcher launcher = new Launcher(work, classes, winsw == null ? null : Path.of(winsw));
            List<Account> accounts;
            if (host.windows()) {
                accounts = List.of(Account.windowsWeb(), Account.windowsWorker(), Account.SELF);
            } else {
                host.linuxServiceUser();
                accounts = List.of(Account.linuxUser(HostSetup.LINUX_SERVICE_USER), Account.linuxRoot());
            }
            int i = 0;
            for (Account a : accounts) {
                var l = launcher.launch("vm-vh-" + (++i), a, "machine-id");
                Matcher m = launcher.awaitLine(l.name, MID, Duration.ofSeconds(90));
                launcher.confirmExit(l, Duration.ofSeconds(60));
                launcher.uninstall(l);
                String line = "LABEL=" + PersistentGuard.CLASSIFICATION.replace(' ', '_') + " EVENT=" + event + " ACCOUNT=" + a.name() + " RESULT=" + (m.group(1).equals("VALID")
                        ? "VALID sha256=" + sha(m.group(4)) + " SOURCE=" + m.group(3).replace(' ', '_')
                        : "REFUSED REASON=" + m.group(5).strip().replace(' ', '_')) + " AT=" + Instant.now() + "\n";
                Files.writeString(records, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
                System.out.print(line);
            }
            if (PersistentRequests.lastPhase(admitted)) {
                PersistentRequests.closeAttempt(admitted, "COMPLETE");
            }
        } catch (Exception | Error e) {
            PersistentRequests.closeAttempt(admitted, "FAILED");   // D4-44 CP-02: an adverse attempt is recorded and preserved
            throw e;
        } finally {
            host.cleanup();
        }
    }

    static String sha(String v) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.UTF_8)))
                .substring(0, 16);
    }
}
