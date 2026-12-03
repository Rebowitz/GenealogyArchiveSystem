package gateb.run;

import gateb.fence.FileIdentity;
import gateb.harness.HostSetup;
import gateb.harness.Launcher;
import gateb.harness.Launcher.Account;
import gateb.harness.Launcher.Launched;
import gateb.run.RunMode.Outcome;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY P2 runner (plan §5.2; contract §6.3; D4-34 OD-3 condition): the dependency-free {@code FileChannel}
 * installation fence, with the anchor-hard-link identity check (GAS-GB-PREP-004), on the cell's local filesystem.
 * <p>
 * Producers are {@link gateb.subject.Subject} JVMs in role {@code fence-holder} under the service accounts (Linux: the
 * {@value HostSetup#LINUX_SERVICE_USER} user through sudo; Windows: two virtual service accounts through the pinned
 * WinSW). Maintenance attempts are separate JVMs in role {@code fence-exclusive} under the administrative account
 * (root; the Windows harness administrator), so a maintenance attempt never shares a JVM, and never opens the path in a
 * producer JVM. Liveness and exit of every producer are confirmed independently ({@link Launcher#aliveByOs},
 * {@link Launcher#confirmExit}); the protected directory's permissions are checked first; an unconfirmed fact makes the
 * point INVALID. Point 5 is the labelled negative control and is recorded as "release observed / not observed", never
 * as a supported-path PASS or FAIL. Each point uses a freshly provisioned fence object.
 */
public final class P2Runner implements ItemRunner {

    private static final Pattern FENCE = Pattern.compile("FENCE (\\S+)( .*)?$");
    private static final Pattern EXCL = Pattern.compile("EXCLUSIVE (\\S+)( .*)?$");
    private static final Duration T = Duration.ofSeconds(60);

    private Context ctx;
    private HostSetup host;
    private Launcher launcher;
    private Path protectedDir;
    private int seq;
    private final List<Launched> launched = new ArrayList<>();

    @Override
    public String item() {
        return "P2";
    }

    @Override
    public void run(Context context) throws Exception {
        this.ctx = context;
        host = new HostSetup();
        var ev = ctx.cases().evidence();
        try {
            Path classes = host.subjectClasses(ctx.repositoryRoot().resolve("gateb/target/classes"));
            Path work = host.workDirectory();
            String winsw = System.getenv("GATEB_WINSW");
            launcher = new Launcher(work, classes, winsw == null ? null : Path.of(winsw));
            if (!host.windows()) {
                host.linuxServiceUser();
            }
            protectedDir = host.protectedDirectory("fence");
            Optional<String> perm = host.permissionDefect(protectedDir);
            ev.event("P2 setup", Map.of("protectedDir", protectedDir.toString(), "permissions",
                    host.describePermissions(protectedDir), "permissionDefect", perm.orElse("none"),
                    "producers", producerAccounts().toString(), "admin", admin().toString()));
            if (perm.isPresent()) {
                for (Matrix.Case c : Matrix.cases(item())) {
                    ctx.cases().record(item(), c.id(), Outcome.INVALID, "directory permissions not as specified: " + perm.get());
                }
                return;
            }
            ItemRunner.guarded(ctx, item(), java.util.List.of("1", "2", "6"), this::point1and2and6);
            ItemRunner.guarded(ctx, item(), java.util.List.of("3"), this::point3);
            ItemRunner.guarded(ctx, item(), java.util.List.of("4"), this::point4);
            ItemRunner.guarded(ctx, item(), java.util.List.of("5"), this::point5);
            ItemRunner.guarded(ctx, item(), java.util.List.of("7"), this::point7);
            ItemRunner.guarded(ctx, item(), java.util.List.of("8"), this::point8);
            ItemRunner.guarded(ctx, item(), java.util.List.of("9"), this::point9);
        } finally {
            for (Launched l : launched) {
                try {
                    if (launcher.aliveByOs(l)) {
                        launcher.kill(l);
                    }
                } catch (Exception ignored) {
                    // cleanup only
                }
                launcher.uninstall(l);
            }
            host.cleanup();
        }
    }

    private List<Account> producerAccounts() {
        if (host.windows()) {
            return List.of(Account.windowsVirtual("GasGatebFenceWeb"), Account.windowsVirtual("GasGatebFenceWorker"));
        }
        return List.of(Account.linuxUser(HostSetup.LINUX_SERVICE_USER), Account.linuxUser(HostSetup.LINUX_SERVICE_USER),
                Account.linuxUser(HostSetup.LINUX_SERVICE_USER));
    }

    private Account admin() {
        return host.windows() ? Account.SELF : Account.linuxRoot();
    }

    /** A freshly provisioned fence object (by the administrative account). */
    private Path freshFence() throws Exception {
        Path fence = protectedDir.resolve("fence-" + (++seq));
        Launched p = launcher.launch("provision-" + seq, admin(), "fence-provision", fence.toString());
        launcher.awaitLine(p.name, Pattern.compile("PROVISIONED"), T);
        launcher.confirmExit(p, T);
        return fence;
    }

    private Launched holder(String name, Account account, Path fence, String role) throws Exception {
        Launched l = launcher.launch(name + "-" + seq + "-" + launched.size(),
                account.kind().equals("winsw-virtual") ? Account.windowsVirtual(account.name().substring(11) + launched.size())
                        : account, role, fence.toString(), FileIdentity.anchorFor(fence).toString());
        launched.add(l);
        return l;
    }

    private String fenceResult(Launched l) throws Exception {
        Matcher m = launcher.awaitLine(l.name, FENCE, T);
        return m.group(1) + (m.group(2) == null ? "" : m.group(2));
    }

    /** One maintenance attempt in its own administrative JVM; returns ACQUIRED or REFUSED reason. */
    private String exclusive(Path fence) throws Exception {
        Launched x = launcher.launch("exclusive-" + seq + "-" + launched.size(), admin(), "fence-exclusive",
                fence.toString(), FileIdentity.anchorFor(fence).toString());
        launched.add(x);
        Matcher m = launcher.awaitLine(x.name, EXCL, T);
        launcher.confirmExit(x, T);
        return m.group(1) + (m.group(2) == null ? "" : m.group(2));
    }

    private boolean allAlive(List<Launched> ls) throws Exception {
        for (Launched l : ls) {
            if (!launcher.aliveByOs(l)) {
                return false;
            }
        }
        return true;
    }

    private void point1and2and6() throws Exception {
        Path fence = freshFence();
        List<Launched> holders = new ArrayList<>();
        Map<String, Object> e = new LinkedHashMap<>();
        long t0 = System.nanoTime();
        for (Account a : producerAccounts()) {
            holders.add(holder("holder", a, fence, "fence-holder"));
        }
        List<String> results = new ArrayList<>();
        for (Launched h : holders) {
            results.add(h + " " + fenceResult(h));
        }
        long acquiredNs = System.nanoTime() - t0; // includes launches (WinSW service installation): diagnostic only
        List<Long> waits = new ArrayList<>();
        for (Launched h : holders) {
            waits.add(lockWaitMillis(h));
        }
        long maxWait = waits.stream().mapToLong(Long::longValue).max().orElse(-1);
        e.put("holders", results);
        e.put("lockView", host.lockView(fence));
        boolean alive = allAlive(holders);
        String excl = exclusive(fence);
        e.put("exclusiveWhileHeld", excl);
        e.put("holdersAliveByOs", alive && allAlive(holders));
        ctx.cases().evidence().event("P2 points 1, 2, 6", e);
        boolean allHeldShared = results.stream().allMatch(r -> r.contains(" HELD shared=true"));
        boolean noSerialisation = maxWait >= 0 && maxWait < 5000;
        if (!alive || !allAlive(holders)) {
            for (String id : List.of("1", "2", "6")) {
                ctx.cases().record(item(), id, Outcome.INVALID, "producer liveness not independently confirmed");
            }
        } else {
            ctx.cases().record(item(), "1", allHeldShared ? Outcome.PASS : Outcome.FAIL,
                    "shared lock from " + holders.size() + " JVMs under " + producerAccounts() + ": " + results);
            ctx.cases().record(item(), "2", excl.startsWith("REFUSED") ? Outcome.PASS : Outcome.FAIL,
                    "exclusive attempt while every holder lives: " + excl);
            boolean upgraded = results.stream().anyMatch(r -> r.contains("upgraded"));
            ctx.cases().record(item(), "6", allHeldShared && !upgraded && noSerialisation ? Outcome.PASS : Outcome.FAIL,
                    "no silent upgrade (every lock reported shared) and no serialisation (all " + holders.size()
                            + " held at once; each holder's own wait from start to lock " + waits + " ms; launches took "
                            + acquiredNs / 1_000_000 + " ms); OS view: " + e.get("lockView"));
        }
        for (Launched h : holders) {
            launcher.kill(h);
            launcher.confirmExit(h, T);
        }
    }

    /** A holder's own wait from its READY record to its FENCE record (subject clock; serialisation would show here). */
    private long lockWaitMillis(Launched h) throws Exception {
        java.time.Instant ready = null;
        java.time.Instant fence = null;
        for (String l : launcher.lines(h.name)) {
            String ts = l.substring(0, l.indexOf(' '));
            if (l.contains(" READY ") && ready == null) {
                ready = java.time.Instant.parse(ts);
            } else if (l.contains(" FENCE ") && fence == null) {
                fence = java.time.Instant.parse(ts);
            }
        }
        return ready == null || fence == null ? -1 : java.time.Duration.between(ready, fence).toMillis();
    }

    private void point3() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        boolean invalid = false;
        for (String how : List.of("kill", "normal-exit")) {
            Path fence = freshFence();
            List<Launched> holders = new ArrayList<>();
            for (Account a : producerAccounts()) {
                Launched h = holder("exit-" + how, a, fence, "fence-holder");
                fenceResult(h);
                holders.add(h);
            }
            // Ending all but one: the fence must still be held.
            List<String> exits = new ArrayList<>();
            for (int i = 0; i < holders.size() - 1; i++) {
                end(holders.get(i), how);
                var x = launcher.confirmExit(holders.get(i), T);
                exits.add(holders.get(i) + ": " + x.orElse("NOT CONFIRMED (parent alive=" + (holders.get(i).parent != null
                        && holders.get(i).parent.isAlive()) + ", aliveByOs=" + launcher.aliveByOs(holders.get(i)) + "; "
                        + launcher.diagnoseExit(holders.get(i)) + ")"));
                invalid |= x.isEmpty();
            }
            e.put(how + "-earlierExits", exits);
            Launched last = holders.get(holders.size() - 1);
            boolean lastAlive = launcher.aliveByOs(last);
            String whileOne = exclusive(fence);
            end(last, how);
            Optional<String> exit = launcher.confirmExit(last, T);
            invalid |= exit.isEmpty() || !lastAlive;
            String afterAll = exclusive(fence);
            e.put(how, Map.of("whileOneLives", whileOne, "lastExit", exit.orElse("NOT CONFIRMED; " + launcher.diagnoseExit(last)),
                    "afterAllExited", afterAll));
            if (!whileOne.startsWith("REFUSED")) {
                fails.add(how + ": acquired while a holder lived");
            }
            if (!afterAll.startsWith("ACQUIRED")) {
                fails.add(how + ": not released after every holder exited (" + afterAll + ")");
            }
        }
        ctx.cases().evidence().event("P2 point 3", e);
        ctx.cases().record(item(), "3", invalid ? Outcome.INVALID : fails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                invalid ? "exit not confirmed by the parent and the OS: " + e : fails.isEmpty()
                        ? "released only after the last holder ended, by SIGKILL/TerminateProcess and by normal exit: " + e
                        : String.join("; ", fails));
    }

    private void end(Launched h, String how) throws Exception {
        if (how.equals("kill")) {
            launcher.kill(h);
        } else {
            launcher.send(h, "exit 0");
        }
    }

    private void point4() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        Account a = producerAccounts().get(0);
        // GC pressure with the strong reference held.
        Path fence = freshFence();
        Launched h = holder("gc", a, fence, "fence-holder");
        fenceResult(h);
        e.put("gc", launcher.command(h, "gc", T));
        String afterGc = exclusive(fence);
        e.put("exclusiveAfterGc", afterGc);
        boolean aliveGc = launcher.aliveByOs(h);
        if (!afterGc.startsWith("REFUSED")) {
            fails.add("released under GC pressure");
        }
        // Shutdown hooks: while the JVM runs its hooks it still lives, so the fence must still be held.
        launcher.send(h, "hook-exit 6000");
        launcher.awaitLine(h.name, Pattern.compile("HOOK-RUNNING"), T);
        boolean aliveHook = launcher.aliveByOs(h);
        String duringHook = exclusive(fence);
        e.put("exclusiveDuringShutdownHook", duringHook);
        Optional<String> exit = launcher.confirmExit(h, T);
        if (!duringHook.startsWith("REFUSED") && aliveHook) {
            fails.add("released while the JVM was still running its shutdown hooks");
        }
        // Partial startup failure: the producer's startup fails after the fence was taken; the JVM stays alive.
        Path fence2 = freshFence();
        Launched p = holder("partial", a, fence2, "fence-partial");
        String r = fenceResult(p);
        launcher.awaitLine(p.name, Pattern.compile("STARTUP-FAILED"), T);
        boolean aliveP = launcher.aliveByOs(p);
        String afterPartial = exclusive(fence2);
        e.put("partialStartup", r + "; exclusive " + afterPartial);
        if (!afterPartial.startsWith("REFUSED")) {
            fails.add("released after a partial startup failure while the JVM lives");
        }
        launcher.kill(p);
        launcher.confirmExit(p, T);
        ctx.cases().evidence().event("P2 point 4", e);
        boolean invalid = !aliveGc || !aliveHook || !aliveP || exit.isEmpty();
        ctx.cases().record(item(), "4", invalid ? Outcome.INVALID : fails.isEmpty() ? Outcome.PASS : Outcome.FAIL,
                invalid ? "producer liveness during the check not confirmed (gc " + aliveGc + ", hook " + aliveHook
                        + ", partial " + aliveP + ", exit " + exit.isPresent() + ")"
                        : fails.isEmpty() ? "held through GC pressure, shutdown hooks and a partial startup failure: " + e
                        : String.join("; ", fails));
    }

    private void point5() throws Exception {
        Path fence = freshFence();
        Launched h = holder("control", producerAccounts().get(0), fence, "fence-holder");
        fenceResult(h);
        String before = exclusive(fence);
        String done = launcher.command(h, "second-channel " + fence, T);
        boolean alive = launcher.aliveByOs(h);
        String after = exclusive(fence);
        String observation = after.startsWith("ACQUIRED") ? "RELEASE OBSERVED" : "release not observed";
        ctx.cases().evidence().event("P2 point 5 (negative control)", Map.of("before", before, "secondChannel", done,
                "after", after, "holderAlive", alive, "observation", observation, "lockView", host.lockView(fence)));
        // Never a supported-path PASS or FAIL (plan §5.2 point 5 [GB-N1]); recorded as an observation in the basis.
        ctx.cases().record(item(), "5", alive && before.startsWith("REFUSED") ? Outcome.PASS : Outcome.INVALID,
                "NEGATIVE CONTROL (outside supported conditions), control run and recorded: " + observation
                        + " after a second channel was opened and closed in the producer JVM (before: " + before
                        + "; after: " + after + "). PASS here means only that the control was run validly; it changes no "
                        + "supported-path criterion");
        launcher.kill(h);
        launcher.confirmExit(h, T);
    }

    private void point7() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        for (String variant : List.of("missing", "replaced", "re-created")) {
            Path fence = freshFence();
            switch (variant) {
                case "missing" -> host.adminDelete(fence);
                case "replaced" -> host.adminReplace(fence);
                default -> {
                    host.adminDelete(fence);
                    host.adminCreateEmpty(fence);
                }
            }
            Launched h = holder("identity-" + variant, producerAccounts().get(0), fence, "fence-holder");
            String producer = fenceResult(h);
            String maint = exclusive(fence);
            e.put(variant, Map.of("producerStartup", producer, "maintenance", maint));
            if (!producer.startsWith("REFUSED")) {
                fails.add(variant + ": producer started");
            }
            if (!maint.startsWith("REFUSED")) {
                fails.add(variant + ": maintenance proceeded");
            }
            launcher.kill(h);
            launcher.confirmExit(h, T);
        }
        // While held: replacing the path's object afterwards is also detected by a later maintenance attempt.
        Path fence = freshFence();
        Launched h = holder("identity-held", producerAccounts().get(0), fence, "fence-holder");
        fenceResult(h);
        host.adminReplace(fence);
        String maint = exclusive(fence);
        e.put("replacedWhileHeld", maint);
        if (!maint.startsWith("REFUSED")) {
            fails.add("replaced while held: maintenance proceeded");
        }
        launcher.kill(h);
        launcher.confirmExit(h, T);
        ctx.cases().evidence().event("P2 point 7", e);
        ctx.cases().record(item(), "7", fails.isEmpty() ? Outcome.PASS : Outcome.FAIL, fails.isEmpty()
                ? "missing, replaced and re-created objects refused by producer startup and maintenance (anchor identity): " + e
                : String.join("; ", fails) + " " + e);
    }

    private void point8() throws Exception {
        Path fence = freshFence();
        Launched h = holder("parent", producerAccounts().get(0), fence, "fence-holder");
        fenceResult(h);
        String spawn = launcher.command(h, "spawn grandchild-" + seq, T);
        Matcher m = Pattern.compile("pid=(\\d+)").matcher(spawn);
        long childPid = m.find() ? Long.parseLong(m.group(1)) : -1;
        launcher.kill(h);
        Optional<String> exit = launcher.confirmExit(h, T);
        boolean childAlive = childPid > 0 && gateb.harness.ProcessOracle.identity(childPid).isPresent();
        String afterParentDied = exclusive(fence);
        ctx.cases().evidence().event("P2 point 8", Map.of("spawn", spawn, "parentExit", exit.orElse("NOT CONFIRMED"),
                "childAliveByOs", childAlive, "exclusiveAfterParentDied", afterParentDied));
        if (childPid > 0) {
            try {
                if (host.windows()) {
                    gateb.harness.ProcessOracle.kill(childPid);
                } else {
                    Launcher.runChecked(List.of("sudo", "-n", "/bin/kill", "-KILL", Long.toString(childPid)));
                }
            } catch (Exception ignored) {
                // cleanup
            }
        }
        boolean invalid = exit.isEmpty() || !childAlive;
        ctx.cases().record(item(), "8", invalid ? Outcome.INVALID : afterParentDied.startsWith("ACQUIRED") ? Outcome.PASS
                        : Outcome.FAIL, invalid ? "parent exit or child liveness not confirmed"
                        : "a child of the producer did not hold the fence after the producer died (child alive): "
                        + afterParentDied);
    }

    private void point9() throws Exception {
        Map<String, Object> e = new LinkedHashMap<>();
        List<String> fails = new ArrayList<>();
        Path fence = freshFence();
        // A file link to the fence object, and a directory link (junction on Windows) to the protected directory.
        Path fileLink = launcher.work().resolve("filelink-" + seq);
        Path dirLink = launcher.work().resolve("dirlink-" + seq);
        Files.createDirectories(fileLink);
        host.adminLink(fileLink.resolve("fence"), fence, false);
        host.adminLink(dirLink, protectedDir, true);
        for (Path viaLink : List.of(fileLink.resolve("fence"), dirLink.resolve(fence.getFileName()))) {
            Launched h = launcher.launch("link-" + seq + "-" + launched.size(), producerAccounts().get(0).kind().equals("winsw-virtual")
                    ? Account.windowsVirtual("GasGatebFenceLink" + launched.size()) : producerAccounts().get(0),
                    "fence-holder", viaLink.toString(), FileIdentity.anchorFor(fence).toString());
            launched.add(h);
            String r = fenceResult(h);
            e.put(viaLink.toString(), r);
            if (!r.startsWith("REFUSED")) {
                fails.add("producer accepted " + viaLink);
            }
            launcher.kill(h);
            launcher.confirmExit(h, T);
        }
        ctx.cases().evidence().event("P2 point 9", e);
        ctx.cases().record(item(), "9", fails.isEmpty() ? Outcome.PASS : Outcome.FAIL, fails.isEmpty()
                ? "symbolic link and directory " + (host.windows() ? "junction" : "symlink") + " refused: " + e
                : String.join("; ", fails));
    }
}
