package org.genealogyarchive.data.ownership;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Gate C increment C13: the adopted allocation (OD-6) is the owner's text, and covers every statement that the product's own
 * code contains, except those of the administrative role. The integration tests execute them; this shows that none is left out.
 */
class AdoptedGrantsTest {

    /** What only offline maintenance does: an archive is created there, and the installation state is changed there. */
    private static final Set<String> ADMINISTRATIVE = Set.of("INSERT archive_instance", "LOCK archive_instance", "UPDATE installation_state",
            "SELECT maintenance_receipt", "INSERT maintenance_receipt", "LOCK installation_state");
    /**
     * What the People statements of Phase 4 WP2 (V0026) would need beyond the adopted allocation. A proposal for the owner's
     * later decision (docs/PHASE-4-WP2-LOCKS-AND-PRIVILEGES.md): nothing here is adopted. Statements that name their table only when
     * they run are not seen here (row locks of People, person_name_type); PeoplePrivilegesIT executes all of them.
     */
    private static final Set<String> PROPOSED_FOR_WP2 = Set.of(
            "SELECT person", "INSERT person", "UPDATE person",
            "SELECT person_name", "INSERT person_name", "UPDATE person_name",
            "SELECT person_relationship", "INSERT person_relationship", "UPDATE person_relationship",
            "SELECT person_identity_proposal", "INSERT person_identity_proposal", "UPDATE person_identity_proposal",
            "UPDATE historical_date", "INSERT relationship_type", "UPDATE relationship_type");
    /** The same for the Places statements of WP3 (V0027; docs/PHASE-4-WP3-LOCKS-AND-PRIVILEGES.md, PlacesPrivilegesIT). */
    private static final Set<String> PROPOSED_FOR_WP3 = Set.of(
            "SELECT place", "INSERT place", "UPDATE place",
            "SELECT place_name", "INSERT place_name", "UPDATE place_name",
            "SELECT jurisdiction_link", "INSERT jurisdiction_link", "UPDATE jurisdiction_link",
            "INSERT place_type", "UPDATE place_type");
    private static final Pattern VERB = Pattern.compile("\\b(INSERT INTO|UPDATE|DELETE FROM|FROM|JOIN|LOCK TABLE|TRUNCATE) gas\\.([a-z_]+)");
    private static final Pattern ROW_LOCK = Pattern.compile("\\bFROM gas\\.([a-z_]+)[^;]{0,400}?\\bFOR (?:NO KEY UPDATE|UPDATE|SHARE|KEY SHARE)\\b", Pattern.DOTALL);

    @Test
    void theAllocationIsTheAdoptedOne() throws IOException {
        String decisions = Files.readString(Path.of("docs/PHASE-4-DECISIONS.md"));
        String adopted = decisions.substring(decisions.indexOf("OD-6 exact privilege allocation"));
        Map<String, String> all = new java.util.TreeMap<>();
        Pattern grant = Pattern.compile("GRANT ((?:SELECT|INSERT|UPDATE|DELETE)(?:, (?:SELECT|INSERT|UPDATE|DELETE))*)\\s+ON\\s+([a-z_,\\s]+?)\\s+TO <runtime>");
        for (MatchResult m : grant.matcher(adopted).results().toList()) {
            for (String table : m.group(2).split("[,\\s]+")) {
                assertThat(all.put(table, m.group(1))).as(table).isNull();
            }
        }
        assertThat(adopted).contains("GRANT SELECT, UPDATE (archive_name, ingestion_volume_id, row_version) ON archive_instance TO <runtime>");
        assertThat(all.put("archive_instance", "SELECT")).isNull();
        assertThat(AdoptedGrants.TABLES).isEqualTo(all).hasSize(42);
    }

    @Test
    void everyStatementOfTheProductIsCoveredOrAdministrative() throws IOException {
        Set<String> needed = new TreeSet<>();
        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                // Joins text that is split over several literals.
                String text = Files.readString(f).replaceAll("\"\\s*\\+\\s*\"", "");
                VERB.matcher(text).results().forEach(m -> needed.add(switch (m.group(1)) {
                    case "INSERT INTO" -> "INSERT";
                    case "DELETE FROM" -> "DELETE";
                    case "FROM", "JOIN" -> "SELECT";
                    case "LOCK TABLE" -> "LOCK";
                    default -> m.group(1);
                } + " " + m.group(2)));
                ROW_LOCK.matcher(text).results().forEach(m -> needed.add("LOCK " + m.group(1)));
            }
        }
        assertThat(needed).as("positive control").contains("INSERT file_operation", "UPDATE file_operation", "DELETE record_file", "LOCK file_operation")
                .hasSizeGreaterThan(100);
        List<String> missing = new ArrayList<>();
        for (String n : needed) {
            String[] part = n.split(" ");
            String granted = AdoptedGrants.TABLES.getOrDefault(part[1], "");
            boolean covered = switch (part[0]) {
                // Locking rows needs UPDATE on some column; for the archive that is one of the three granted ones.
                case "LOCK" -> granted.contains("UPDATE") || part[1].equals("archive_instance");
                case "UPDATE" -> granted.contains("UPDATE") || part[1].equals("archive_instance");
                default -> granted.contains(part[0]);
            };
            if (!covered && !ADMINISTRATIVE.contains(n)) {
                missing.add(n);
            }
        }
        assertThat(missing).as("exactly the proposals for WP2 and WP3, which the adopted allocation does not contain")
                .containsExactlyInAnyOrderElementsOf(Stream.concat(PROPOSED_FOR_WP2.stream(), PROPOSED_FOR_WP3.stream()).toList());
        assertThat(AdoptedGrants.TABLES).doesNotContainKeys("person", "person_name", "person_relationship", "person_identity_proposal",
                "place", "place_name", "jurisdiction_link");
    }
}
