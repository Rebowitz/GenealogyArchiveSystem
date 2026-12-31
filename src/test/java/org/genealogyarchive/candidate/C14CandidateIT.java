package org.genealogyarchive.candidate;

import org.genealogyarchive.candidate.CandidateFixture.Proc;
import org.genealogyarchive.cli.Cli;
import org.genealogyarchive.testsupport.WebSession;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Gate C increment C14: one disposable installation of the integrated candidate, bootstrapped by offline maintenance and then used through
 * its real entry points: commands, web application and worker, each in a process of its own under the runtime role, with the real fence,
 * host identifier and process identity. Development evidence; it qualifies no mechanism and no platform.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class C14CandidateIT {

    static final Pattern OPERATION = Pattern.compile("\"operationId\":\"([0-9a-f-]{36})\"");
    static final Pattern FILE = Pattern.compile("\"fileId\":\"([0-9a-f-]{36})\"");

    private CandidateFixture c;
    private UUID volume;

    @BeforeAll
    void bootstrap(@TempDir Path temp) throws Exception {
        c = CandidateFixture.fresh(temp);
        assertThat(c.done(c.maintain("--request=bootstrap", "--name=Candidate Archive"))).contains("DONE attempt");
        c.observe();
        volume = c.prepare();
    }

    @AfterEach
    void nothingChangedWithoutOwnership() {
        c.stopAll();
        assertThat(c.unowned()).isEmpty();
    }

    @AfterAll
    void end() {
        c.close();
    }

    static WebSession signedIn(int port) {
        WebSession s = new WebSession(port);
        assertThat(WebSession.location(s.signIn("admin1", "a long test password 1"))).isNotEmpty().doesNotContain("error");
        return s;
    }

    static UUID upload(WebSession s, String name, byte[] bytes) {
        HttpResponse<String> started = s.submit("/files/upload", "/files/batches", Map.of());
        assertThat(started.statusCode()).as(started.body()).isEqualTo(302);
        String batch = WebSession.location(started).replaceAll(".*/files/batches/([0-9a-f-]{36}).*", "$1");
        HttpResponse<String> put = s.put("/files/upload", "/files/batches/" + batch + "/items/one", Map.of("X-File-Name", name),
                HttpRequest.BodyPublishers.ofByteArray(bytes));
        assertThat(put.statusCode()).as(put.body()).isEqualTo(200);
        return UUID.fromString(group(OPERATION, put.body()));
    }

    static String group(Pattern p, String text) {
        Matcher m = p.matcher(text);
        assertThat(m.find()).as(text).isTrue();
        return m.group(1);
    }

    static UUID archived(WebSession s, UUID operation) throws Exception {
        String status = "";
        for (int i = 0; i < 600; i++) {
            status = s.get("/files/operations/" + operation + "/status").body();
            if (status.contains("\"archived\":true")) {
                return UUID.fromString(group(FILE, status));
            }
            Thread.sleep(100);
        }
        throw new AssertionError("not archived: " + status);
    }

    private long count(String from) {
        return c.sql.sql("SELECT count(*) FROM gas." + from).query(Long.class).single();
    }

    private String[] refusedMaintenance() throws Exception {
        Proc p = c.run(c.maintain("--request=maintain"));
        assertThat(p.process.exitValue()).isEqualTo(Candidate.EXIT_REFUSED);
        return new String[] {p.said()};
    }

    @Test
    void c14_01_anUploadGoesThroughTheRealProcessesUnderOwnershipAndMaintenanceWaitsForThem() throws Exception {
        Proc web = c.start("serve");
        Proc worker = c.start("worker");
        WebSession s = signedIn(Integer.parseInt(web.await("SERVING")));
        worker.await("WORKING");
        assertThat(s.get("/actuator/health/readiness").statusCode()).isEqualTo(200);
        assertThat(c.sql.sql("SELECT DISTINCT usename FROM pg_stat_activity WHERE datname = :d AND pid <> pg_backend_pid()").param("d", c.db.name())
                .query(String.class).list()).as("the services connect as the runtime role only").containsExactly(c.roles.runtimeRole());

        byte[] bytes = new byte[3 * 1024 * 1024 + 5];
        new java.util.Random(14).nextBytes(bytes);
        UUID operation = upload(s, "Kirchenbuch 1803.tif", bytes);
        UUID file = archived(s, operation);
        assertThat(s.getBytes("/files/" + file + "/download").body()).isEqualTo(bytes);
        assertThat(c.sql.sql("SELECT DISTINCT pid || ' ' || session_role FROM c14.taken WHERE operation_id = :id").param("id", operation).query(String.class)
                .list()).as("the web process and the worker, each with ownership of its own").containsExactlyInAnyOrder(
                web.process.pid() + " " + c.roles.runtimeRole(), worker.process.pid() + " " + c.roles.runtimeRole());
        assertThat(c.sql.sql("SELECT DISTINCT host FROM c14.taken").query(String.class).list()).containsExactly(
                c.sql.sql("SELECT host_id FROM gas.installation_state").query(String.class).single());
        assertThat(count("file_operation WHERE effect_interval_id IS NOT NULL AND operation_id = '" + operation + "'")).isZero();

        // Maintenance closes the door first and then finds that producers are still alive. Nothing goes OFFLINE.
        List<String> before = c.receipts();
        assertThat(refusedMaintenance()[0]).contains("The installation fence is not free");
        assertThat(c.receipts()).isEqualTo(before);
        assertThat(c.mode()).isEqualTo("READY");
        assertThat(c.runtimeOpen()).isFalse();
        // READY is not enough to go on: neither a new process nor a reopening gets in.
        assertThat(c.run(c.maintain("--request=reopen")).said()).contains("REFUSED", "no exit is pending");
        assertThat(c.run("worker").process.exitValue()).isNotZero();

        web.kill();
        worker.kill();
        assertThat(c.done(c.maintain("--request=maintain"))).contains("DONE attempt");
        assertThat(c.receipts()).hasSize(before.size() + 2).endsWith("ENTER_OFFLINE", "READY");
        Proc again = c.start("serve");
        assertThat(signedIn(Integer.parseInt(again.await("SERVING"))).getBytes("/files/" + file + "/download").body()).isEqualTo(bytes);
        again.kill();
    }

    @Test
    void c14_02_nothingElseIsAWayIn() throws Exception {
        List<String> receipts = c.receipts();
        assertThat(c.run("migrate").said()).contains("REFUSED: 'migrate' is not a way into this installation");
        assertThat(c.run("init-archive", "--name=Second").said()).contains("REFUSED: 'init-archive' is not a way into this installation");
        assertThat(c.run(c.maintain("--request=bootstrap", "--name=Second")).said()).contains("REFUSED", "an archive is initialized only once");
        assertThat(count("archive_instance")).isEqualTo(1);
        assertThat(c.receipts()).isEqualTo(receipts);
        // The ordinary product does not know this schema. Its worker and commands refuse it.
        for (String command : List.of("worker", "status", "create-admin --username=other", "migrate")) {
            ByteArrayOutputStream said = new ByteArrayOutputStream();
            PrintStream out = new PrintStream(said, true, StandardCharsets.UTF_8);
            Cli.Outcome outcome = new Cli(Map.of("GAS_NEW_ADMIN_PASSWORD", "another long password"), out, out)
                    .run((command + " --config=" + c.config).split(" (?=--)"));
            assertThat(outcome.exitCode()).as("%s: %s", command, said).isNotZero();
        }
        assertThat(count("app_user")).isEqualTo(1);
    }

    @Test
    void c14_03_theRuntimeRoleHasOnlyTheAdoptedPrivileges() throws Exception {
        try (var runtime = DriverManager.getConnection(c.db.url(), c.roles.runtimeRole(), c.db.password()); var s = runtime.createStatement()) {
            for (String refused : List.of("UPDATE gas.installation_state SET mode = 'OFFLINE'", "INSERT INTO gas.maintenance_receipt SELECT * FROM gas.maintenance_receipt",
                    "DELETE FROM gas.file_operation", "CREATE TABLE gas.x (y int)", "ALTER TABLE gas.file_operation DISABLE TRIGGER USER",
                    "UPDATE gas.flyway_schema_history SET success = true", "SET ROLE " + c.roles.adminRole(), "ALTER ROLE " + c.roles.runtimeRole() + " CREATEROLE")) {
                assertThatThrownBy(() -> s.execute(refused)).as(refused).isInstanceOf(SQLException.class).extracting("SQLState").isEqualTo("42501");
            }
            s.execute("SELECT mode FROM gas.installation_state");
        }
        // The services have the runtime role's credential and not the administrative one.
        assertThat(Files.readString(c.config)).contains("username: '" + c.roles.runtimeRole() + "'").doesNotContain(c.roles.adminRole());
    }

    @Test
    void c14_04_aProcessIsAdmittedOnlyToItsOwnReadyInstallation() throws Exception {
        Path identity = c.etc.resolve(CandidateInstallation.FILE_NAME);
        String configured = Files.readString(identity);
        try {
            Files.writeString(identity, configured.replace(CandidateFixture.INSTALLATION, "another-installation"));
            assertThat(c.run("serve").said()).contains("REFUSED: Not admitted", "INSTALLATION_BINDING");
            Files.writeString(identity, configured.replaceAll("expectedId=.*", "expectedId=" + UUID.randomUUID()));
            assertThat(c.run("worker").said()).contains("REFUSED: Not admitted", "ARCHIVE_ID");
            Files.writeString(identity, configured.replaceAll("archive.expectedId=.*", ""));
            assertThat(c.run("serve").said()).contains("REFUSED: No expected Archive ID is configured");
        } finally {
            Files.writeString(identity, configured);
        }
        Files.delete(c.etc.resolve("installation.fence.anchor"));
        try {
            assertThat(c.run("serve").said()).contains("REFUSED: This process may not run", "not the provisioned object");
        } finally {
            Files.createLink(c.etc.resolve("installation.fence.anchor"), c.fence);
        }
        byte[] report = c.sql.sql("SELECT ready_report_digest FROM gas.installation_state").query(byte[].class).single();
        c.sql.sql("UPDATE gas.installation_state SET mode = 'OFFLINE', ready_report_digest = NULL").update();
        try {
            assertThat(c.run("serve").said()).contains("REFUSED: Not admitted", "INSTALLATION_MODE");
            assertThat(c.run("create-admin", "--username=x").said()).contains("REFUSED: The archive is not ready");
        } finally {
            c.sql.sql("UPDATE gas.installation_state SET mode = 'READY', ready_report_digest = :r").param("r", report).update();
        }
    }

    /** D4-51D: what is not marked as disposable is refused by services and by maintenance, before either has any effect. */
    @Test
    void c14_05_whatIsNotADisposableFixtureIsRefused() throws Exception {
        String comment = c.sql.sql("SELECT shobj_description(oid, 'pg_database') FROM pg_database WHERE datname = current_database()").query(String.class).single();
        String database = "COMMENT ON DATABASE " + c.db.name() + " IS ";
        List<String> receipts = c.receipts();
        c.sql.sql(database + "'an archive'").update();
        try {
            assertThat(c.run("worker").said()).contains("REFUSED: Not admitted", "is not a disposable test database");
            assertThat(refusedMaintenance()[0]).contains("is not a disposable test database");
        } finally {
            c.sql.sql(database + "'" + comment + "'").update();
        }
        Path witness = DisposableFixture.witness(c.newRoot());
        Files.writeString(witness, DisposableFixture.TOKEN_PREFIX + UUID.randomUUID());
        try {
            assertThat(c.run("worker").said()).contains("REFUSED: Not admitted", "is not disposable test storage");
            assertThat(refusedMaintenance()[0]).contains("is not disposable test storage");
        } finally {
            Files.writeString(witness, comment);
        }
        assertThat(c.receipts()).isEqualTo(receipts);
        assertThat(c.runtimeOpen()).as("maintenance had not begun").isTrue();
        assertThat(c.application).exists();
    }

    /** OD-4: running processes notice that they are no longer admitted, end by themselves, and write nothing any more. */
    @Test
    void c14_06_aMismatchFoundWhileRunningEndsTheProcesses() throws Exception {
        Proc web = c.start("serve");
        Proc worker = c.start("worker");
        web.await("SERVING");
        worker.await("WORKING");
        String host = c.sql.sql("SELECT host_id FROM gas.installation_state").query(String.class).single();
        c.sql.sql("UPDATE gas.installation_state SET host_id = 'another-host'").update();
        try {
            assertThat(web.end()).as(web.said()).isEqualTo(Candidate.EXIT_IDENTITY);
            assertThat(worker.end()).as(worker.said()).isEqualTo(Candidate.EXIT_IDENTITY);
        } finally {
            c.sql.sql("UPDATE gas.installation_state SET host_id = :h").param("h", host).update();
        }
    }

    /**
     * D4-50B: a worker is killed in the middle of a copy. Its token stays, and as nothing here can establish that its storage requests are
     * settled, no worker, no administrator and no maintenance takes the operation over. The archive stays usable.
     */
    @Test
    void c14_07_theWorkOfAKilledWorkerIsNotTakenOver() throws Exception {
        Proc web = c.start("serve");
        WebSession s = signedIn(Integer.parseInt(web.await("SERVING")));
        UUID operation = upload(s, "abandoned.tif", new byte[5 * 1024 * 1024]);
        Proc first = c.start(List.of("gas.test.pause-at=DURING_COPY"), "worker");
        assertThat(first.await("PAUSED")).isEqualTo(operation.toString());
        first.kill();
        String token = "SELECT effect_interval_id::text || state || target_path FROM gas.file_operation WHERE operation_id = :id";
        String left = c.sql.sql(token).param("id", operation).query(String.class).single();
        assertThat(left).contains("PROMOTING");

        Proc second = c.start("worker");
        second.await("WORKING");
        UUID other = upload(s, "other.tif", "another upload".getBytes(StandardCharsets.UTF_8));
        archived(s, other);
        Thread.sleep(3000); // it looks for work to recover every second
        assertThat(c.sql.sql(token).param("id", operation).query(String.class).single()).isEqualTo(left);
        web.kill();
        second.kill();
        // Maintenance does not settle it either; it reports it and leaves it.
        c.done(c.maintain("--request=maintain"));
        assertThat(c.sql.sql(token).param("id", operation).query(String.class).single()).isEqualTo(left);
        try (var reports = Files.list(c.admin)) {
            assertThat(reports.filter(f -> f.getFileName().toString().startsWith("report-")).map(f -> {
                try {
                    return Files.readString(f);
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            })).anyMatch(r -> r.contains("operations still owned by a process of this host: 1"));
        }
    }

    /** s.6.6 with the durable record: killed after NOLOGIN, and killed between READY and the end of the freeze. */
    @Test
    void c14_08_maintenanceKilledOnTheWayIsContinuedByWhatIsRecorded() throws Exception {
        int receipts = c.receipts().size();
        Proc entering = c.start(List.of("gas.test.stop-at=observe:1"), c.maintain("--request=maintain"));
        entering.await("STOPPED");
        // While it lives, no other has the record.
        assertThat(refusedMaintenance()[0]).contains("The attempt record is in use by another maintenance run");
        entering.kill();
        assertThat(c.receipts()).hasSize(receipts);
        // Frozen and closed: the runtime role cannot connect. As with any unavailable database the process waits, and is never ready.
        Proc closed = c.start(List.of(), "serve");
        int port = Integer.parseInt(closed.await("SERVING"));
        assertThat(new WebSession(port).get("/actuator/health/readiness").statusCode()).isEqualTo(503);
        assertThat(closed.said()).contains("Runtime admission refused", "is not permitted to log in");
        closed.kill();
        assertThat(c.run(c.maintain("--request=reopen")).said()).contains("REFUSED", "no exit is pending");

        Proc leaving = c.start(List.of("gas.test.stop-at=unfreeze:1"), c.maintain("--request=maintain"));
        leaving.await("STOPPED");
        assertThat(c.run("serve").said()).as("READY, but the tool still has the fence").contains("The installation is under maintenance");
        leaving.kill();
        assertThat(c.mode()).isEqualTo("READY");
        assertThat(c.application).doesNotExist();
        List<String> ready = c.receipts();
        // Somebody changed the application meanwhile: what was done before no longer holds.
        Path aside = c.application.resolveSibling(InstalledMaintenanceHost.APPLICATION + ".frozen");
        Files.writeString(aside, "something else");
        assertThat(c.run(c.maintain("--request=reopen")).said()).contains("REFUSED", "the launch artifacts");
        assertThat(c.application).doesNotExist();
        Files.copy(c.target, aside, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        c.done(c.maintain("--request=reopen"));
        assertThat(c.application).hasSameBinaryContentAs(c.target);
        assertThat(c.receipts()).as("READY is not written again").isEqualTo(ready).hasSize(receipts + 2);
        assertThat(c.run(c.maintain("--request=reopen")).said()).contains("REFUSED", "no exit is pending");
        assertThat(c.done("status")).contains("ready: true");
    }
}
