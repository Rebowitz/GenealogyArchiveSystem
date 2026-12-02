package org.genealogyarchive.testsupport;

import org.genealogyarchive.preservation.FileOperation;
import org.genealogyarchive.preservation.OperationEvent;
import org.genealogyarchive.preservation.OperationState;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * GAS-P4-006: checks that an upload was handed off by its own receiver, independent of whether a concurrent recovery
 * pass has already started promoting it.
 *
 * <p>{@code IngestionService.receive} commits RECEIVING → STAGED and then re-reads the operation. A recovery pass
 * running alongside it may legitimately advance STAGED → PROMOTING (and further) in between, so the state of the
 * returned snapshot is not a scheduling-independent fact. What is: the receiver itself recorded RECEIVING → STAGED
 * with the received size, nothing ever recorded ABANDONED, and every later state belongs to the promotion
 * sequence. Anything else (BLOCKED, WAITING_FOR_VOLUME, CANCELLED, REJECTED, cleanup states, a state going backwards)
 * fails, with the operation's whole history in the message.
 */
public final class ReceiverHandOff {

    /** STAGED and the legitimate subsequent states of the promotion sequence, in order. */
    public static final List<OperationState> PROMOTION_SEQUENCE = List.of(OperationState.STAGED,
            OperationState.PROMOTING, OperationState.PROMOTED, OperationState.COMMITTED, OperationState.COMPLETED);

    private ReceiverHandOff() {
    }

    /**
     * @param returned     what {@code receive} returned
     * @param receivedSize the number of bytes the client sent
     */
    public static void assertStagedByReceiver(PreservationFixture fx, FileOperation returned, long receivedSize) {
        UUID id = returned.operationId();
        FileOperation now = fx.operation(id);
        List<OperationEvent> events = fx.preservation().context().operations().events(id);
        String history = describe(now, events);

        assertThat(returned.state()).as("state returned by receive; %s", history).isIn(PROMOTION_SEQUENCE);
        assertThat(now.state()).as("current state; %s", history).isIn(PROMOTION_SEQUENCE);
        assertThat(returned.expectedSize()).as("expected size; %s", history).isEqualTo(receivedSize);

        assertThat(events).as("an ABANDONED event; %s", history)
                .noneMatch(e -> OperationState.ABANDONED.name().equals(e.toState()));
        List<OperationEvent> handOffs = events.stream()
                .filter(e -> OperationState.RECEIVING.name().equals(e.fromState())
                        && !OperationState.RECEIVING.name().equals(e.toState()))
                .toList();
        assertThat(handOffs).as("the transitions out of RECEIVING; %s", history).hasSize(1);
        OperationEvent handOff = handOffs.get(0);
        assertThat(handOff.toState()).as("the receiver's hand-off; %s", history).isEqualTo(OperationState.STAGED.name());
        assertThat(handOff.detail()).as("the receiver's hand-off detail; %s", history)
                .isEqualTo("received " + receivedSize + " bytes");

        int previous = -1;
        for (OperationEvent e : events) {
            if (e.seq() <= handOff.seq()) {
                continue;
            }
            OperationState to = OperationState.valueOf(e.toState());
            int position = PROMOTION_SEQUENCE.indexOf(to);
            assertThat(position).as("event %d (%s → %s) leaves the promotion sequence; %s", e.seq(), e.fromState(),
                    e.toState(), history).isGreaterThanOrEqualTo(0);
            assertThat(position).as("event %d (%s → %s) goes backwards; %s", e.seq(), e.fromState(), e.toState(),
                    history).isGreaterThanOrEqualTo(previous);
            previous = position;
        }
    }

    private static String describe(FileOperation now, List<OperationEvent> events) {
        return "operation " + now.operationId() + " is " + now.state() + " (" + now.message() + "), history: "
                + events.stream().map(e -> e.seq() + ":" + e.fromState() + "→" + e.toState() + " [" + e.detail() + "]")
                .collect(Collectors.joining("; "));
    }
}
