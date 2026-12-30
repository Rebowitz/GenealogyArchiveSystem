package org.genealogyarchive.platform.installation;

/** Test-only, never packaged: {@link CandidateMechanisms} for files that belong to the user who runs the tests. */
public final class FixtureMechanisms {

    public static final CandidateMechanisms FIXTURE = new CandidateMechanisms(FenceProcess.FIXTURE);

    private FixtureMechanisms() {
    }
}
