package org.genealogyarchive.candidate;

/** The candidate does not do this, and did nothing. */
public final class CandidateRefused extends RuntimeException {

    CandidateRefused(String message) {
        super(message);
    }

    CandidateRefused(String message, Throwable cause) {
        super(message + ": " + cause.getMessage(), cause);
    }
}
