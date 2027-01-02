package org.genealogyarchive.people;

import org.genealogyarchive.access.AccessDeniedException;
import org.genealogyarchive.access.Actor;
import org.genealogyarchive.access.Permission;
import org.genealogyarchive.data.ArchivalRecordRepository;
import org.genealogyarchive.history.FieldChange;
import org.genealogyarchive.history.FieldClass;
import org.genealogyarchive.records.ArchivalRecord;
import org.genealogyarchive.records.Citation;
import org.genealogyarchive.records.RecordAccess;
import org.genealogyarchive.records.RecordLifecycle;
import org.genealogyarchive.records.Texts;
import org.genealogyarchive.service.NotFoundException;
import org.genealogyarchive.service.RuleViolationException;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

/**
 * Resolves the provenance of Names, relationships and jurisdiction links, for People and Places alike. A Record or
 * Citation that the reader may not see is answered as nonexistent when entered, and is left out when shown.
 */
public final class Provenances {

    private final ArchivalRecordRepository records;

    public Provenances(ArchivalRecordRepository records) {
        this.records = records;
    }

    /**
     * The stored form of {@code input}. Locks the Record (level 1), so it comes before any Person or Place is locked. A present
     * reference that the actor may not see is kept when nothing is entered in its place: the form could not show it. An entry
     * in its place replaces it here; corrections of Places go through {@link #correct}, which refuses that.
     */
    public Provenance resolve(Actor actor, ProvenanceInput input, Provenance current) {
        String note = Texts.optional(input.note(), "The note", 2000, true);
        Optional<Citation> cited = Optional.empty();
        if (!blank(input.citation())) {
            OptionalLong number = RecordAccess.friendlyNumber(input.citation(), ArchivalRecordRepository.CITATION_PREFIX);
            cited = number.isEmpty() ? Optional.empty() : records.citationByNumber(number.getAsLong());
            Citation c = cited.filter(x -> visible(actor, x)).orElseThrow(() -> new NotFoundException("The Citation"));
            if (c.lifecycle() == RecordLifecycle.DELETED && !c.citationId().equals(current.citationId())) {
                throw new RuleViolationException("The Citation " + c.friendlyId() + " is deleted.");
            }
        }
        UUID recordId = hiddenRecord(actor, current.recordId()) ? current.recordId() : null;
        if (!blank(input.record())) {
            OptionalLong number = RecordAccess.friendlyNumber(input.record(), ArchivalRecordRepository.PREFIX);
            Optional<ArchivalRecord> named = number.isEmpty() ? Optional.empty() : records.findByNumber(number.getAsLong());
            ArchivalRecord r = named.filter(x -> RecordAccess.canSee(actor, x))
                    .flatMap(x -> records.lockShared(x.recordId())).filter(x -> RecordAccess.canSee(actor, x))
                    .orElseThrow(() -> new NotFoundException("The Record"));
            if (r.lifecycle() == RecordLifecycle.DELETED && !r.recordId().equals(current.recordId())) {
                throw new RuleViolationException("The Record " + r.friendlyId() + " is deleted.");
            }
            recordId = r.recordId();
        }
        UUID citationId = cited.map(Citation::citationId)
                .orElse(current.citationId() != null && citation(actor, current.citationId()).isEmpty() ? current.citationId() : null);
        return new Provenance(recordId, citationId, note);
    }

    /**
     * As {@link #resolve}, but a reference that the actor may not see is never replaced (finding 115-01). Any entry in its place
     * gets the general refusal before anything is looked up, so that the answer is the same whatever was entered. The Record
     * and the Citation are judged one by one: each can be corrected while the other is withheld and stays.
     */
    public Provenance correct(Actor actor, ProvenanceInput input, Provenance current) {
        boolean recordWithheld = hiddenRecord(actor, current.recordId());
        boolean citationWithheld = current.citationId() != null && citation(actor, current.citationId()).isEmpty();
        if (recordWithheld && !blank(input.record()) || citationWithheld && !blank(input.citation())) {
            throw new AccessDeniedException(Permission.VIEW_RESTRICTED_RECORDS);
        }
        Provenance p = resolve(actor, input, current);
        return new Provenance(recordWithheld ? current.recordId() : p.recordId(),
                citationWithheld ? current.citationId() : p.citationId(), p.note());
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    private boolean hiddenRecord(Actor actor, UUID recordId) {
        return recordId != null && record(actor, recordId).isEmpty();
    }

    private boolean visible(Actor actor, Citation c) {
        return c.recordId() == null || record(actor, c.recordId()).isPresent();
    }

    private Optional<ArchivalRecord> record(Actor actor, UUID id) {
        return records.find(id).filter(r -> RecordAccess.canSee(actor, r));
    }

    private Optional<Citation> citation(Actor actor, UUID id) {
        return records.citation(id).filter(c -> visible(actor, c));
    }

    /** What the reader may see of it. */
    public ProvenanceView view(Actor actor, Provenance p) {
        return new ProvenanceView(p.recordId() == null ? null : record(actor, p.recordId()).orElse(null),
                p.citationId() == null ? null : citation(actor, p.citationId()).orElse(null), p.note());
    }

    /**
     * For Change History. A Citation is named together with its Record, so that the filter that withholds values naming a
     * restricted Record withholds it too.
     */
    public void changes(List<FieldChange> changes, Provenance before, Provenance after) {
        changes.add(FieldChange.of("provenance_record", FieldClass.CORRECTABLE, recordText(before.recordId()), recordText(after.recordId())));
        changes.add(FieldChange.of("provenance_citation", FieldClass.CORRECTABLE, citationText(before.citationId()),
                citationText(after.citationId())));
        changes.add(FieldChange.of("note", FieldClass.CORRECTABLE, before.note(), after.note()));
    }

    private String recordText(UUID id) {
        return id == null ? null : records.find(id).orElseThrow().friendlyId();
    }

    private String citationText(UUID id) {
        if (id == null) {
            return null;
        }
        Citation c = records.citation(id).orElseThrow();
        return c.friendlyId() + (c.recordId() == null ? "" : " (of " + recordText(c.recordId()) + ")");
    }
}
