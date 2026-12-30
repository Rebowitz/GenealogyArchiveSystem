package org.genealogyarchive.candidate;

import org.genealogyarchive.data.ownership.MaintenanceRefused;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Test-only, never packaged: a host without a service manager. What the scripts do with the application file happens; that services stop and
 * stay stopped is only noted. The fence, which the test's processes really hold, is what excludes them.
 *
 * <p>With {@code gas.test.stop-at=<action>:<n>}, the nth call of that action says STOPPED and never returns.
 */
record FixtureActions(Path application, Path config) implements HostActions {

    private static final java.util.Map<String, Integer> CALLS = new java.util.HashMap<>();

    private static void at(String action) {
        int n = CALLS.merge(action, 1, Integer::sum);
        if ((action + ":" + n).equals(System.getProperty("gas.test.stop-at"))) {
            System.out.println("STOPPED");
            try {
                Thread.sleep(Long.MAX_VALUE);
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    /** What the units of an installed host say: the application and the configuration that its services start with. */
    static final String UNITS = "units";

    @Override
    public String observeTargets() {
        try {
            String units = Files.readString(config.resolveSibling(UNITS));
            if (!units.equals(application + "\n" + config + "\n")) {
                throw new MaintenanceRefused("the services start " + units.replace("\n", " "));
            }
            return "fixture: the services are this installation's";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path aside() {
        return application.resolveSibling(application.getFileName() + ".frozen");
    }

    @Override
    public String freeze() {
        at("freeze");
        try {
            if (!Files.exists(aside())) {
                Files.move(application, aside());
            }
            at("frozen");
            return observe();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String observeFrozen() {
        at("observe");
        return observe();
    }

    private String observe() {
        if (Files.exists(application) || !Files.exists(aside())) {
            throw new MaintenanceRefused("the application is in place");
        }
        return "fixture: application moved aside; no service manager";
    }

    @Override
    public String unfreeze() {
        at("unfreeze");
        try {
            if (Files.exists(aside())) {
                Files.move(aside(), application);
            }
            return "fixture: application in place";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
