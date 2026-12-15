package pe.edu.unmsm.tamizaje.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Regression probes from the independent verification of the backend unit. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Testcontainers
class ConsentGuardRegressionTest {
    @Container
    static final PostgreSQLContainer<?> DB = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", DB::getJdbcUrl);
        r.add("spring.datasource.username", DB::getUsername);
        r.add("spring.datasource.password", DB::getPassword);
        r.add("app.ml.url", () -> "http://127.0.0.1:1");
    }

    private static final String ANSWERS = "{\"answers\":[1,0,1,0,1,0,1,0,0]}";
    private static final String PROFILE = "{\"sex\":\"FEMALE\",\"age\":21,\"semester\":5,\"healthSciences\":true,"
            + "\"livesWith\":\"FAMILY\",\"works\":false,\"incomeReduction\":true,\"perceivedSes\":3,"
            + "\"pss4Items\":[1,1,3,2],\"sleepHours\":6.5,\"sleepQuality\":2,\"mspssItems\":[5,6,4]}";
    private static final String CONTACT = "{\"channel\":\"EMAIL\",\"contactValue\":\"x@example.com\",\"shareLatestResult\":false}";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    private String register() throws Exception {
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"u" + UUID.randomUUID() + "@example.com\",\"password\":\"password123\"}"))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(body).get("token").asText();
    }

    private MockHttpServletResponse call(String token, HttpMethod method, String rawUri, String body) throws Exception {
        return mvc.perform(request(method, URI.create(rawUri)).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse();
    }

    private int count(String table, String token) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void percentEncodedPathsCannotSkipTheConsentGuard() throws Exception {
        String token = register();
        int assessments = count("evaluacion", token);
        int profiles = count("perfil_estudiante", token);
        int contacts = count("contacto_bienestar", token);

        String[][] cases = {
                {"POST", "/api/%61ssessments", ANSWERS},
                {"PUT", "/api/pr%6Ffile", PROFILE},
                {"POST", "/api/wellbeing-%63ontacts", CONTACT},
        };
        for (String[] c : cases) {
            MockHttpServletResponse r = call(token, HttpMethod.valueOf(c[0]), c[1], c[2]);
            assertEquals(403, r.getStatus(), c[0] + " " + c[1] + " -> " + r.getContentAsString());
            assertEquals("CONSENTIMIENTO_REQUERIDO", json.readTree(r.getContentAsString()).get("code").asText());
        }
        assertEquals(assessments, count("evaluacion", token));
        assertEquals(profiles, count("perfil_estudiante", token));
        assertEquals(contacts, count("contacto_bienestar", token));
    }

    @Test
    void nonIntegerAnswersAreRejected() throws Exception {
        String token = register();
        call(token, HttpMethod.POST, "/api/consent", "{\"version\":\"1.0\"}");
        int before = count("evaluacion", token);

        for (String body : new String[] {
                "{\"answers\":[3.9,0,0,0,0,0,0,0,0]}",
                "{\"answers\":[0,0,0,0,0,0,0,0,\"2\"]}"}) {
            MockHttpServletResponse r = call(token, HttpMethod.POST, "/api/assessments", body);
            assertEquals(400, r.getStatus(), body + " -> " + r.getContentAsString());
        }
        assertEquals(before, count("evaluacion", token));
    }
}
