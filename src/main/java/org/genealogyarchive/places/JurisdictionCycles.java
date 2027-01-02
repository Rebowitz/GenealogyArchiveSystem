package org.genealogyarchive.places;

import org.genealogyarchive.dates.StoredHistoricalDate;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Cycles of jurisdiction links whose periods may overlap (D4-18). {@code complete} is false if there were too many to list
 * or to look through; that is shown too, never left out silently.
 *
 * <p>Periods are compared by the confirmed readings. What does not exclude an overlap leaves it possible: a missing,
 * unread, approximate or uncertain date, one that was read from an earlier wording, and a period that ends before it begins.
 */
public record JurisdictionCycles(List<Cycle> cycles, boolean complete) {

    /** One link of a cycle with its two Places. */
    public record Step(JurisdictionLink link, Place place, Place within) {
    }

    /** From the Place back to itself. */
    public record Cycle(List<Step> steps) {
    }

    static final int MOST_CYCLES = 20;
    static final int MOST_STEPS = 20_000;

    /** A span of days; null for an open end. */
    private record Span(Long from, Long to) {

        static Span of(JurisdictionLink l) {
            Long from = firm(l.validFrom()) ? l.validFrom().envelope().earliestJdn() : null;
            Long to = firm(l.validTo()) ? l.validTo().envelope().latestJdn() : null;
            return from != null && to != null && from > to ? new Span(null, null) : new Span(from, to);
        }

        private static boolean firm(StoredHistoricalDate d) {
            return d != null && !d.interpretationStale() && !d.envelope().approximate() && !d.envelope().uncertain();
        }

        /** The days of both, or null if there are none. */
        Span and(Span o) {
            Long f = from == null ? o.from : o.from == null ? from : Long.valueOf(Math.max(from, o.from));
            Long t = to == null ? o.to : o.to == null ? to : Long.valueOf(Math.min(to, o.to));
            return f != null && t != null && f > t ? null : new Span(f, t);
        }
    }

    /**
     * Adds to {@code found} each way from {@code start} back to it along {@code links} that could hold at one time.
     *
     * @return whether everything was looked at
     */
    static boolean search(UUID start, List<JurisdictionLink> links, List<List<JurisdictionLink>> found) {
        // Only Places from which the start can be reached again matter. In an ordinary hierarchy there are none.
        Map<UUID, List<UUID>> below = new HashMap<>();
        links.forEach(l -> below.computeIfAbsent(l.jurisdictionPlaceId(), x -> new ArrayList<>()).add(l.placeId()));
        Set<UUID> leadsBack = new HashSet<>(Set.of(start));
        Deque<UUID> open = new ArrayDeque<>(leadsBack);
        while (!open.isEmpty()) {
            for (UUID p : below.getOrDefault(open.pop(), List.of())) {
                if (leadsBack.add(p)) {
                    open.push(p);
                }
            }
        }
        Map<UUID, List<JurisdictionLink>> up = new HashMap<>();
        links.stream().filter(l -> leadsBack.contains(l.jurisdictionPlaceId()))
                .forEach(l -> up.computeIfAbsent(l.placeId(), x -> new ArrayList<>()).add(l));
        int[] steps = {0};
        return walk(start, start, new Span(null, null), new ArrayList<>(), new HashSet<>(Set.of(start)), up, found, steps);
    }

    private static boolean walk(UUID start, UUID at, Span span, List<JurisdictionLink> path, Set<UUID> visited,
                                Map<UUID, List<JurisdictionLink>> up, List<List<JurisdictionLink>> found, int[] steps) {
        for (JurisdictionLink l : up.getOrDefault(at, List.of())) {
            if (++steps[0] > MOST_STEPS) {
                return false;
            }
            Span both = span.and(Span.of(l));
            if (both == null) {
                continue;
            }
            UUID next = l.jurisdictionPlaceId();
            if (next.equals(start)) {
                if (found.size() == MOST_CYCLES) {
                    return false;
                }
                path.add(l);
                found.add(List.copyOf(path));
                path.remove(path.size() - 1);
            } else if (visited.add(next)) {
                path.add(l);
                if (!walk(start, next, both, path, visited, up, found, steps)) {
                    return false;
                }
                path.remove(path.size() - 1);
                visited.remove(next);
            }
        }
        return true;
    }
}
