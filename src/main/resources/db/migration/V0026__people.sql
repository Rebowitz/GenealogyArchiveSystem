-- V0026 - Phase 4 WP2: Persons, Names, Person Relationships and Person-identity proposals (BUILD-SPEC s.8, s.11,
-- s.15, s.16; ADR-0012 s.1, s.3, s.6; decisions D4-02, D4-03, D4-07 to D4-11, D4-15 to D4-17, D4-22, D4-23, D4-29).
--
-- Additive only: no accepted table or row is changed, and no Person, Name or relationship is created from existing
-- text (UP-006). Nothing here is ever deleted, and nothing is derived: no row of one table creates a row of another.
--
-- Not here, because later work packages own them: the Mention reference of a Name's provenance (V0028, with the
-- mention table), and the restriction protocol with its deferred invariant triggers (V0028, WP5).

CREATE SEQUENCE friendly_id_seq_person NO CYCLE;
INSERT INTO friendly_id_series (object_type, prefix, min_digits, sequence_name) VALUES
    ('person', 'P', 5, 'friendly_id_seq_person');

-- A Person needs nothing beyond its identity (A-003). There is no sex or gender field (D4-22), no birth, marriage or
-- death date (D4-07), and no merged state (D4-09). living_status is only what a researcher entered (SEC-006).
CREATE TABLE person (
    person_id        uuid        PRIMARY KEY,
    friendly_number  bigint      NOT NULL UNIQUE CHECK (friendly_number >= 1),
    display_name_id  uuid,
    living_status    text        NOT NULL DEFAULT 'UNKNOWN' CHECK (living_status IN ('UNKNOWN', 'LIVING', 'DECEASED')),
    note             text        CHECK (note IS NULL OR length(btrim(note)) BETWEEN 1 AND 8000),
    restriction      text        NOT NULL DEFAULT 'NORMAL' CHECK (restriction IN ('NORMAL', 'RESTRICTED')),
    lifecycle        text        NOT NULL DEFAULT 'ACTIVE' CHECK (lifecycle IN ('ACTIVE', 'DELETED')),
    deleted_at       timestamptz,
    deleted_by       uuid        REFERENCES app_user (user_id),
    created_at       timestamptz NOT NULL,
    created_by       uuid        REFERENCES app_user (user_id),
    row_version      bigint      NOT NULL DEFAULT 1 CHECK (row_version >= 1),
    CHECK ((lifecycle = 'DELETED') = (deleted_at IS NOT NULL)),
    CHECK (deleted_by IS NULL OR deleted_at IS NOT NULL)
);
CREATE TRIGGER person_identity_immutable
    BEFORE UPDATE ON person
    FOR EACH ROW EXECUTE FUNCTION reject_identity_change('person_id', 'friendly_number', 'created_at', 'created_by');
CREATE TRIGGER person_no_delete BEFORE DELETE ON person FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER person_no_truncate BEFORE TRUNCATE ON person FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

