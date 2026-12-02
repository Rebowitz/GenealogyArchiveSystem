package gateb.run;

import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;
import gateb.harness.Launcher.Launched;
import gateb.identity.MachineIdentifier;
import gateb.identity.VhEvaluator;
import gateb.run.RunMode.Outcome;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY V-H runner (plan §5.5; D4-34 OD-8 A), points 1–4 on the cell. Points 5 and 6 (stability across reboot,
 * service restart and OS update; clone behaviour) need persistent hosts and run in the owner-hosted VMs (D4-37 AU-4
 * OD-R3 A) with the same probe and {@link VhEvaluator}.
 * <ul>
 *   <li>Point 1: the probe runs in a fresh JVM under each account (Linux: harness user, service user, root; Windows:
 *       two virtual service accounts and the administrator).</li>
 *   <li>Point 2 (Windows): the {@code reg.exe} read path, and its own failure modes on an absent key and an absent
 *       value; never by modifying the real source.</li>
 *   <li>Points 3 and 4: format validation and every invalid case, through the same parsing and reading functions:
 *       on Linux with real files in a scratch directory (missing, empty, {@code uninitialized}, malformed, unreadable,
 *       dangling link); on Windows with recorded {@code reg.exe} output shapes and the real absent-key path.</li>
 * </ul>
 * The identifier itself is recorded only as a SHA-256 prefix (AU-10: no sensitive host information).
 */
public final class VhRunner implements ItemRunner {

    private static final Pattern MID = Pattern.compile("MACHINE-ID (VALID|REFUSED)( source=(.*?) value=(\\S+))?(.*)$");
    private static final Duration T = Duration.ofSeconds(90);

    @Override
    public String item() {
        return "V-H";
    }

    @Override
    public void run(Context ctx) throws Exception {
        HostSetup host = new HostSetup();
        List<Launched> launched = new ArrayList<>();
        Launcher launcher = null;
        try {
            Path classes = host.subjectClasses(ctx.repositoryRoot().resolve("gateb/target/classes"));
            Path work = host.workDirectory();
            String winsw = System.getenv("GATEB_WINSW");
            launcher = new Launcher(work, classes, winsw == null ? null : Path.of(winsw));
            List<Account> accounts;
            if (host.windows()) {
                accounts = List.of(Account.windowsVirtual("GasGatebVhWeb"), Account.windowsVirtual("GasGatebVhWorker"), Account.SELF);
            } else {
                host.linuxServiceUser();
                accounts = List.of(Account.SELF, Account.linuxUser(HostSetup.LINUX_SERVICE_USER), Account.linuxRoot());
            }
            List<VhEvaluator.Observation> obs = new ArrayList<>();
            Map<String, Object> e = new LinkedHashMap<>();
            int i = 0;
            for (Account a : accounts) {
                Launched l = launcher.launch("vh-" + (++i), a, "machine-id");
                launched.add(l);
                Matcher m = launcher.awaitLine(l.name, MID, T);
                launcher.confirmExit(l, T);
                boolean valid = m.group(1).equals("VALID");
                String value = valid ? m.group(4) : null;
                obs.add(new VhEvaluator.Observation("cell", a.name() + " (as " + l.reportedUser + ")", valid, value,
                        valid ? m.group(3) : m.group(5)));
                e.put(a.name(), valid ? "VALID " + m.group(3) + " sha256:" + hash(value) : "REFUSED " + m.group(5));
            }
            ctx.cases().evidence().event("V-H point 1", e);
            VhEvaluator.Verdict v1 = VhEvaluator.accounts(obs);
            ctx.cases().record(item(), "1", Outcome.valueOf(v1.outcome()), v1.basis().replaceAll("[0-9a-f-]{32,36}", "<id>")
                    + "; values recorded as SHA-256 prefixes: " + e);

            if (host.windows()) {
                windowsPoints(ctx);
            } else {
                ctx.cases().record(item(), "2", Outcome.NOT_RUN, "Windows-only test point (reg.exe read path); not applicable on Linux");
                linuxPoints(ctx);
            }
        } finally {
            if (launcher != null) {
                for (Launched l : launched) {
                    launcher.uninstall(l);
                }
            }
            host.cleanup();
        }
    }

    private void windowsPoints(Context ctx) throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        MachineIdentifier.Result real = MachineIdentifier.readWindows();
        MachineIdentifier.Result absentKey = MachineIdentifier.readWindows("HKLM\\SOFTWARE\\GatebAbsentKey" + UUID.randomUUID()
                .toString().replace("-", ""), "MachineGuid");
        MachineIdentifier.Result absentValue = MachineIdentifier.readWindows("HKLM\\SOFTWARE\\Microsoft\\Cryptography",
                "GatebAbsentValue");
        e.put("real", real instanceof MachineIdentifier.Valid v ? "VALID " + v.source() + " sha256:" + hash(v.value()) : real.toString());
        e.put("absentKey", absentKey.toString());
        e.put("absentValue", absentValue.toString());
        boolean p2 = real instanceof MachineIdentifier.Valid && absentKey instanceof MachineIdentifier.Refused
                && absentValue instanceof MachineIdentifier.Refused;
        ctx.cases().evidence().event("V-H point 2", e);
        ctx.cases().record(item(), "2", p2 ? Outcome.PASS : Outcome.FAIL, "reg.exe read path: real source " + e.get("real")
                + "; absent key " + absentKey + "; absent value " + absentValue);

