package org.genealogyarchive.data.ownership;

import org.genealogyarchive.data.ownership.ControlStateReader.ControlState;
import org.genealogyarchive.migration.SchemaStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The runtime identity checks of contract s.10.3, for use at startup and again later: the fence is held, the schema is
 * CURRENT, the installation is READY, and its binding and Archive ID equal what this process is configured and observed to
 * be. Everything must be established; whatever is missing, unreadable or different refuses.
 *
 * <p>The result is a finding, not an authority. {@link EffectLifecycle} acts on it, and T-1 checks READY and the binding
 * again at every interval.
 *
 * <p><b>Development only (D4-51).</b> The facts are supplied by the caller. No product class supplies them, and this package
 * reads none itself. With the product build no database can pass: one without the candidate control schema has no
 * installation state, and one with it is not CURRENT.
 */
public final class RuntimeAdmission {

    /** What this installation is configured to be. There is no default for either value. */
    public record Expected(String installationId, UUID archiveId) {
        public Expected {
            if (installationId == null || installationId.isBlank() || !installationId.equals(installationId.strip())) {
                throw new IllegalArgumentException("The configured installation ID must be text without surrounding whitespace");
            }
            Objects.requireNonNull(archiveId, "the configured expected Archive ID");
        }
    }

    /** Facts about this host and process. A fact that cannot be established is an exception, never a substitute value. */
    public interface HostFacts {
        /** Why the installation fence does not count as held by this process; empty if it does. */
        Optional<String> fenceProblem();

        /** The operating system's machine identifier (OD-8). */
        String hostId() throws Exception;

        /** This process's canonical native identity (contract s.5.3). */
        String processIdentity() throws Exception;
    }

    public enum Check {
        FENCE, HOST_IDENTIFIER, PROCESS_IDENTITY, SCHEMA, INSTALLATION_STATE, INSTALLATION_MODE, INSTALLATION_BINDING,
        HOST_BINDING, ARCHIVE_ID
    }

    /**
     * @param mismatch true if the fact was established and is wrong; false if it could not be established, for example
     *                 because the database is unavailable. Both refuse; only a mismatch is final (OD-4).
     */
    public record Problem(Check check, boolean mismatch, String detail) {
    }

    public sealed interface Decision {
    }

    public record Admitted(String installationId, String hostId, UUID archiveId, String processIdentity) implements Decision {
    }

    /** @param observed the identity facts that were established all the same */
    public record NotAdmitted(List<Problem> problems, Observed observed) implements Decision {
        public NotAdmitted {
            problems = List.copyOf(problems);
            Objects.requireNonNull(observed);
        }

        /** Nothing about the identity was established. */
        NotAdmitted(List<Problem> problems) {
            this(problems, new Observed(null, null, null));
        }

        public boolean mismatch() {
            return problems.stream().anyMatch(Problem::mismatch);
        }
    }

    /**
     * Identity facts from a check that was not admitted; null where one was not established. The configured values need no
     * place here: they are constant, and a recorded value differing from them is a mismatch by itself.
     *
     * @param recordedHostId the host the database is bound to
     */
    public record Observed(String hostId, String processIdentity, String recordedHostId) {
        /** How an established fact contradicts {@code admitted}; empty if none does. A missing fact contradicts nothing. */
        Optional<String> contradictionOf(Admitted admitted) {
            if (differs(hostId, admitted.hostId()) || differs(processIdentity, admitted.processIdentity())
                    || differs(recordedHostId, admitted.hostId())) {
                return Optional.of("The identity changed while the process was running: " + admitted + ", now " + this);
            }
            return Optional.empty();
        }

        private static boolean differs(String established, String admitted) {
            return established != null && !established.equals(admitted);
        }
    }

    @FunctionalInterface
    private interface Fact {
        String get() throws Exception;
    }

    private static final Logger LOG = LoggerFactory.getLogger(RuntimeAdmission.class);

