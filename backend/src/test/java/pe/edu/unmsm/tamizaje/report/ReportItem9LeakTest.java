package pe.edu.unmsm.tamizaje.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** RF14: risk bands must not reveal a small number of item-9 cases when compared with severity. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ReportItem9LeakTest {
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

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;

    private void student(String answers, int times) throws Exception {
        for (int t = 0; t < times; t++) {
            String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"i" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}"))
                    .andReturn().getResponse().getContentAsString();
            String token = json.readTree(body).get("token").asText();
            mvc.perform(post("/api/consent").header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON).content("{\"version\":\"1.0\"}"));
            int status = mvc.perform(post("/api/assessments").header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON).content(answers)).andReturn().getResponse().getStatus();
            assertEquals(201, status);
        }
    }

    @Test
    void bandsAreWithheldWhenTheyWouldRevealFewItem9Cases() throws Exception {
        student("{\"answers\":[0,0,0,0,0,0,0,0,0]}", 5);   // MINIMAL, LOW
        student("{\"answers\":[1,1,1,1,1,1,0,0,0]}", 5);   // MILD, LOW
        student("{\"answers\":[1,1,1,1,1,0,0,0,1]}", 1);   // MILD with item 9: HIGH
        student("{\"answers\":[3,3,3,3,3,3,2,0,0]}", 5);   // SEVERE: HIGH

        JsonNode r = json.readTree(mvc.perform(get("/api/reports/summary").header("X-Report-Token", REPORT_TOKEN))
                .andReturn().getResponse().getContentAsString());
        // Severity alone is safe: MINIMAL 5, MILD 6, SEVERE 5.
        assertEquals(5, r.get("severity").get("MINIMAL").asInt());
        assertEquals(6, r.get("severity").get("MILD").asInt());
        assertEquals(5, r.get("severity").get("SEVERE").asInt());
        // Bands would show LOW 10 and HIGH 6: MINIMAL + MILD - LOW = 1 student with item 9.
        r.get("riskBand").forEach(v -> assertTrue(v.isNull(), "bands must be withheld: " + r.get("riskBand")));
    }
}
