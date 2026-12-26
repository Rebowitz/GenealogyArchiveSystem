package org.genealogyarchive.platform.installation;

/**
 * A fact about this host or process could not be established: missing, unreadable, malformed, contradictory, late, or not
 * protected as required. Nothing may be assumed in its place; there is no default and no fallback source.
 */
public final class NotEstablishedException extends Exception {

    NotEstablishedException(String message) {
        super(message);
    }

    NotEstablishedException(String message, Throwable cause) {
        super(message + ": " + cause, cause);
    }
}