    private final Expected expected;
    private final HostFacts host;
    private final Supplier<SchemaStatus> schema;
    private final Supplier<Optional<ControlState>> state;

    public RuntimeAdmission(Expected expected, HostFacts host, Supplier<SchemaStatus> schema,
                            Supplier<Optional<ControlState>> state) {
        this.expected = Objects.requireNonNull(expected);
        this.host = Objects.requireNonNull(host);
        this.schema = Objects.requireNonNull(schema);
        this.state = Objects.requireNonNull(state);
    }

    /** Checks everything now. The database is not touched unless the fence is held, nor its state read unless CURRENT. */
    public Decision check() {
        return check(established -> { });
    }

    /** @param beforeDatabase receives the host and process facts before the database, which may not answer, is used */
    Decision check(Consumer<Observed> beforeDatabase) {
        List<Problem> problems = new ArrayList<>();
        Optional<String> fence;
        try {
            fence = host.fenceProblem();
        } catch (RuntimeException e) {
            fence = Optional.of("The fence could not be checked: " + e);
        }
        if (fence.isPresent()) {
            return refused(new NotAdmitted(List.of(new Problem(Check.FENCE, true, fence.get()))));
        }
        String hostId = establish(Check.HOST_IDENTIFIER, host::hostId, problems);
        String process = establish(Check.PROCESS_IDENTITY, host::processIdentity, problems);
        beforeDatabase.accept(new Observed(hostId, process, null));
        ControlState recorded = recordedState(problems);
        if (recorded != null) {
            compare(Check.INSTALLATION_MODE, recorded.ready(), "The installation is " + recorded.mode(), problems);
            compare(Check.INSTALLATION_BINDING, expected.installationId().equals(recorded.installationId()),
                    "The database is bound to installation " + recorded.installationId(), problems);
            if (hostId != null) {
                compare(Check.HOST_BINDING, hostId.equals(recorded.hostId()), "The database is bound to another host", problems);
            }
            compare(Check.ARCHIVE_ID, expected.archiveId().equals(recorded.archiveId()),
                    "The database holds Archive ID " + recorded.archiveId(), problems);
        }
        return problems.isEmpty() ? new Admitted(expected.installationId(), hostId, expected.archiveId(), process)
                : refused(new NotAdmitted(problems, new Observed(hostId, process, recorded == null ? null : recorded.hostId())));
    }

    private ControlState recordedState(List<Problem> problems) {
        try {
            SchemaStatus status = schema.get();
            if (!status.isCurrent()) {
                problems.add(new Problem(Check.SCHEMA, status.state() != SchemaStatus.State.UNAVAILABLE,
                        "The schema is " + status.state()));
                return null;
            }
        } catch (RuntimeException e) {
            problems.add(new Problem(Check.SCHEMA, false, "The schema could not be examined: " + e));
            return null;
        }
        try {
            Optional<ControlState> recorded = state.get();
            if (recorded.isEmpty()) {
                problems.add(new Problem(Check.INSTALLATION_STATE, true, "No installation state is recorded"));
            }
            return recorded.orElse(null);
        } catch (RuntimeException e) {
            problems.add(new Problem(Check.INSTALLATION_STATE, false, "The installation state could not be read: " + e));
            return null;
        }
    }

    private static String establish(Check check, Fact fact, List<Problem> problems) {
        try {
            String value = fact.get();
            if (value != null && !value.isBlank()) {
                return value;
            }
            problems.add(new Problem(check, false, "No value"));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            problems.add(new Problem(check, false, "Interrupted"));
        } catch (Exception e) {
            problems.add(new Problem(check, false, String.valueOf(e.getMessage())));
        }
        return null;
    }

    private static void compare(Check check, boolean equal, String otherwise, List<Problem> problems) {
        if (!equal) {
            problems.add(new Problem(check, true, otherwise));
        }
    }

    private static NotAdmitted refused(NotAdmitted refusal) {
        LOG.warn("Runtime admission refused: {}", refusal.problems());
        return refusal;
    }
}