-- Names (D4-10, D4-11; P-001). The Name as written is the authority; the parts are optional and never derived from it.
-- Several Names of one type coexist (A-010).
CREATE TABLE person_name (
    person_name_id      uuid        PRIMARY KEY,
    person_id           uuid        NOT NULL REFERENCES person (person_id),
    name_as_written     text        NOT NULL CHECK (length(btrim(name_as_written)) BETWEEN 1 AND 500),
    given               text        CHECK (given IS NULL OR length(btrim(given)) BETWEEN 1 AND 200),
    surname             text        CHECK (surname IS NULL OR length(btrim(surname)) BETWEEN 1 AND 200),
    prefix              text        CHECK (prefix IS NULL OR length(btrim(prefix)) BETWEEN 1 AND 100),
    suffix              text        CHECK (suffix IS NULL OR length(btrim(suffix)) BETWEEN 1 AND 100),
    name_type           text        REFERENCES person_name_type (code),
    valid_from_date_id  uuid        UNIQUE REFERENCES historical_date (historical_date_id),
    valid_to_date_id    uuid        UNIQUE REFERENCES historical_date (historical_date_id),
    record_id           uuid        REFERENCES archival_record (record_id),
    citation_id         uuid        REFERENCES citation (citation_id),
    note                text        CHECK (note IS NULL OR length(btrim(note)) BETWEEN 1 AND 2000),
    sequence_number     integer     NOT NULL CHECK (sequence_number >= 1),
    lifecycle           text        NOT NULL DEFAULT 'ACTIVE' CHECK (lifecycle IN ('ACTIVE', 'DELETED')),
    deleted_at          timestamptz,
    deleted_by          uuid        REFERENCES app_user (user_id),
    created_at          timestamptz NOT NULL,
    created_by          uuid        REFERENCES app_user (user_id),
    row_version         bigint      NOT NULL DEFAULT 1 CHECK (row_version >= 1),
    UNIQUE (person_name_id, person_id),
    CHECK (valid_from_date_id <> valid_to_date_id),
    CHECK ((lifecycle = 'DELETED') = (deleted_at IS NOT NULL)),
    CHECK (deleted_by IS NULL OR deleted_at IS NOT NULL)
);
CREATE INDEX person_name_person ON person_name (person_id, sequence_number);
CREATE INDEX person_name_record ON person_name (record_id);
CREATE INDEX person_name_citation ON person_name (citation_id);
CREATE TRIGGER person_name_identity_immutable
    BEFORE UPDATE ON person_name
    FOR EACH ROW EXECUTE FUNCTION reject_identity_change('person_name_id', 'person_id', 'created_at', 'created_by');
CREATE TRIGGER person_name_no_delete BEFORE DELETE ON person_name FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER person_name_no_truncate BEFORE TRUNCATE ON person_name FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

-- The preferred Name is a pointer to one of the Person's own Names.
ALTER TABLE person ADD CONSTRAINT person_display_name_is_own
    FOREIGN KEY (display_name_id, person_id) REFERENCES person_name (person_name_id, person_id);

-- Relationships (D4-07, D4-08; s.15, s.61). A researcher's interpretation, entered directly; never derived. Person A
-- holds the role that the type's label names: in PARENT_CHILD, A is the parent. Who is related and how is fixed: a
-- mistaken relationship is withdrawn, which is final, and the right one is entered. Any number of parents may be
-- recorded (P-005). The period is that of the relationship as entered. It is not a marriage date.
CREATE TABLE person_relationship (
    relationship_id      uuid        PRIMARY KEY,
    relationship_type    text        NOT NULL REFERENCES relationship_type (code),
    person_a_id          uuid        NOT NULL REFERENCES person (person_id),
    person_b_id          uuid        NOT NULL REFERENCES person (person_id),
    parentage_qualifier  text        REFERENCES parentage_qualifier (code),
    period_start_date_id uuid        UNIQUE REFERENCES historical_date (historical_date_id),
    period_end_date_id   uuid        UNIQUE REFERENCES historical_date (historical_date_id),
    record_id            uuid        REFERENCES archival_record (record_id),
    citation_id          uuid        REFERENCES citation (citation_id),
    note                 text        CHECK (note IS NULL OR length(btrim(note)) BETWEEN 1 AND 2000),
    lifecycle            text        NOT NULL DEFAULT 'ACTIVE' CHECK (lifecycle IN ('ACTIVE', 'WITHDRAWN')),
    withdrawn_at         timestamptz,
    withdrawn_by         uuid        REFERENCES app_user (user_id),
    created_at           timestamptz NOT NULL,
    created_by           uuid        REFERENCES app_user (user_id),
    row_version          bigint      NOT NULL DEFAULT 1 CHECK (row_version >= 1),
    CONSTRAINT person_relationship_not_to_self CHECK (person_a_id <> person_b_id),
    CHECK (period_start_date_id <> period_end_date_id),
    CHECK ((lifecycle = 'WITHDRAWN') = (withdrawn_at IS NOT NULL)),
    CHECK (withdrawn_by IS NULL OR withdrawn_at IS NOT NULL)
);
CREATE INDEX person_relationship_a ON person_relationship (person_a_id);
CREATE INDEX person_relationship_b ON person_relationship (person_b_id);
CREATE INDEX person_relationship_record ON person_relationship (record_id);
CREATE INDEX person_relationship_citation ON person_relationship (citation_id);
CREATE TRIGGER person_relationship_identity_immutable
    BEFORE UPDATE ON person_relationship
    FOR EACH ROW EXECUTE FUNCTION reject_identity_change('relationship_id', 'relationship_type', 'person_a_id',
                                                         'person_b_id', 'created_at', 'created_by');
