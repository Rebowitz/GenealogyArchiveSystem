package org.genealogyarchive.web;

import org.genealogyarchive.boot.CandidateProcesses;
import org.genealogyarchive.candidate.CandidateServices;
import org.genealogyarchive.config.InstallationConfig;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.context.ConfigurableApplicationContext;

import java.util.Map;

/** Gate C increment C14: {@link FileWebIT} over the integrated candidate's web application. */
@ExtendWith(CandidateServices.class)
class FileWebCandidateIT extends FileWebIT {

    @Override
    ConfigurableApplicationContext launch(InstallationConfig config, Map<String, Object> properties) {
        return CandidateProcesses.startWeb(CandidateServices.runtime(fx, config.storageRoots(), config.files()), properties);
    }
}
