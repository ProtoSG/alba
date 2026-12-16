package pe.edu.unmsm.tamizaje.report;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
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
 *
 * <ul>
 *   <li>Only students with a current, non-revoked consent are counted.</li>
 *   <li>The unit of every breakdown is the student, using each student's latest assessment (or latest
 *       contact request) in the period, so one person can never fill a cell alone.</li>
 *   <li>With fewer than {@code minCellSize} students the whole breakdown is withheld.</li>
 *   <li>A breakdown with any cell between 1 and {@code minCellSize - 1} is withheld whole (all its cells
 *       null): hiding single cells next to a visible total lets them be recovered by subtraction.</li>
 *   <li>Risk bands are derived from severity plus item 9, so they are also withheld when comparing both
 *       breakdowns would reveal a small number of item-9 cases.</li>
 * </ul>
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
            Map<String, Integer> riskBand,
            Map<String, Integer> predictions,
            Map<String, Integer> wellbeingContacts) {}

    static final ZoneId ZONE = ZoneId.of("America/Lima");

    private static final String CONSENTED = """
            EXISTS (SELECT 1 FROM consentimiento c
                    WHERE c.usuario_id = %s.usuario_id AND c.version = :version AND c.revoked_at IS NULL)
            """;

    /** Assessments in the period by consented students. */
    private static final String IN_PERIOD = "FROM evaluacion e WHERE e.created_at >= :from AND e.created_at < :to AND "
            + CONSENTED.formatted("e");

    /** The latest assessment in the period of each consented student. */
    private static final String LATEST = "WITH latest AS (SELECT DISTINCT ON (e.usuario_id) e.* " + IN_PERIOD
            + " ORDER BY e.usuario_id, e.created_at DESC) ";

    /** The latest contact request in the period of each consented student. */
    private static final String LATEST_CONTACT = "WITH latest AS (SELECT DISTINCT ON (w.usuario_id) w.* "
            + "FROM contacto_bienestar w WHERE w.created_at >= :from AND w.created_at < :to AND "
            + CONSENTED.formatted("w") + " ORDER BY w.usuario_id, w.created_at DESC) ";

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

        int students = count("SELECT count(DISTINCT e.usuario_id) " + IN_PERIOD, p);
        if (students < minCellSize) {
            return new Summary(from, to, minCellSize, true, null, null, null, null, null, null);
        }
        int assessments = count("SELECT count(*) " + IN_PERIOD, p);

        Map<String, Integer> severity = zeros(SeverityLevel.values());
        groups(LATEST + "SELECT severity_level AS k, count(*) AS n FROM latest GROUP BY severity_level", p, severity);

        Map<String, Integer> riskBand = zeros(RiskBand.values());
        groups(LATEST + "SELECT risk_band AS k, count(*) AS n FROM latest GROUP BY risk_band", p, riskBand);

        Map<String, Integer> predictions = new LinkedHashMap<>();
        for (String s : new String[] {"AVAILABLE", "UNAVAILABLE", "DISABLED", "NONE"}) predictions.put(s, 0);
        groups(LATEST + "SELECT coalesce(pr.status, 'NONE') AS k, count(*) AS n FROM latest l "
                + "LEFT JOIN prediccion pr ON pr.evaluacion_id = l.id GROUP BY 1", p, predictions);

        Map<String, Integer> contacts = new LinkedHashMap<>();
        contacts.put("PENDIENTE", 0);
        contacts.put("ATENDIDO", 0);
        groups(LATEST_CONTACT + "SELECT status AS k, count(*) AS n FROM latest GROUP BY status", p, contacts);
        int contactStudents = contacts.values().stream().mapToInt(Integer::intValue).sum();
        Map<String, Integer> wellbeing = new LinkedHashMap<>();
        wellbeing.put("total", contactStudents);
        wellbeing.putAll(contacts);

        boolean bandsLeakItem9 = revealsSmallDifference(
                severity.get("MINIMAL") + severity.get("MILD") - riskBand.get("LOW"),
                severity.get("MODERATE") - riskBand.get("MODERATE"));

        return new Summary(from, to, minCellSize, false, students, assessments,
                withhold(severity),
                bandsLeakItem9 ? nulls(riskBand) : withhold(riskBand),
                withhold(predictions),
                withhold(wellbeing));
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

    private boolean isSmall(int n) {
        return n > 0 && n < minCellSize;
    }

    private boolean revealsSmallDifference(int... differences) {
        for (int d : differences) if (isSmall(d)) return true;
        return false;
    }

    /** The breakdown as is, or every cell null when any cell is small. */
    private Map<String, Integer> withhold(Map<String, Integer> m) {
        return m.values().stream().anyMatch(this::isSmall) ? nulls(m) : m;
    }

    private static Map<String, Integer> nulls(Map<String, Integer> m) {
        Map<String, Integer> out = new LinkedHashMap<>();
        m.keySet().forEach(k -> out.put(k, null));
        return out;
    }
}
