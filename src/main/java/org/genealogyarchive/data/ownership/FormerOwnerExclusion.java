package org.genealogyarchive.data.ownership;

/**
 * What a reclaim (contract s.5.4 T-6) must know about the former owner that the database cannot tell (E-1, s.5.3, s.5.5 P3).
 * This package reads no fact of the host, so the answers are supplied from outside.
 *
 * <p>The product has only {@link #NONE}, which establishes nothing ({@code ArchitectureTest}); there is no setting, no
 * default and no fallback that would (D4-51). An answer is taken only for a token of this host and of another process than
 * this one, and never for a Windows process: automatic reclaim there is not released.
 */
public interface FormerOwnerExclusion {

    /** The observation of the process that a token records (contract s.5.3). */
    enum FormerProcess {
        /** That process is there. */
        SAME,
        /** Its PID is there with another identity. */
        DIFFERENT,
        /** Authoritatively absent, or its boot has ended on the unchanged host. */
        ABSENT,
        /** Not established, for whatever reason. */
        REFUSE
    }

    FormerProcess observe(ProcessIdentity recorded);

    /**
     * Whether it is established that no storage request the former process had issued can still take effect (P3). That the
     * process has ended does not show it.
     */
    boolean storageSettled(OwnerToken former);

    /** Establishes nothing, so nothing is reclaimed. */
    FormerOwnerExclusion NONE = new FormerOwnerExclusion() {
        @Override
        public FormerProcess observe(ProcessIdentity recorded) {
            return FormerProcess.REFUSE;
        }

        @Override
        public boolean storageSettled(OwnerToken former) {
            return false;
        }
    };
}
