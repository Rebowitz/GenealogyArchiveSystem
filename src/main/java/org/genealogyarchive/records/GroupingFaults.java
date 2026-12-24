package org.genealogyarchive.records;

import java.util.UUID;

/**
 * Test seam at named points of a grouping run (ADR-0011 s.4), like Phase 2's FaultPoints. Production uses
 * {@link #NONE}. A test implementation throws to simulate a crash at a transaction boundary.
 */
public interface GroupingFaults {

    enum Point {
        /** The request is validated and the session's grouping lock held; nothing is planned or recorded yet. */
        BEFORE_PLAN,
        /** The run is recorded and planned; nothing has been applied. */
        AFTER_PLAN,
        /** Before a chunk's transaction begins. */
        BEFORE_CHUNK,
        /** Inside a chunk's transaction: Record, links and row marks written, not yet committed. */
        BEFORE_CHUNK_COMMIT,
        /** A chunk has committed; before the next chunk or group. */
        AFTER_CHUNK,
        /** Every group processed; before the run is recorded COMPLETED. */
        BEFORE_FINISH
    }

    GroupingFaults NONE = (point, runId, groupKey, chunk) -> { };

    void reach(Point point, UUID runId, String groupKey, int chunk);

    /**
     * Startup points (finding 55-01), kept apart from {@link Point} so the existing interrupt-at-every-boundary test,
     * which iterates every {@link Point}, is unchanged.
     */
    enum StartupPoint {
        /** The request is validated and the session's grouping lock taken; no stale run is closed yet. */
        BEFORE_STALE_CLOSE,
        /**
         * Inside the run's start transaction, in the grouping lock's database session: the lock verified, other
         * RUNNING runs closed and the run inserted, not yet committed.
         */
        BEFORE_START_COMMIT
    }

    /** Reached at a startup point; nothing by default. */
    default void reachStartup(StartupPoint point, UUID runId) {
    }
}
