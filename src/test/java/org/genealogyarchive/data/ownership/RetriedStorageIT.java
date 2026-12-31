package org.genealogyarchive.data.ownership;

import org.genealogyarchive.boot.CoreServices;
import org.genealogyarchive.config.InstallationConfig.FileSettings;
import org.genealogyarchive.files.VolumeRoots;
import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.SafeFiles;
import org.genealogyarchive.preservation.ArchivalFile;
import org.genealogyarchive.preservation.FaultPoints.Point;
import org.genealogyarchive.preservation.OperationState;
import org.genealogyarchive.security.PasswordHasher;
import org.genealogyarchive.testsupport.FaultyFiles;
import org.genealogyarchive.testsupport.FaultyFiles.Request;
import org.genealogyarchive.testsupport.PreservationFixture;
import org.genealogyarchive.testsupport.ScriptedFaults.SimulatedCrash;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.FileSystemException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * GAS-P4-045 (D4-46 Assignment 105): each request that Windows repeats, as the product itself makes it, fails once with the English
 * message that Assignment 103 had trusted, and then succeeds. Whatever the first request did, ownership of every operation taking part
 * stays. On other hosts nothing is repeated, and the failure itself has the same result.
 */
class RetriedStorageIT extends IsolatedPreservationHarness {

    private static final boolean REPEATS = SafeFiles.host() == HostPlatform.WINDOWS;
    private static final String IN_USE = "The process cannot access the file because it is being used by another process";

    private enum First {
        /** Healthy: it succeeds at once. */
        SUCCEEDS,
        /** It fails, and nothing is seen to have changed. */
        FAILS,
        /** It fails after it did something, although the next one succeeds. */
        FAILS_AFTER_AN_EFFECT
    }

    private final FaultyFiles storage = new FaultyFiles(FileSystems.getDefault());
    /** The requests concerned, in order. */
    private final List<Path> requests = new ArrayList<>();

    @Override
    IsolatedPreservation assemble(DataSource on, PreservationFixture of, EffectLifecycle with) {
        admitted = new AdmittedEffects(with, on, java.time.Duration.ofSeconds(20), exclusion());
        effects = new OwnedOperationEffects(admitted, with, owner(), on);
        FileSettings s = of.settings();
        FileSettings reached = new FileSettings(s.stagingDirectory().map(storage::of), s.cacheDirectory(), s.maxUploadBytes(), s.receivingTimeout());
        CoreServices product = CoreServices.create(on, new VolumeRoots(Map.of(of.volumeId, storage.of(of.volumeRoot))), Clock.systemUTC(),
                new PasswordHasher(4), reached, of.faults);
        return IsolatedPreservation.over(product.preservation().context(), effects);
    }

    private static FileSystemException inUse(Path file) {
        return new FileSystemException(file.toString(), null, IN_USE);
    }

    private void first(Request request, Path file, First what) {
        storage.faults = (asked, at, real) -> {
            if (asked == request && at.equals(file)) {
                requests.add(at);
                if (requests.size() == 1 && what != First.SUCCEEDS) {
                    if (what == First.FAILS_AFTER_AN_EFFECT) {
                        Files.write(file, new byte[] {1}, java.nio.file.StandardOpenOption.APPEND);
                    }
                    throw inUse(at);
                }
            }
            real.run();
        };
    }

    private void asserted(First what, UUID... takingPart) {
        assertThat(requests).hasSize(what != First.SUCCEEDS && REPEATS ? 2 : 1);
        for (UUID id : takingPart) {
            if (what == First.SUCCEEDS) {
                assertThat(token(id)).as("given up").isNull();
            } else {
                assertKept(id, token(id));
            }
        }
    }

    @ParameterizedTest
    @EnumSource(First.class)
    void p045_theRemovalOfAStagedUpload(First what) {
        UUID id = receive(b("a letter")).operationId();
        first(Request.DELETE, staged(id), what);
        assertThat(process(id)).isTrue();
        assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        assertThat(op(id).stagingCleaned()).as("the last request succeeded").isEqualTo(REPEATS || what == First.SUCCEEDS);
        asserted(what, id);
    }

    /** The operation that archived the content takes part, and stays owned with the destruction. */
    @ParameterizedTest
    @EnumSource(First.class)
    void p045_theDeletionOfAnOriginal(First what) {
        ArchivalFile f = archived(b("a letter"));
        Path stored = fx.storedPath(f);
        UUID archiving = fx.preservation().context().operations().writersOfContent(f.contentId()).getFirst().operationId();
        ordinarily(() -> fx.preservation().files().delete(fx.admin, f.fileId(), fx.file(f.fileId()).version(), "test"));
        UUID id = isolated.files().destroy(fx.admin, f.fileId(), fx.file(f.fileId()).version(), "uploaded in error", null).operationId();
        assertThat(token(id)).isNull();
        first(Request.DELETE, stored, what);
        assertThat(isolated.destruction().process(id)).isTrue();
        assertThat(Files.exists(stored)).isEqualTo(!REPEATS && what != First.SUCCEEDS);
        assertThat(op(id).state()).isEqualTo(REPEATS || what == First.SUCCEEDS ? OperationState.COMPLETED : OperationState.CLEANUP_INCOMPLETE);
        asserted(what, id, archiving);
    }

