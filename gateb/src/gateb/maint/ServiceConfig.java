package gateb.maint;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TEST-ONLY (GAS-GB-PREP-007 limitation 6). The restorable configuration of one service, as recorded before the M-2
 * freeze, and the exact commands that restore it at X-3 (d). Pure parsing and formatting: no process is run here.
 * <p>
 * Restoring means returning to the <b>recorded</b> values, never to a fixed substitute. A value that cannot be parsed
 * is not guessed: {@link #parseSystemd} / {@link #parseWindows} return a refusal, and the freeze does not proceed.
 * The running state is recorded for comparison but is not configuration; the tool does not start services.
 * <ul>
 *   <li>systemd: {@code UnitFileState} ({@code enabled}, {@code disabled}, {@code masked}, {@code static},
 *       {@code indirect}, …) and {@code Restart=} (read-only here; masking blocks it, unmasking restores it).</li>
 *   <li>Windows (SCM): start type (with the delayed-auto flag), failure reset period, failure actions in order with
 *       their delays, and the failure-actions-on-non-crash flag.</li>
 * </ul>
 */
public record ServiceConfig(String service, Platform platform, Map<String, String> values, List<String> actions,
                            String runningState) {

    public enum Platform { SYSTEMD, WINDOWS }

    public ServiceConfig {
        values = Map.copyOf(new LinkedHashMap<>(values));
        actions = List.copyOf(actions);
    }

    /** Parse result: a configuration, or the reason it could not be established. */
    public record Parsed(ServiceConfig config, String refusal) {
        public boolean ok() {
            return refusal == null;
        }
    }

    private static final Pattern KV = Pattern.compile("(?m)^([A-Za-z][A-Za-z0-9]*)=(.*)$");

    /**
     * From {@code systemctl show -p UnitFileState,Restart,ActiveState,FragmentPath,DropInPaths <unit>}, plus a
     * {@code FragmentStat=<owner:group:mode>} line added by the caller (D4-40 FP-04: the effective unit identity, the
     * administrator drop-ins and the unit file's ownership and permissions are part of the exactly restored
     * configuration; the active state is restored on Linux).
     */
    public static Parsed parseSystemd(String unit, String show) {
        return parseSystemd(unit, show, true);
    }

    /**
     * {@code strictActive}: the pre-freeze snapshot requires an exactly restorable active state (active or inactive);
     * observations during and after maintenance (drift check, read-back) record the reported state as it is
     * (sd-20261209-30: a stopped producer is legitimately {@code failed} while excluded).
     */
    public static Parsed parseSystemd(String unit, String show, boolean strictActive) {
        Map<String, String> kv = new LinkedHashMap<>();
        Matcher m = KV.matcher(show);
        while (m.find()) {
            kv.put(m.group(1), m.group(2).strip());
        }
        String state = kv.get("UnitFileState");
        if (state == null || state.isEmpty()) {
            return new Parsed(null, unit + ": UnitFileState not reported (unit not installed?)");
        }
        if (!Set.SYSTEMD_RESTORABLE.contains(state)) {
            return new Parsed(null, unit + ": UnitFileState '" + state + "' is not one the tool can restore exactly");
        }
        // D4-41 CP-03: every non-active state is not equivalent; only active and inactive are supported.
        String active = kv.getOrDefault("ActiveState", "");
        if (strictActive && !active.equals("active") && !active.equals("inactive")) {
            return new Parsed(null, unit + ": ActiveState '" + active + "' is not one the tool can restore exactly");
        }
        if (kv.containsKey("RuntimeOverrides") && !kv.get("RuntimeOverrides").equals("none")) {
            return new Parsed(null, unit + ": runtime or control configuration present (" + kv.get("RuntimeOverrides")
                    + "); not restorable exactly");
        }
        Map<String, String> v = new LinkedHashMap<>();
        v.put("UnitFileState", state);
        v.put("Restart", kv.getOrDefault("Restart", ""));
        v.put("FragmentPath", kv.getOrDefault("FragmentPath", ""));
        v.put("DropInPaths", kv.getOrDefault("DropInPaths", ""));
        v.put("FragmentStat", kv.getOrDefault("FragmentStat", ""));
        // D4-41 CP-03: exact content and enablement are part of the restored configuration.
        for (String k : List.of("FragmentSha256", "DropIns", "Links")) {
            if (kv.containsKey(k)) {
                v.put(k, kv.get(k));
            }
        }
        return new Parsed(new ServiceConfig(unit, Platform.SYSTEMD, v, List.of(), active), null);
    }

    private static final Pattern START_TYPE = Pattern.compile("(?m)^\\s*START_TYPE\\s*:\\s*(\\d+)\\s+\\S+(\\s+\\(DELAYED\\))?\\s*$");
    private static final Pattern RESET = Pattern.compile("(?m)^\\s*RESET_PERIOD[^:]*:\\s*(\\d+)\\s*$");
    private static final Pattern ACTION = Pattern.compile("(RESTART|RUN PROCESS|REBOOT)\\s*--\\s*Delay\\s*=\\s*(\\d+)\\s*milliseconds");
    private static final Pattern FLAG = Pattern.compile("(?m)^\\s*FAILURE_ACTIONS_ON_NONCRASH_FAILURES\\s*:\\s*(TRUE|FALSE)\\s*$");
    private static final Pattern NONEMPTY_COMMAND = Pattern.compile("(?m)^\\s*COMMAND_LINE\\s*:[ \\t]*\\S");
    private static final Pattern NONEMPTY_REBOOT_MESSAGE = Pattern.compile("(?m)^\\s*REBOOT_MESSAGE\\s*:[ \\t]*\\S");
    private static final Pattern STATE = Pattern.compile("(?m)^\\s*STATE\\s*:\\s*\\d+\\s+(\\S+)");

    /** From {@code sc.exe qc}, {@code sc.exe qfailure}, {@code sc.exe qfailureflag} and {@code sc.exe query}. */
    public static Parsed parseWindows(String service, String qc, String qfailure, String qfailureflag, String query) {
        Matcher st = START_TYPE.matcher(qc);
        if (!st.find()) {
            return new Parsed(null, service + ": START_TYPE not found in sc qc output");
        }
        String startType = switch (st.group(1)) {
            case "2" -> st.group(2) != null ? "delayed-auto" : "auto";
            case "3" -> "demand";
            case "4" -> "disabled";
            default -> null; // boot and system start types are not service-manager restorable here
        };
        if (startType == null) {
            return new Parsed(null, service + ": start type " + st.group(1) + " is not one the tool can restore");
        }
        Map<String, String> v = new LinkedHashMap<>();
        v.put("start", startType);
        Matcher r = RESET.matcher(qfailure);
        // A service with no failure configuration reports no RESET_PERIOD: recorded as 0 with no actions.
        v.put("reset", r.find() ? r.group(1) : "0");
        List<String> actions = new ArrayList<>();
        Matcher a = ACTION.matcher(qfailure);
        while (a.find()) {
            String kind = switch (a.group(1)) {
                case "RESTART" -> "restart";
                case "REBOOT" -> "reboot";
                default -> "run";
            };
            actions.add(kind + "/" + a.group(2));
        }
        if (actions.stream().anyMatch(x -> x.startsWith("run/")) || NONEMPTY_COMMAND.matcher(qfailure).find()
                || NONEMPTY_REBOOT_MESSAGE.matcher(qfailure).find()) {
            // A failure command line or reboot message is not re-applied by this tool: refuse rather than lose it.
            return new Parsed(null, service + ": a failure command line or reboot message is configured; not restorable exactly");
        }
        Matcher f = FLAG.matcher(qfailureflag);
        if (!f.find()) {
            return new Parsed(null, service + ": FAILURE_ACTIONS_ON_NONCRASH_FAILURES not found in sc qfailureflag output");
        }
        v.put("failureflag", "TRUE".equals(f.group(1)) ? "1" : "0");
        Matcher q = STATE.matcher(query);
        return new Parsed(new ServiceConfig(service, Platform.WINDOWS, v, actions, q.find() ? q.group(1) : ""), null);
    }

    /** The commands that put this recorded configuration back, in order. */
    public List<List<String>> restoreCommands() {
        List<List<String>> c = new ArrayList<>();
        if (platform == Platform.SYSTEMD) {
            String state = values.get("UnitFileState");
            c.add(List.of("systemctl", "unmask", service));
            switch (state) {
                case "enabled" -> c.add(List.of("systemctl", "enable", service));
                case "disabled" -> c.add(List.of("systemctl", "disable", service));
                case "masked" -> c.add(List.of("systemctl", "mask", service));
                default -> { } // static: not changed by enable/disable; unmask suffices
            }
            // D4-40 FP-04: the recorded active state is restored (an active unit is started again; an inactive one stays
            // stopped); never a generic enable-and-start.
            if ("active".equals(runningState) && !"masked".equals(state)) {
                c.add(List.of("systemctl", "start", service));
            }
            return c;
        }
        c.add(List.of("sc.exe", "config", service, "start=", values.get("start")));
        c.add(List.of("sc.exe", "failure", service, "reset=", values.get("reset"), "actions=", String.join("/", actions)));
        c.add(List.of("sc.exe", "failureflag", service, values.get("failureflag")));
        return c;
    }

    /**
     * The configuration fields that must match after restoration. Windows: the running state is excluded (unchanged
     * accepted behaviour). systemd (D4-40 FP-04): an active recorded unit must be active again, an inactive one must not.
     */
    public Optional<String> differenceFrom(ServiceConfig other) {
        boolean activeMismatch = platform == Platform.SYSTEMD
                && "active".equals(runningState) != "active".equals(other.runningState);
        if (!values.equals(other.values) || !actions.equals(other.actions) || activeMismatch) {
            return Optional.of(service + ": recorded " + values + " " + actions + " " + runningState + ", now " + other.values
                    + " " + other.actions + " " + other.runningState);
        }
        return Optional.empty();
    }

    /** One line, for the durable snapshot file and the receipt text. */
    public String encode() {
        StringBuilder b = new StringBuilder(platform.name()).append('|').append(service);
        values.forEach((k, v) -> b.append('|').append(k).append('=').append(v));
        b.append("|actions=").append(String.join(",", actions)).append("|running=").append(runningState);
        return b.toString();
    }

    public static ServiceConfig decode(String line) {
        String[] parts = line.split("\\|", -1);
        Platform p = Platform.valueOf(parts[0]);
        Map<String, String> v = new LinkedHashMap<>();
        List<String> actions = List.of();
        String running = "";
        for (int i = 2; i < parts.length; i++) {
            int eq = parts[i].indexOf('=');
            String k = parts[i].substring(0, eq);
            String val = parts[i].substring(eq + 1);
            switch (k) {
                case "actions" -> actions = val.isEmpty() ? List.of() : List.of(val.split(","));
                case "running" -> running = val;
                default -> v.put(k, val);
            }
        }
        return new ServiceConfig(parts[1], p, v, actions, running);
    }

    private static final class Set {
        /** D4-41 CP-03: only states the tool restores exactly (runtime, indirect, generated and alias states refused). */
        static final java.util.Set<String> SYSTEMD_RESTORABLE = java.util.Set.of("enabled", "disabled", "masked", "static");
    }
}