CREATE TRIGGER person_relationship_no_delete
    BEFORE DELETE ON person_relationship FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER person_relationship_no_truncate
    BEFORE TRUNCATE ON person_relationship FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

-- A parentage qualifier is present exactly for parentage types. The category of a type never changes (V0024).
CREATE FUNCTION person_relationship_rules() RETURNS trigger
LANGUAGE plpgsql AS $$
DECLARE
    parentage boolean;
BEGIN
    IF TG_OP = 'UPDATE' AND OLD.lifecycle = 'WITHDRAWN' THEN
        RAISE EXCEPTION 'Relationship % is withdrawn and no longer changes', OLD.relationship_id
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    SELECT t.category = 'PARENTAGE' INTO parentage FROM relationship_type t WHERE t.code = NEW.relationship_type;
    IF parentage IS DISTINCT FROM (NEW.parentage_qualifier IS NOT NULL) THEN
        RAISE EXCEPTION 'A parentage qualifier is recorded for parentage, and only for parentage'
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER person_relationship_rules
    BEFORE INSERT OR UPDATE ON person_relationship FOR EACH ROW EXECUTE FUNCTION person_relationship_rules();

-- Whether two Person records are the same individual (D4-09 A, D4-29; clarifications s.3). A decision about a pair,
-- without any effect on either Person. The pair has no order, so the lower UUID is stored first. Each step keeps its
-- own attribution and rationale, set once. REJECTED is final; proposing the pair again is a new row, with a rationale.
CREATE TABLE person_identity_proposal (
    proposal_id           uuid        PRIMARY KEY,
    person_low_id         uuid        NOT NULL REFERENCES person (person_id),
    person_high_id        uuid        NOT NULL REFERENCES person (person_id),
    state                 text        NOT NULL CHECK (state IN ('PROPOSED', 'RESOLVED', 'REJECTED')),
    proposed_at           timestamptz,
    proposed_by           uuid        REFERENCES app_user (user_id),
    proposal_rationale    text        CHECK (proposal_rationale IS NULL OR length(btrim(proposal_rationale)) BETWEEN 1 AND 4000),
    resolved_at           timestamptz,
    resolved_by           uuid        REFERENCES app_user (user_id),
    resolution_rationale  text        CHECK (resolution_rationale IS NULL OR length(btrim(resolution_rationale)) BETWEEN 1 AND 4000),
    closed_at             timestamptz,
    closed_by             uuid        REFERENCES app_user (user_id),
    closing_rationale     text        CHECK (closing_rationale IS NULL OR length(btrim(closing_rationale)) BETWEEN 1 AND 4000),
    restriction           text        NOT NULL DEFAULT 'NORMAL' CHECK (restriction IN ('NORMAL', 'RESTRICTED')),
    created_at            timestamptz NOT NULL,
    created_by            uuid        REFERENCES app_user (user_id),
    row_version           bigint      NOT NULL DEFAULT 1 CHECK (row_version >= 1),
    CONSTRAINT person_identity_pair_order CHECK (person_low_id < person_high_id),
    CONSTRAINT person_identity_state_attribution CHECK (
        (state = 'PROPOSED' AND proposed_at IS NOT NULL AND resolved_at IS NULL AND closed_at IS NULL)
        OR (state = 'RESOLVED' AND resolved_at IS NOT NULL AND closed_at IS NULL)
        OR (state = 'REJECTED' AND closed_at IS NOT NULL AND (proposed_at IS NOT NULL OR resolved_at IS NOT NULL))),
    CHECK (proposed_at IS NOT NULL OR (proposed_by IS NULL AND proposal_rationale IS NULL)),
    CHECK (resolved_at IS NOT NULL OR (resolved_by IS NULL AND resolution_rationale IS NULL)),
    CHECK (closed_at IS NOT NULL OR (closed_by IS NULL AND closing_rationale IS NULL))
);
CREATE UNIQUE INDEX person_identity_one_open_per_pair ON person_identity_proposal (person_low_id, person_high_id)
    WHERE state IN ('PROPOSED', 'RESOLVED');
