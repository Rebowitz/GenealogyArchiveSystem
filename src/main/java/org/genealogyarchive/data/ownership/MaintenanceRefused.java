package org.genealogyarchive.data.ownership;

/**
 * Maintenance stopped because something it needs is missing, contradictory or not established. What was committed before stays;
 * the installation is as the last completed step left it, and is not READY because of this run.
 */
public class MaintenanceRefused extends RuntimeException {

    public MaintenanceRefused(String message) {
        super(message);
    }

    public MaintenanceRefused(String message, Throwable cause) {
        super(message, cause);
    }

    /** It is not established whether a transaction took effect, because its session could not be shown to have ended. */
    public static final class Undecided extends MaintenanceRefused {
        Undecided(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
