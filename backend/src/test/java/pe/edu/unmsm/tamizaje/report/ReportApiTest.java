package pe.edu.unmsm.tamizaje.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** RF14: aggregate, anonymous reports for Bienestar, guarded by a shared report token. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ReportApiTest {
    @Container
    static final PostgreSQLContainer<?> DB = new PostgreSQLContainer<>("postgres:16-alpine");

    private static final String REPORT_TOKEN = "report-token-for-tests-0123456789";

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", DB::getJdbcUrl);
        r.add("spring.datasource.username", DB::getUsername);
        r.add("spring.datasource.password", DB::getPassword);
        r.add("app.ml.url", () -> "http://127.0.0.1:1");
        r.add("app.reports.token", () -> REPORT_TOKEN);
    }

    /** Score 2: MINIMAL, no item 9. */
    private static final String MINIMAL = "{\"answers\":[1,1,0,0,0,0,0,0,0]}";
    /** Score 6: MILD, no item 9. */
    private static final String MILD = "{\"answers\":[1,1,1,1,1,1,0,0,0]}";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private String consentedStudent() throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"r" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}"))
                .andReturn().getResponse().getContentAsString();
        String token = json.readTree(body).get("token").asText();
        mvc.perform(post("/api/consent").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"version\":\"1.0\"}"));
        return token;
    }

    private void assess(String token, String answers) throws Exception {
        int status = mvc.perform(post("/api/assessments").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(answers)).andReturn().getResponse().getStatus();
        assertEquals(201, status);
    }

    private MockHttpServletResponse summary(String reportToken) throws Exception {
        var req = get("/api/reports/summary");
        if (reportToken != null) req = req.header("X-Report-Token", reportToken);
        return mvc.perform(req).andReturn().getResponse();
    }

    private JsonNode okSummary() throws Exception {
        MockHttpServletResponse res = summary(REPORT_TOKEN);
        assertEquals(200, res.getStatus(), res.getContentAsString());
        return json.readTree(res.getContentAsString());
    }

    @Test
    void reportRequiresTheReportToken() throws Exception {
        assertEquals(403, summary(null).getStatus());
        MockHttpServletResponse wrong = summary("wrong-token");
        assertEquals(403, wrong.getStatus());
        assertEquals("ACCESO_DENEGADO", json.readTree(wrong.getContentAsString()).get("code").asText());

        // A student session is not enough: the report is for Bienestar only.
        String student = consentedStudent();
        int status = mvc.perform(get("/api/reports/summary").header("Authorization", "Bearer " + student))
                .andReturn().getResponse().getStatus();
        assertEquals(403, status);
    }

    @Test
    void summaryAggregatesConsentedStudentsAndSuppressesSmallCells() throws Exception {
        // Below the minimum cell size the whole breakdown is withheld.
        int before = okSummary().get("students").isNull() ? 0 : okSummary().get("students").asInt();
        assertEquals(0, before, "this test needs an empty report to start");
        for (int i = 0; i < 4; i++) assess(consentedStudent(), MINIMAL);
        JsonNode small = okSummary();
        assertTrue(small.get("suppressed").asBoolean());
        assertTrue(small.get("students").isNull());
        assertTrue(small.get("severity").isNull());

        // Five MINIMAL students and one MILD student who assessed five times: the unit is the student,
        // so the MILD cell is one person even though it holds five assessments.
        assess(consentedStudent(), MINIMAL);
        String mild = consentedStudent();
        for (int i = 0; i < 5; i++) assess(mild, MILD);
        // A student who revoked consent no longer counts.
        String revoked = consentedStudent();
        assess(revoked, MILD);
        mvc.perform(delete("/api/consent").header("Authorization", "Bearer " + revoked));

        JsonNode r = okSummary();
        assertFalse(r.get("suppressed").asBoolean());
        assertEquals(5, r.get("minCellSize").asInt());
        assertEquals(6, r.get("students").asInt());
        assertEquals(10, r.get("assessments").asInt());
        // MILD is a cell of one student: the whole severity breakdown is withheld, zeros included,
        // so the hidden cell cannot be recovered from the total by subtraction.
        r.get("severity").forEach(v -> assertTrue(v.isNull(), "severity must be withheld: " + r.get("severity")));
        assertEquals(6, r.get("riskBand").get("LOW").asInt());
        assertEquals(0, r.get("riskBand").get("HIGH").asInt());
        int predicted = 0;
        for (JsonNode v : r.get("predictions")) predicted += v.asInt();
        assertEquals(6, predicted, "one latest assessment per student: " + r.get("predictions"));
        assertEquals(0, r.get("wellbeingContacts").get("total").asInt());

        // Contacts also count students: the MILD student asking twice is one student.
        String contact = "{\"channel\":\"EMAIL\",\"contactValue\":\"x@example.com\",\"shareLatestResult\":false}";
        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/wellbeing-contacts").header("Authorization", "Bearer " + mild)
                    .contentType(MediaType.APPLICATION_JSON).content(contact));
        }
        JsonNode one = okSummary().get("wellbeingContacts");
        one.forEach(v -> assertTrue(v.isNull(), "one requesting student must be withheld: " + one));
        for (int i = 0; i < 4; i++) {
            String s2 = consentedStudent();
            assess(s2, MINIMAL);
            mvc.perform(post("/api/wellbeing-contacts").header("Authorization", "Bearer " + s2)
                    .contentType(MediaType.APPLICATION_JSON).content(contact));
        }
        JsonNode five = okSummary().get("wellbeingContacts");
        assertEquals(5, five.get("total").asInt());
        assertEquals(5, five.get("PENDIENTE").asInt());
        assertEquals(0, five.get("ATENDIDO").asInt());

        String raw = r.toString();
        assertFalse(raw.contains("@example.com"), "the report must not expose emails");
        assertFalse(raw.matches("(?s).*[0-9a-f]{8}-[0-9a-f]{4}-.*"), "the report must not expose ids");
    }

    @Test
    void periodFilterOutsideTheDataReturnsAnEmptySuppressedReport() throws Exception {
        MockHttpServletResponse res = mvc.perform(get("/api/reports/summary")
                .param("from", "2000-01-01").param("to", "2000-01-31")
                .header("X-Report-Token", REPORT_TOKEN)).andReturn().getResponse();
        assertEquals(200, res.getStatus());
        JsonNode r = json.readTree(res.getContentAsString());
        assertEquals("2000-01-01", r.get("from").asText());
        assertEquals("2000-01-31", r.get("to").asText());
        assertTrue(r.get("suppressed").asBoolean());

        MockHttpServletResponse bad = mvc.perform(get("/api/reports/summary")
                .param("from", "2000-02-01").param("to", "2000-01-01")
                .header("X-Report-Token", REPORT_TOKEN)).andReturn().getResponse();
        assertEquals(400, bad.getStatus());
    }
}
