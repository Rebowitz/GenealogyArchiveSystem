package org.genealogyarchive.data.ownership;

import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Role;
import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.data.BackgroundJobRepository;
import org.genealogyarchive.data.HistoricalDateRepository;
import org.genealogyarchive.data.WorkerPresenceRepository;
import org.genealogyarchive.jobs.JobState;
import org.genealogyarchive.security.AppUser;
import org.genealogyarchive.testsupport.ArchiveFixtures;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gate C increment C13: the writers that the {@code *RuntimeRoleIT} suites do not reach (jobs, worker presence, users, volumes,
 * the archive's name) under the adopted privileges of the runtime role.
 */
@ExtendWith(RuntimeRoleServices.class)
class C13WriterCompatibilityIT {

    @TempDir
    Path temp;

    @Test
    void c13_23_administrationAndTheWorkersBookkeepingWorkAsTheRuntimeRole() throws Exception {
        try (PreservationFixture fx = PreservationFixture.create(temp); var c = fx.serviceDataSource().getConnection();
             var rs = c.createStatement().executeQuery("SELECT current_user::text, (SELECT datdba::regrole::text FROM pg_database WHERE datname = current_database())")) {
            rs.next();
            assertThat(rs.getString(1)).as("really the runtime role").endsWith("_runtime").isNotEqualTo(rs.getString(2));
            CoreServices s = fx.services();

            BackgroundJobRepository jobs = new BackgroundJobRepository(fx.serviceDataSource());
            Instant now = Instant.now();
            UUID worker = UUID.randomUUID();
            UUID done = UUID.randomUUID();
            UUID failing = UUID.randomUUID();
            jobs.insert(done, "test", "{}", 3, now);
            var job = jobs.claim(List.of("test"), worker, now, Duration.ofMinutes(1)).orElseThrow();
            assertThat(jobs.renew(done, job.leaseToken(), Duration.ofMinutes(1), now)).isTrue();
            assertThat(jobs.succeed(done, job.leaseToken(), now)).isTrue();
            jobs.insert(failing, "test", "{}", 1, now);
            job = jobs.claim(List.of("test"), worker, now, Duration.ofMinutes(1)).orElseThrow();
            assertThat(jobs.fail(failing, job.leaseToken(), "x", now, null)).isTrue();
            assertThat(jobs.retry(failing, now)).isTrue();
            jobs.failExpiredWithoutAttemptsLeft(now);
            assertThat(jobs.findById(done).orElseThrow().state()).isEqualTo(JobState.SUCCEEDED);

            WorkerPresenceRepository presence = new WorkerPresenceRepository(fx.serviceDataSource());
            presence.heartbeat(worker, now, now, "test");
            presence.heartbeat(worker, now, now.plusSeconds(1), "test");
            presence.remove(worker);
            assertThat(presence.findAll()).isEmpty();

            AppUser u = s.users().create(fx.admin, "another", "Another", Role.EDITOR, ArchiveFixtures.PASSWORD);
            u = s.users().update(fx.admin, u.userId(), u.version(), "Renamed", Role.VIEWER, true);
            s.users().resetPassword(fx.admin, u.userId(), u.version(), ArchiveFixtures.PASSWORD + "2");
            s.users().changeOwnPassword(Actor.user(u.userId(), u.username(), Role.VIEWER), ArchiveFixtures.PASSWORD + "2", ArchiveFixtures.PASSWORD + "3");
            assertThat(s.users().list(fx.admin)).hasSize(4);

            s.archives().rename(fx.admin, s.archives().view(fx.admin).version(), "Renamed Archive", "test");
            var volume = s.volumes().register(Actor.commandLine(), "Second", "second", null, false);
            volume = s.volumes().correct(fx.admin, volume.volumeId(), volume.version(), "Second", "backup", null, false, "test");
            s.volumes().retire(fx.admin, volume.volumeId(), volume.version(), "test");
            assertThat(new HistoricalDateRepository(fx.serviceDataSource()).all()).isEmpty();
        }
    }
}