    /** The effect: the object was at the other place, and is back when the move is repeated. */
    @ParameterizedTest
    @EnumSource(First.class)
    void p045_aMoveToQuarantine(First what) throws IOException {
        UUID id = interrupted(Point.DURING_COPY, large());
        Path source = target(id);
        long part = Files.size(source);
        storage.faults = (asked, at, real) -> {
            if (asked == Request.MOVE && at.equals(source)) {
                requests.add(at);
                if (requests.size() == 1 && what != First.SUCCEEDS) {
                    if (what == First.FAILS_AFTER_AN_EFFECT) {
                        real.run();
                        Path arrived = fx.volumeRoot.resolve(quarantined(id));
                        assertThat(arrived).hasSize(part);
                        Files.move(arrived, source);
                    }
                    throw inUse(at);
                }
            }
            real.run();
        };
        if (REPEATS || what == First.SUCCEEDS) {
            assertThat(process(id)).isTrue();
            assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        } else {
            assertThatThrownBy(() -> process(id)).isInstanceOf(RuntimeException.class);
        }
        asserted(what, id);
    }

    /**
     * The renewed force of a copy that an earlier attempt finished. Another force would succeed, but must not be asked for: it says
     * nothing about what the first failed to write.
     */
    @ParameterizedTest
    @EnumSource(value = First.class, names = {"SUCCEEDS", "FAILS"})
    void p045_aRequiredForceOfAFinishedCopy(First what) throws IOException {
        UUID id = interrupted(Point.BEFORE_PROTECT, b("a letter"));
        first(Request.FORCE, target(id), what);
        if (what == First.SUCCEEDS) {
            assertThat(process(id)).isTrue();
            assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
            assertThat(token(id)).isNull();
            assertThat(requests).as("before the copy is protected, and before it is archived").hasSize(2);
        } else {
            Throwable failure = catchThrowable(() -> process(id));
            assertKept(id, token(id));
            assertThat(failure).hasRootCauseInstanceOf(FileSystemException.class);
            assertThat(op(id).state()).as("nothing relies on it").isEqualTo(OperationState.PROMOTING);
            assertThat(requests).as("not repeated").hasSize(1);
        }
    }

    /** Opening the file for that force may be repeated, and is remembered like any other request. */
    @Test
    void p045_theOpeningForARequiredForce() throws IOException {
        UUID id = interrupted(Point.BEFORE_PROTECT, b("a letter"));
        Path copy = target(id);
        effects.beforeDurability = (operation, path) -> {
            if (requests.isEmpty() && path.toString().equals(copy.toString())) {
                first(Request.OPEN, copy, First.FAILS);
            }
        };
        if (REPEATS) {
            assertThat(process(id)).isTrue();
            assertThat(op(id).state()).isEqualTo(OperationState.COMPLETED);
        } else {
            assertThatThrownBy(() -> process(id)).hasRootCauseInstanceOf(FileSystemException.class);
        }
        assertThat(requests).isNotEmpty();
        assertKept(id, token(id));
    }

    /** The one failure that shows that nothing was done, by itself and after a request that does not. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void p045_anExclusiveCreationSettlesOnlyItself(boolean afterAFailedRequest) throws IOException {
        UUID id = receive(b("a letter")).operationId();
        Path place = Files.writeString(temp.resolve("object"), "somebody else's");
        try (var work = effects.begin(id).orElseThrow()) {
            assertThatThrownBy(() -> work.storage(place, () -> SafeFiles.withSharingRetry(() -> {
                requests.add(place);
                if (afterAFailedRequest && requests.size() == 1) {
                    throw inUse(place);
                }
                return SafeFiles.createExclusive(place);
            }, e -> work.unrecorded(place)))).isInstanceOf(FileSystemException.class);
        }
        assertThat(place).hasContent("somebody else's");
        asserted(afterAFailedRequest ? First.FAILS : First.SUCCEEDS, id);
    }

    /** An operation that the ordinary product left at {@code point}. */
    private UUID interrupted(Point point, byte[] bytes) {
        UUID id = ordinarily(() -> fx.receive(fx.editor, "scan.tif", bytes)).operationId();
        fx.faults.crashAt(point);
        ordinarily(() -> assertThatThrownBy(() -> fx.process(id)).isInstanceOf(SimulatedCrash.class));
        assertThat(op(id).targetCreated()).isTrue();
        assertThat(token(id)).isNull();
        return id;
    }

    private String quarantined(UUID id) {
        return fx.preservation().context().quarantine().forOperation(id).getFirst().quarantinePath();
    }
}
