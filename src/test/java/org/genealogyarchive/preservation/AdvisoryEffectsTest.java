package org.genealogyarchive.preservation;

import org.genealogyarchive.platform.HostPlatform;
import org.genealogyarchive.platform.SafeFiles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** GAS-P4-041, GAS-P4-043: the product's own effects do force and flush; a failure reaches the caller. */
class AdvisoryEffectsTest {

    @TempDir
    Path temp;

    private final OperationEffects.Work work = new AdvisoryEffects(null, null, null).cleanupOf(UUID.randomUUID());

    @Test
    void anExistingCopyIsForcedWithoutBeingChanged() throws IOException {
        Path copy = Files.writeString(temp.resolve("copy"), "bytes");
        work.settleContent(copy);
        SafeFiles.makeReadOnly(copy);
        work.settleContent(copy);
        assertThat(copy).hasContent("bytes");
        assertThat(SafeFiles.isReadOnly(copy)).isTrue();
        SafeFiles.clearReadOnly(copy);
        assertThatThrownBy(() -> work.settleContent(temp.resolve("missing"))).isInstanceOf(NoSuchFileException.class);
    }

    @Test
    void namesAreFlushedWhereTheHostCan() throws IOException {
        work.flushNames(temp);
        Path missing = temp.resolve("missing");
        if (SafeFiles.host() == HostPlatform.WINDOWS) {
            work.flushNames(missing); // nothing is done there, and nothing is claimed
        } else {
            assertThatThrownBy(() -> work.flushNames(missing)).isInstanceOf(NoSuchFileException.class);
        }
    }
}
