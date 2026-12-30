package org.genealogyarchive.candidate;

import org.genealogyarchive.data.ownership.MaintenanceRefused;
import org.genealogyarchive.platform.HostPlatform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** What only the operating system's service manager can do or tell. Each returns what it observed, or refuses. */
public interface HostActions {

    /** M-2, and whether the services' processes have ended. */
    String freeze();

    /** Looks only. @throws MaintenanceRefused if the freeze is not in force */
    String observeFrozen();

    /** X-3 (d). */
    String unfreeze();

    /**
     * The candidate scripts for systemd ({@code maintenance-host.sh}) and Windows services ({@code maintenance-host.ps1}), of an installation
     * made by the product's installers.
     *
     * @param application the installed application file
     */
    record Scripted(Path script, Path application) implements HostActions {

        @Override
        public String freeze() {
            return run("freeze", "Freeze");
        }

        @Override
        public String observeFrozen() {
            return run("observe-frozen", "ObserveFrozen");
        }

        @Override
        public String unfreeze() {
            return run("unfreeze", "Unfreeze");
        }

        private String run(String linux, String windows) {
            boolean onWindows = HostPlatform.current() == HostPlatform.WINDOWS;
            ProcessBuilder b = new ProcessBuilder(onWindows
                    ? List.of(System.getenv("SystemRoot") + "\\System32\\WindowsPowerShell\\v1.0\\powershell.exe", "-NoProfile", "-NonInteractive",
                            "-ExecutionPolicy", "Bypass", "-File", script.toString(), "-Action", windows, "-AppDir", application.getParent().toString())
                    : List.of("/bin/bash", script.toString(), linux)).redirectErrorStream(true);
            // Set by a newer PowerShell above this process, it would keep this one from finding its own modules.
            b.environment().remove("PSModulePath");
            try {
                Process p = b.start();
                p.getOutputStream().close();
                String said = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
                if (!p.waitFor(5, TimeUnit.MINUTES) || p.exitValue() != 0) {
                    throw new MaintenanceRefused("The host action " + linux + " did not succeed: " + said);
                }
                return said.lines().reduce((x, y) -> y).orElseThrow(() -> new MaintenanceRefused("The host action " + linux + " said nothing"));
            } catch (IOException e) {
                throw new MaintenanceRefused("The host action " + linux + " could not be run", e);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new MaintenanceRefused("Interrupted during the host action " + linux, e);
            }
        }
    }
}
