package pe.edu.unmsm.tamizaje.report;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import pe.edu.unmsm.tamizaje.assessment.RiskBand;
import pe.edu.unmsm.tamizaje.assessment.SeverityLevel;

/**
 * Builds the RF14 summary from counts only: no emails, ids, answers or profile values leave this class.
 * Only students with a current, non-revoked consent are counted. Any count between 1 and
 * {@code minCellSize - 1} is returned as null (primary suppression). When a breakdown hides exactly one
 * cell, its smallest other positive cell is hidden too, so the hidden one cannot be recovered from the
 * total by subtraction (secondary suppression). When fewer than {@code minCellSize} students fall in the
 * period the whole breakdown is withheld.
 */
@Service
public class ReportService {
    public record Summary(
            LocalDate from,
            LocalDate to,
            int minCellSize,
            boolean suppressed,
            Integer students,
            Integer assessments,
            Map<String, Integer> severity,
            Integer highRisk,
            Map<String, Integer> riskBand,
            Map<String, Integer> predictions,
            Map<String, Integer> wellbeingContacts) {}

    static final ZoneId ZONE = ZoneId.of("America/Lima");

    /** Assessments in the period by students whose latest consent is current and not revoked. */
    private static final String SCOPE = """
            FROM evaluacion e
            WHERE e.created_at >= :from AND e.created_at < :to
              AND EXISTS (SELECT 1 FROM consentimiento c
                          WHERE c.usuario_id = e.usuario_id AND c.version = :version AND c.revoked_at IS NULL)
            """;

    private final NamedParameterJdbcTemplate jdbc;
    private final int minCellSize;
    private final String consentVersion;

    public ReportService(NamedParameterJdbcTemplate jdbc,
                         @Value("${app.reports.min-cell-size:5}") int minCellSize,
                         @Value("${app.consent.current-version}") String consentVersion) {
        if (minCellSize < 2) throw new IllegalStateException("app.reports.min-cell-size must be at least 2");
        this.jdbc = jdbc;
        this.minCellSize = minCellSize;
        this.consentVersion = consentVersion;
    }

    public Summary summary(LocalDate from, LocalDate to) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("from", from == null ? OffsetDateTime.parse("1970-01-01T00:00:00Z")
                        : from.atStartOfDay(ZONE).toOffsetDateTime())
                .addValue("to", to == null ? OffsetDateTime.parse("9999-01-01T00:00:00Z")
                        : to.plusDays(1).atStartOfDay(ZONE).toOffsetDateTime())
                .addValue("version", consentVersion);

        int students = count("SELECT count(DISTINCT e.usuario_id) " + SCOPE, p);
        if (students < minCellSize) {
            return new Summary(from, to, minCellSize, true, null, null, null, null, null, null, null);
        }
        int assessments = count("SELECT count(*) " + SCOPE, p);

        Map<String, Integer> severity = zeros(SeverityLevel.values());
        groups("SELECT e.severity_level AS k, count(*) AS n " + SCOPE + " GROUP BY e.severity_level", p, severity);

        Map<String, Integer> riskBand = zeros(RiskBand.values());
        groups("SELECT e.risk_band AS k, count(*) AS n " + SCOPE + " GROUP BY e.risk_band", p, riskBand);

        Map<String, Integer> predictions = new LinkedHashMap<>();
        for (String s : new String[] {"AVAILABLE", "UNAVAILABLE", "DISABLED"}) predictions.put(s, 0);
        groups("SELECT pr.status AS k, count(*) AS n FROM prediccion pr JOIN evaluacion e ON e.id = pr.evaluacion_id "
                + SCOPE.replaceFirst("FROM evaluacion e", "") + " GROUP BY pr.status", p, predictions);

        Map<String, Integer> contacts = new LinkedHashMap<>();
        contacts.put("PENDIENTE", 0);
        contacts.put("ATENDIDO", 0);
        String contactScope = """
                FROM contacto_bienestar w
                WHERE w.created_at >= :from AND w.created_at < :to
                  AND EXISTS (SELECT 1 FROM consentimiento c
                              WHERE c.usuario_id = w.usuario_id AND c.version = :version AND c.revoked_at IS NULL)
                """;
        groups("SELECT w.status AS k, count(*) AS n " + contactScope + " GROUP BY w.status", p, contacts);
        Map<String, Integer> wellbeing = new LinkedHashMap<>();
        wellbeing.put("total", cell(count("SELECT count(*) " + contactScope, p)));
        wellbeing.putAll(suppress(contacts));

        return new Summary(from, to, minCellSize, false, students, assessments,
                suppress(severity),
                cell(count("SELECT count(*) " + SCOPE + " AND e.high_risk", p)),
                suppress(riskBand), suppress(predictions), wellbeing);
    }

    private int count(String sql, MapSqlParameterSource p) {
        Integer n = jdbc.queryForObject(sql, p, Integer.class);
        return n == null ? 0 : n;
    }

    private void groups(String sql, MapSqlParameterSource p, Map<String, Integer> into) {
        jdbc.query(sql, p, rs -> { into.put(rs.getString("k"), rs.getInt("n")); });
    }

    private static Map<String, Integer> zeros(Enum<?>[] keys) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (Enum<?> k : keys) m.put(k.name(), 0);
        return m;
    }

    private Map<String, Integer> suppress(Map<String, Integer> m) {
        Map<String, Integer> out = new LinkedHashMap<>();
        m.forEach((k, v) -> out.put(k, cell(v)));
        if (out.values().stream().filter(v -> v == null).count() == 1) {
            out.entrySet().stream()
                    .filter(e -> e.getValue() != null && e.getValue() > 0)
                    .min(Map.Entry.comparingByValue())
                    .ifPresent(e -> e.setValue(null));
        }
        return out;
    }

    /** Zero stays visible; 1..minCellSize-1 becomes null. */
    private Integer cell(int n) {
        return n > 0 && n < minCellSize ? null : n;
    }
}
