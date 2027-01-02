-- V0027 - Phase 4 WP3: Places, Place Names and jurisdiction links (BUILD-SPEC s.11, s.13; ADR-0012 s.4; clarifications
-- s.1; decisions D4-02, D4-03, D4-10, D4-16, D4-18 to D4-21, D4-30, U-1, U-2).
--
-- Additive only: no accepted table or row is changed, and no Place, Name or link is created from existing text
-- (UP-006): source.jurisdiction_text stays as written and unlinked (D4-19). Nothing here is ever deleted, and nothing is
-- derived: no row of one table creates a row of another. The vocabularies place_type and place_name_type are in V0024.
--
-- Not here: a formation or boundary-change table (D4-30, Phase 6), Property or Structure (L-004), a restriction (Places are
-- unrestricted, D4-16), and the Mention reference of a Name's provenance (WP4, with the mention table).

CREATE SEQUENCE friendly_id_seq_place NO CYCLE;
INSERT INTO friendly_id_series (object_type, prefix, min_digits, sequence_name) VALUES
    ('place', 'PL', 5, 'friendly_id_seq_place');

-- A Place needs nothing beyond its identity (A-003), which comes from none of the values here. A jurisdictional Place is the
-- administrative unit, not a fixed area (C-9). Coordinates are what a researcher entered, with the digits that were entered.
CREATE TABLE place (
    place_id             uuid        PRIMARY KEY,
    friendly_number      bigint      NOT NULL UNIQUE CHECK (friendly_number >= 1),
    display_name_id      uuid,
    place_type           text        REFERENCES place_type (code),
    approximate_location text        CHECK (approximate_location IS NULL OR length(btrim(approximate_location)) BETWEEN 1 AND 1000),
    latitude             numeric     CHECK (latitude BETWEEN -90 AND 90),
    longitude            numeric     CHECK (longitude BETWEEN -180 AND 180),
    precision_note       text        CHECK (precision_note IS NULL OR length(btrim(precision_note)) BETWEEN 1 AND 500),
    note                 text        CHECK (note IS NULL OR length(btrim(note)) BETWEEN 1 AND 8000),
    lifecycle            text        NOT NULL DEFAULT 'ACTIVE' CHECK (lifecycle IN ('ACTIVE', 'DELETED')),
    deleted_at           timestamptz,
    deleted_by           uuid        REFERENCES app_user (user_id),
    created_at           timestamptz NOT NULL,
    created_by           uuid        REFERENCES app_user (user_id),
    row_version          bigint      NOT NULL DEFAULT 1 CHECK (row_version >= 1),
    CONSTRAINT place_coordinates_together CHECK ((latitude IS NULL) = (longitude IS NULL)),
    CONSTRAINT place_precision_of_coordinates CHECK (precision_note IS NULL OR latitude IS NOT NULL),
    CHECK ((lifecycle = 'DELETED') = (deleted_at IS NOT NULL)),
    CHECK (deleted_by IS NULL OR deleted_at IS NOT NULL)
);
CREATE TRIGGER place_identity_immutable
    BEFORE UPDATE ON place
    FOR EACH ROW EXECUTE FUNCTION reject_identity_change('place_id', 'friendly_number', 'created_at', 'created_by');
CREATE TRIGGER place_no_delete BEFORE DELETE ON place FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER place_no_truncate BEFORE TRUNCATE ON place FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

-- Names (s.13; L-001), by the rules of person_name: the Name as written is the authority and several coexist (A-010).
CREATE TABLE place_name (
    place_name_id       uuid        PRIMARY KEY,
    place_id            uuid        NOT NULL REFERENCES place (place_id),
    name_as_written     text        NOT NULL CHECK (length(btrim(name_as_written)) BETWEEN 1 AND 500),
    name_type           text        REFERENCES place_name_type (code),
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
    UNIQUE (place_name_id, place_id),
    CHECK (valid_from_date_id <> valid_to_date_id),
    CHECK ((lifecycle = 'DELETED') = (deleted_at IS NOT NULL)),
    CHECK (deleted_by IS NULL OR deleted_at IS NOT NULL)
);
CREATE INDEX place_name_place ON place_name (place_id, sequence_number);
CREATE INDEX place_name_record ON place_name (record_id);
CREATE INDEX place_name_citation ON place_name (citation_id);
CREATE TRIGGER place_name_identity_immutable
    BEFORE UPDATE ON place_name
    FOR EACH ROW EXECUTE FUNCTION reject_identity_change('place_name_id', 'place_id', 'created_at', 'created_by');
