package org.genealogyarchive.testsupport;

import org.springframework.jdbc.core.simple.JdbcClient;

import javax.sql.DataSource;

/**
 * Test-only negative control for GAS-P4-004: the numbering of copies as accepted in Phase 2, which the product no longer contains. In this
 * throwaway database a new plan gets the number after the highest <em>stored</em> generation of its content (and after its own earlier plan),
 * whatever other operations have planned.
 */
public final class FormerGenerationRule {

    private FormerGenerationRule() {
    }

    /** For every plan from now on. */
    public static void install(DataSource ds) {
        JdbcClient sql = JdbcClient.create(ds);
        sql.sql("""
                CREATE FUNCTION gas.test_former_generation_rule() RETURNS trigger LANGUAGE plpgsql AS $$
                DECLARE
                    former integer;
                BEGIN
                    SELECT greatest(coalesce(max(g.generation), 0), coalesce(OLD.target_generation, 0)) + 1 INTO former
                      FROM gas.file_content_generation g WHERE g.content_id = NEW.content_id;
                    NEW.target_path := regexp_replace(NEW.target_path, '\\.g[0-9]+$', '') || '.g' || former;
                    NEW.target_generation := former;
                    RETURN NEW;
                END $$""").update();
        sql.sql("""
                CREATE TRIGGER test_former_generation_rule BEFORE UPDATE OF target_generation ON gas.file_operation FOR EACH ROW
                    WHEN (NEW.target_generation IS DISTINCT FROM OLD.target_generation AND NEW.target_generation > 1)
                    EXECUTE FUNCTION gas.test_former_generation_rule()""").update();
    }
}
