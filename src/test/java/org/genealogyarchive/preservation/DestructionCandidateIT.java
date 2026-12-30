package org.genealogyarchive.preservation;

import org.genealogyarchive.candidate.CandidateServices;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Gate C increment C14: {@link DestructionIT} over the services of the integrated candidate. Since the correction of GAS-P4-045 that includes the
 * accepted retry of a removal that the host refused: nothing was changed, so ownership is given up and a later attempt completes it.
 */
@ExtendWith(CandidateServices.class)
class DestructionCandidateIT extends DestructionIT {
}
