package org.genealogyarchive.platform.installation;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;

/** Test-only: the real exclusive fence on a fixture file, whose owner and directory are not what an installation needs. */
public final class TestFence {

    private TestFence() {
    }

    /** @return asks for the present problem of the fence, which this process now holds until it ends */
    public static Supplier<Optional<String>> hold(Path file) throws NotEstablishedException {
        return InstallationFence.hold(file, InstallationFence.Mode.EXCLUSIVE, FenceProcess.FIXTURE)::problem;
    }
}
