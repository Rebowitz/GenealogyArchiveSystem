package org.genealogyarchive.platform.installation;

import java.nio.file.Path;

/**
 * Test-only, for the CI service tests: takes a provisioned fence under the product's own protection rule, says HELD or REFUSED, and
 * keeps it until its input ends.
 */
final class FenceProbe {

    private FenceProbe() {
    }

    public static void main(String[] args) throws Exception {
        try {
            InstallationFence fence = InstallationFence.hold(Path.of(args[0]), InstallationFence.Mode.valueOf(args[1]));
            System.out.println("HELD " + fence.problem().orElse("without a problem"));
        } catch (NotEstablishedException e) {
            System.out.println("REFUSED " + e.getMessage());
        }
        while (System.in.read() >= 0) {
            // until the input ends
        }
    }
}
