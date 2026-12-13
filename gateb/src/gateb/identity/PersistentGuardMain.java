package gateb.identity;

import gateb.guard.PersistentGuard;

import java.nio.file.Path;

/**
 * TEST-ONLY D4-41 CP-06: command-line entry of {@link PersistentGuard} for the host-side VM scripts
 * ({@code gateb/vm/*.ps1}), so that one implementation validates every scoped operation. Usage:
 * {@code PersistentGuardMain <repo> <schedule|-> <operation> <guest|-> host|guest [invoking-script]}. Exit 0 when
 * authorized, 3 when refused, 64 on usage error. D4-42 FC-05: host scripts pass their own path as the invoking script;
 * on success the approved record lines are printed as {@code APPROVED <key>=<value>} for the scripts' at-use checks
 * (guest configuration, media digests). D4-43 CP-04: then {@code ADMITTED record_sha256=}, {@code ADMITTED record_base64=}
 * (the exact admitted bytes) and, for operation {@code authority}, {@code ADMITTED medium_descriptor_base64=}. This entry
 * point only evaluates: it changes no host or VM state, so invoking it directly confers nothing.
 */
public final class PersistentGuardMain {

    private PersistentGuardMain() {
    }

    public static void main(String[] args) {
        if ((args.length != 5 && args.length != 6) || !(args[4].equals("host") || args[4].equals("guest"))) {
            System.err.println("usage: PersistentGuardMain <repo> <schedule|-> <operation> <guest|-> host|guest [invoking-script]");
            System.exit(64);
        }
        Path repo = Path.of(args[0]).toAbsolutePath();
        String guest = args[3].equals("-") ? null : args[3];
        PersistentGuard.Verdict v = PersistentRequests.admit(repo, args[1].equals("-") ? null : args[1], args[2], guest,
                args[4].equals("host"), args.length == 6 ? args[5] : null);
        output(v, args[2], guest).forEach(System.out::println);
        System.exit(0);
    }

    /**
     * D4-45 CP-04: the lines handed to the gateb/vm scripts for an authorizing verdict (one formatter for production and
     * the selfcheck). A provision-stage verdict carries the empty evidence contract: {@code schedule_id=none}.
     */
    public static java.util.List<String> output(PersistentGuard.Verdict v, String operation, String guest) {
        java.util.List<String> out = new java.util.ArrayList<>();
        v.record().entrySet().stream().sorted(java.util.Map.Entry.comparingByKey()).forEach(e -> out.add("APPROVED " + e.getKey() + "=" + e.getValue()));
        // D4-43 CP-04: the exact admitted bytes and their digest, so that no script re-reads the record; and, for the
        // authority operation, the medium descriptor (one source of its format).
        out.add("ADMITTED record_sha256=" + v.recordSha256());
        out.add("ADMITTED record_base64=" + java.util.Base64.getEncoder().encodeToString(v.recordBytes()));
        out.add("ADMITTED stage=" + v.record().get("stage"));
        // D4-44 CP-02: the admitted schedule (bound by the record's schedule_sha256) and its sanitized-publication cases.
        if (v.schedule() == null) {
            out.add("ADMITTED schedule_id=none");
            out.add("ADMITTED schedule_sha256=none");
            out.add("ADMITTED sanitized_cases=-");
        } else {
            out.add("ADMITTED schedule_id=" + v.schedule().id());
            out.add("ADMITTED schedule_sha256=" + v.schedule().sha256());
            String sanitized = String.join(",", v.schedule().cases().values().stream().filter(gateb.guard.EvidenceSchedule.Case::sanitized)
                    .map(gateb.guard.EvidenceSchedule.Case::id).toList());
            out.add("ADMITTED sanitized_cases=" + (sanitized.isEmpty() ? "-" : sanitized));
        }
        if (operation.equals("authority") && guest != null && v.schedule() != null) {
            out.add("ADMITTED medium_descriptor_base64=" + java.util.Base64.getEncoder().encodeToString(
                    gateb.guard.OwnerDigestChannel.descriptor(v.record(), guest, v.recordSha256()).getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        }
        return out;
    }
}
