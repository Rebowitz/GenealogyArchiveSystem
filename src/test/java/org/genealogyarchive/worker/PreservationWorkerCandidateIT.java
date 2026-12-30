package org.genealogyarchive.worker;

import org.genealogyarchive.boot.CandidateProcesses;
import org.genealogyarchive.candidate.CandidateServices;
import org.genealogyarchive.config.InstallationConfig;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Map;

/** Gate C increment C14: {@link PreservationWorkerIT} over the integrated candidate's worker. */
@ExtendWith(CandidateServices.class)
class PreservationWorkerCandidateIT extends PreservationWorkerIT {

    @Override
    ConfigurableApplicationContext launch(InstallationConfig config, Map<String, Object> properties, Class<?> faults) {
        return CandidateProcesses.startWorker(CandidateServices.runtime(fx, config.storageRoots(), config.files()), properties, faults);
    }
}
