package org.genealogyarchive.places;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** The limits of the search for cycles (finding 115-02), on links in memory. {@code JurisdictionCyclesIT} has the rest. */
class JurisdictionCyclesTest {

    private static JurisdictionLink link(UUID place, UUID within) {
        return new JurisdictionLink(UUID.randomUUID(), place, within, JurisdictionKind.CIVIL, JurisdictionBasis.UNKNOWN, null, null,
                LinkLifecycle.ACTIVE, Instant.EPOCH, 1);
    }

    /** {@code count} links, each Place within the next, and the last within the first. */
    private static List<JurisdictionLink> ring(UUID first, int count) {
        List<JurisdictionLink> links = new ArrayList<>();
        UUID at = first;
        for (int i = 1; i < count; i++) {
            UUID next = UUID.randomUUID();
            links.add(link(at, next));
            at = next;
        }
        links.add(link(at, first));
        return links;
    }

    @Test
    void theLongestWayIsFollowedToItsEndAndALongerOneIsReportedAsNotFollowed() {
        UUID start = UUID.randomUUID();
        List<List<JurisdictionLink>> found = new ArrayList<>();
        List<JurisdictionLink> longest = ring(start, JurisdictionCycles.MOST_LINKS);
        assertThat(JurisdictionCycles.search(start, longest, found)).isTrue();
        assertThat(found).containsExactly(longest);

        found.clear();
        assertThat(JurisdictionCycles.search(start, ring(start, JurisdictionCycles.MOST_LINKS + 1), found)).as("not complete").isFalse();
        assertThat(found).isEmpty();
    }

    /** A way that is too long ends only itself: the short cycle entered after it is found. */
    @Test
    void aWayThatIsTooLongDoesNotHideAShortCycle() {
        UUID start = UUID.randomUUID();
        List<JurisdictionLink> links = ring(start, JurisdictionCycles.MOST_LINKS + 1);
        List<JurisdictionLink> shorter = ring(start, 2);
        links.addAll(shorter);
        List<List<JurisdictionLink>> found = new ArrayList<>();
        assertThat(JurisdictionCycles.search(start, links, found)).isFalse();
        assertThat(found).containsExactly(shorter);
    }

    /** As deep as the number of steps would allow, on a stack much smaller than that of a request. */
    @Test
    void aVeryDeepWayNeedsNoDeepStack() throws InterruptedException {
        UUID start = UUID.randomUUID();
        List<JurisdictionLink> links = ring(start, JurisdictionCycles.MOST_STEPS);
        List<List<JurisdictionLink>> found = new ArrayList<>();
        AtomicReference<Object> outcome = new AtomicReference<>();
        Thread t = new Thread(null, () -> {
            try {
                outcome.set(JurisdictionCycles.search(start, links, found));
            } catch (StackOverflowError e) {
                outcome.set(e);
            }
        }, "small stack", 256 * 1024);
        t.start();
        t.join();
        assertThat(outcome.get()).isEqualTo(false);
        assertThat(found).isEmpty();
    }
}