        String src = "recorded reg.exe output";
        Map<String, MachineIdentifier.Result> shapes = new LinkedHashMap<>();
        shapes.put("valid upper-case GUID", MachineIdentifier.parseRegQuery(src,
                "\r\nHKEY_LOCAL_MACHINE\\SOFTWARE\\Microsoft\\Cryptography\r\n    MachineGuid    REG_SZ    0A1B2C3D-4E5F-6A7B-8C9D-0E1F2A3B4C5D\r\n"));
        shapes.put("empty", MachineIdentifier.parseRegQuery(src, "    MachineGuid    REG_SZ    \r\n"));
        shapes.put("malformed", MachineIdentifier.parseRegQuery(src, "    MachineGuid    REG_SZ    not-a-guid\r\n"));
        shapes.put("wrong type", MachineIdentifier.parseRegQuery(src, "    MachineGuid    REG_BINARY    00ff\r\n"));
        shapes.put("two values", MachineIdentifier.parseRegQuery(src,
                "    MachineGuid    REG_SZ    0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d\r\n    MachineGuid    REG_SZ    1a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d\r\n"));
        shapes.put("all zero", MachineIdentifier.parseRegQuery(src, "    MachineGuid    REG_SZ    00000000-0000-0000-0000-000000000000\r\n"));
        shapes.put("no output", MachineIdentifier.parseRegQuery(src, ""));
        record34(ctx, shapes, "valid upper-case GUID", "absent key and value (real reg.exe failures): " + absentKey + "; " + absentValue
                + ". Unreadable (permission) is the reg.exe non-zero exit path, exercised by the absent key; the real "
                + "source's ACL is not modified");
    }

    private void linuxPoints(Context ctx) throws Exception {
        Path d = Files.createTempDirectory("gateb-vh");
        Map<String, MachineIdentifier.Result> shapes = new LinkedHashMap<>();
        Path valid = Files.writeString(d.resolve("valid"), "0123456789abcdef0123456789abcdef\n", StandardCharsets.US_ASCII);
        shapes.put("valid", MachineIdentifier.readLinux(valid));
        shapes.put("missing", MachineIdentifier.readLinux(d.resolve("missing")));
        shapes.put("empty", MachineIdentifier.readLinux(Files.writeString(d.resolve("empty"), "")));
        shapes.put("uninitialized", MachineIdentifier.readLinux(Files.writeString(d.resolve("uninit"), "uninitialized\n")));
        shapes.put("malformed (31 hex)", MachineIdentifier.readLinux(Files.writeString(d.resolve("short"), "0123456789abcdef0123456789abcde\n")));
        shapes.put("malformed (upper case)", MachineIdentifier.readLinux(Files.writeString(d.resolve("upper"), "0123456789ABCDEF0123456789ABCDEF\n")));
        shapes.put("all zero", MachineIdentifier.readLinux(Files.writeString(d.resolve("zero"), "0".repeat(32) + "\n")));
        Path unreadable = Files.writeString(d.resolve("unreadable"), "0123456789abcdef0123456789abcdef\n");
        Files.setPosixFilePermissions(unreadable, PosixFilePermissions.fromString("---------"));
        shapes.put("unreadable (mode 000, non-root reader)", MachineIdentifier.readLinux(unreadable));
        Path dangling = d.resolve("dangling");
        Files.createSymbolicLink(dangling, d.resolve("nowhere"));
        shapes.put("dangling link", MachineIdentifier.readLinux(dangling));
        MachineIdentifier.Result real = MachineIdentifier.readLinux(Path.of("/etc/machine-id"));
        String realNote = real instanceof MachineIdentifier.Valid v ? "real /etc/machine-id VALID sha256:" + hash(v.value()) : "real " + real;
        record34(ctx, shapes, "valid", realNote);
    }

    private void record34(Context ctx, Map<String, MachineIdentifier.Result> shapes, String validKey, String extra) throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        shapes.forEach((k, v) -> e.put(k, v instanceof MachineIdentifier.Valid ok ? "VALID " + ok.value() : v.toString()));
        ctx.cases().evidence().event("V-H points 3, 4", e);
        boolean validOk = shapes.get(validKey) instanceof MachineIdentifier.Valid;
        List<String> permitted = new ArrayList<>();
        shapes.forEach((k, v) -> {
            if (!k.equals(validKey) && v instanceof MachineIdentifier.Valid) {
                permitted.add(k);
            }
        });
        ctx.cases().record(item(), "3", validOk ? Outcome.PASS : Outcome.FAIL, "format validation: the well-formed value is "
                + (validOk ? "accepted" : "NOT accepted") + "; " + extra);
        ctx.cases().record(item(), "4", permitted.isEmpty() ? Outcome.PASS : Outcome.FAIL, permitted.isEmpty()
                ? "every invalid case refused: " + e : "INVALID CASES PERMITTED: " + permitted + " " + e);
    }

    private static String hash(String value) throws Exception {
        if (value == null) {
            return "none";
        }
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)))
                .substring(0, 16);
    }
}
