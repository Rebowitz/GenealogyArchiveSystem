package org.genealogyarchive.data.ownership;

import java.time.Instant;

/** One PostgreSQL backend, exactly: a PID alone may be reused, the pair with its start time identifies the session. */
public record BackendId(int pid, Instant startedAt) {
}
