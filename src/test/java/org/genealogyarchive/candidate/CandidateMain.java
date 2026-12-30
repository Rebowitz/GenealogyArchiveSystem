package org.genealogyarchive.candidate;

import org.genealogyarchive.platform.installation.CandidateMechanisms;

/** The candidate package's entry: the installed host's mechanisms, and no other. */
public final class CandidateMain {

    private CandidateMain() {
    }

    public static void main(String[] args) {
        Integer code = new Candidate(System.getenv(), System.out, CandidateMechanisms.INSTALLED, null).run(args);
        if (code != null) {
            System.exit(code);
        }
    }
}
