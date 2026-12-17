package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Replaces the global unique constraint on incidents.incident_key with a
 * tenant-scoped unique constraint (organization_id, incident_key) and adds an
 * atomic per-organization incident sequence counter.
 */
public class V2__TenantScopedIncidentKey extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection conn = context.getConnection();

        List<String> constraintsToDrop = findIncidentKeyUniqueConstraints(conn);
        try (Statement stmt = conn.createStatement()) {
            for (String constraintName : constraintsToDrop) {
                stmt.execute("ALTER TABLE incidents DROP CONSTRAINT " + quoteIdentifier(constraintName));
            }
            stmt.execute("ALTER TABLE incidents ADD CONSTRAINT uk_incidents_org_key UNIQUE (organization_id, incident_key)");
            stmt.execute("ALTER TABLE organizations ADD COLUMN next_incident_seq BIGINT NOT NULL DEFAULT 101");
        }

        Map<UUID, Long> maxSeqByOrg = new HashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT organization_id, incident_key FROM incidents")) {
            while (rs.next()) {
                UUID orgId = UUID.fromString(rs.getString("organization_id"));
                String key = rs.getString("incident_key");
                long parsed = parseIncidentNumber(key);
                maxSeqByOrg.merge(orgId, parsed, Math::max);
            }
        }

        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE organizations SET next_incident_seq = ? WHERE id = ?")) {
            for (Map.Entry<UUID, Long> entry : maxSeqByOrg.entrySet()) {
                long nextSeq = Math.max(101L, entry.getValue() + 1L);
                ps.setLong(1, nextSeq);
                ps.setObject(2, entry.getKey());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private List<String> findIncidentKeyUniqueConstraints(Connection conn) throws Exception {
        String sql = """
                SELECT tc.constraint_name
                FROM information_schema.table_constraints tc
                JOIN information_schema.constraint_column_usage ccu
                  ON tc.constraint_name = ccu.constraint_name
                 AND tc.table_schema = ccu.table_schema
                WHERE LOWER(tc.table_name) = 'incidents'
                  AND UPPER(tc.constraint_type) = 'UNIQUE'
                GROUP BY tc.constraint_name
                HAVING COUNT(*) = 1 AND MAX(LOWER(ccu.column_name)) = 'incident_key'
                """;
        List<String> names = new ArrayList<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                names.add(rs.getString(1));
            }
        }
        return names;
    }

    private long parseIncidentNumber(String key) {
        if (key != null && key.startsWith("INC-")) {
            try {
                return Long.parseLong(key.substring(4));
            } catch (NumberFormatException ignored) {
                return 100L;
            }
        }
        return 100L;
    }

    private String quoteIdentifier(String identifier) {
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}