CREATE INDEX person_identity_low ON person_identity_proposal (person_low_id, person_high_id);
CREATE INDEX person_identity_high ON person_identity_proposal (person_high_id);
CREATE TRIGGER person_identity_proposal_identity_immutable
    BEFORE UPDATE ON person_identity_proposal
    FOR EACH ROW EXECUTE FUNCTION reject_identity_change('proposal_id', 'person_low_id', 'person_high_id',
        'proposed_at', 'proposed_by', 'proposal_rationale', 'created_at', 'created_by');
CREATE TRIGGER person_identity_proposal_no_delete
    BEFORE DELETE ON person_identity_proposal FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER person_identity_proposal_no_truncate
    BEFORE TRUNCATE ON person_identity_proposal FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

CREATE FUNCTION person_identity_transition() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.state = 'REJECTED' THEN
            RAISE EXCEPTION 'An identity proposal begins as PROPOSED or RESOLVED'
                USING ERRCODE = 'integrity_constraint_violation';
        END IF;
        RETURN NEW;
    END IF;
    IF NEW.state <> OLD.state
            AND (OLD.state, NEW.state) NOT IN (('PROPOSED', 'RESOLVED'), ('PROPOSED', 'REJECTED'), ('RESOLVED', 'REJECTED')) THEN
        RAISE EXCEPTION 'An identity proposal cannot change from % to %', OLD.state, NEW.state
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    IF ROW(NEW.resolved_at, NEW.resolved_by, NEW.resolution_rationale)
            IS DISTINCT FROM ROW(OLD.resolved_at, OLD.resolved_by, OLD.resolution_rationale)
            AND NOT (OLD.state = 'PROPOSED' AND NEW.state = 'RESOLVED') THEN
        RAISE EXCEPTION 'The attribution of a resolution is set once, by resolving'
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    IF ROW(NEW.closed_at, NEW.closed_by, NEW.closing_rationale)
            IS DISTINCT FROM ROW(OLD.closed_at, OLD.closed_by, OLD.closing_rationale)
            AND NOT (OLD.state <> 'REJECTED' AND NEW.state = 'REJECTED') THEN
        RAISE EXCEPTION 'The attribution of a rejection is set once, by rejecting'
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER person_identity_transition
    BEFORE INSERT OR UPDATE ON person_identity_proposal FOR EACH ROW EXECUTE FUNCTION person_identity_transition();

-- D4-29. After the insert, so that a rejection committed while it waited for the pair is seen.
CREATE FUNCTION person_identity_reproposal_has_rationale() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF coalesce(NEW.proposal_rationale, NEW.resolution_rationale) IS NULL AND EXISTS (
            SELECT 1 FROM person_identity_proposal p
             WHERE p.person_low_id = NEW.person_low_id AND p.person_high_id = NEW.person_high_id AND p.state = 'REJECTED') THEN
        RAISE EXCEPTION 'This pair was rejected before; proposing it again needs a rationale'
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    RETURN NULL;
END;
$$;
CREATE TRIGGER person_identity_reproposal_has_rationale
    AFTER INSERT ON person_identity_proposal
    FOR EACH ROW EXECUTE FUNCTION person_identity_reproposal_has_rationale();