CREATE TRIGGER place_name_no_delete BEFORE DELETE ON place_name FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER place_name_no_truncate BEFORE TRUNCATE ON place_name FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

-- The preferred Name is a pointer to one of the Place's own Names.
ALTER TABLE place ADD CONSTRAINT place_display_name_is_own
    FOREIGN KEY (display_name_id, place_id) REFERENCES place_name (place_name_id, place_id);

-- place_id lies within jurisdiction_place_id, in one respect (kind), on some basis, for a time (L-002, D4-18). A change of
-- county is another link. Overlapping, disputed and contradictory links coexist (A-010), and a cycle is shown to the
-- researcher, not prevented here. Which two Places are linked is fixed: a mistaken link is withdrawn, which is final.
CREATE TABLE jurisdiction_link (
    jurisdiction_link_id  uuid        PRIMARY KEY,
    place_id              uuid        NOT NULL REFERENCES place (place_id),
    jurisdiction_place_id uuid        NOT NULL REFERENCES place (place_id),
    jurisdiction_kind     text        NOT NULL
                          CHECK (jurisdiction_kind IN ('CIVIL', 'ECCLESIASTICAL', 'JUDICIAL', 'MILITARY', 'OTHER')),
    basis                 text        NOT NULL DEFAULT 'UNKNOWN'
                          CHECK (basis IN ('RECOGNISED', 'CLAIMED', 'DISPUTED', 'UNKNOWN')),
    valid_from_date_id    uuid        UNIQUE REFERENCES historical_date (historical_date_id),
    valid_to_date_id      uuid        UNIQUE REFERENCES historical_date (historical_date_id),
    record_id             uuid        REFERENCES archival_record (record_id),
    citation_id           uuid        REFERENCES citation (citation_id),
    note                  text        CHECK (note IS NULL OR length(btrim(note)) BETWEEN 1 AND 2000),
    lifecycle             text        NOT NULL DEFAULT 'ACTIVE' CHECK (lifecycle IN ('ACTIVE', 'WITHDRAWN')),
    withdrawn_at          timestamptz,
    withdrawn_by          uuid        REFERENCES app_user (user_id),
    created_at            timestamptz NOT NULL,
    created_by            uuid        REFERENCES app_user (user_id),
    row_version           bigint      NOT NULL DEFAULT 1 CHECK (row_version >= 1),
    CONSTRAINT jurisdiction_link_not_to_self CHECK (place_id <> jurisdiction_place_id),
    CHECK (valid_from_date_id <> valid_to_date_id),
    CHECK ((lifecycle = 'WITHDRAWN') = (withdrawn_at IS NOT NULL)),
    CHECK (withdrawn_by IS NULL OR withdrawn_at IS NOT NULL)
);
CREATE INDEX jurisdiction_link_place ON jurisdiction_link (place_id);
CREATE INDEX jurisdiction_link_jurisdiction ON jurisdiction_link (jurisdiction_place_id);
CREATE INDEX jurisdiction_link_record ON jurisdiction_link (record_id);
CREATE INDEX jurisdiction_link_citation ON jurisdiction_link (citation_id);
CREATE TRIGGER jurisdiction_link_identity_immutable
    BEFORE UPDATE ON jurisdiction_link
    FOR EACH ROW EXECUTE FUNCTION reject_identity_change('jurisdiction_link_id', 'place_id', 'jurisdiction_place_id',
                                                         'created_at', 'created_by');
CREATE TRIGGER jurisdiction_link_no_delete
    BEFORE DELETE ON jurisdiction_link FOR EACH ROW EXECUTE FUNCTION reject_removal();
CREATE TRIGGER jurisdiction_link_no_truncate
    BEFORE TRUNCATE ON jurisdiction_link FOR EACH STATEMENT EXECUTE FUNCTION reject_removal();

CREATE FUNCTION jurisdiction_link_withdrawn_is_final() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF OLD.lifecycle = 'WITHDRAWN' THEN
        RAISE EXCEPTION 'Jurisdiction link % is withdrawn and no longer changes', OLD.jurisdiction_link_id
            USING ERRCODE = 'integrity_constraint_violation';
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER jurisdiction_link_withdrawn_is_final
    BEFORE UPDATE ON jurisdiction_link FOR EACH ROW EXECUTE FUNCTION jurisdiction_link_withdrawn_is_final();
