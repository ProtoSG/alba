package pe.edu.unmsm.tamizaje.api;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import pe.edu.unmsm.tamizaje.auth.JwtService;

@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability
@ActiveProfiles("test")
@Testcontainers
class ApiFlowTest {
    @Container
    static final PostgreSQLContainer<?> DB = new PostgreSQLContainer<>("postgres:16-alpine");

    /** A port nobody listens on: the ML service is "down" unless a test starts a stub there. */
    static final int ML_PORT = freePort();

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", DB::getJdbcUrl);
        r.add("spring.datasource.username", DB::getUsername);
        r.add("spring.datasource.password", DB::getPassword);
        r.add("app.ml.url", () -> "http://127.0.0.1:" + ML_PORT);
    }

    static int freePort() {
        try (ServerSocket s = new ServerSocket(0)) {
            return s.getLocalPort();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;
    @Value("${app.jwt.secret}") String jwtSecret;
    @Value("${app.jwt.expiration-minutes}") long jwtMinutes;
    @Value("${app.ml.timeout-ms}") long mlTimeout;

    static final String PROFILE = """
            {"sex":"FEMALE","age":21,"semester":5,"healthSciences":true,"livesWith":"FAMILY","works":false,
             "incomeReduction":true,"perceivedSes":3,"pss4Items":[1,1,3,2],"sleepHours":6.5,"sleepQuality":2,
             "mspssItems":[5,6,4]}""";
    static final String ANSWERS_LOW = "{\"answers\":[1,0,1,0,1,0,1,0,0]}";

    record Session(String token, String userId, String email) {}

    Session register() throws Exception {
        String email = "u" + UUID.randomUUID() + "@example.com";
        JsonNode n = body(mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + email + "\",\"password\":\"password123\"}")).andExpect(status().isCreated()));
        return new Session(n.get("token").asText(), n.get("userId").asText(), email);
    }

    JsonNode body(ResultActions a) throws Exception {
        return json.readTree(a.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    ResultActions send(String method, String path, Session s, String content) throws Exception {
        var req = request(org.springframework.http.HttpMethod.valueOf(method), path);
        if (s != null) req.header("Authorization", "Bearer " + s.token());
        if (content != null) req.contentType(MediaType.APPLICATION_JSON).content(content);
        return mvc.perform(req);
    }

    void acceptConsent(Session s) throws Exception {
        send("POST", "/api/consent", s, "{\"version\":\"1.0\"}").andExpect(status().isCreated())
                .andExpect(jsonPath("$.upToDate").value(true));
    }

    @Test
    void thesisFlowEndToEnd() throws Exception {
        Session a = register();
        assertEquals(60, jwtMinutes);
        assertEquals(1500, mlTimeout);

        // login errors are identical for an unknown email and a wrong password
        String wrongPw = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + a.email() + "\",\"password\":\"bad-password\"}"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("CREDENCIALES_INVALIDAS"))
                .andReturn().getResponse().getContentAsString();
        String unknown = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"nobody@example.com\",\"password\":\"bad-password\"}"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertEquals(wrongPw, unknown);
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + a.email() + "\",\"password\":\"password123\"}")).andExpect(status().isOk());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + a.email() + "\",\"password\":\"password123\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("CORREO_REGISTRADO"));

        // no consent: guarded routes answer 403
        send("POST", "/api/assessments", a, ANSWERS_LOW).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CONSENTIMIENTO_REQUERIDO"));
        send("PUT", "/api/profile", a, PROFILE).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CONSENTIMIENTO_REQUERIDO"));
        send("POST", "/api/wellbeing-contacts", a,
                "{\"channel\":\"EMAIL\",\"contactValue\":\"x@example.com\",\"shareLatestResult\":false}")
                .andExpect(status().isForbidden());
        send("GET", "/api/consent", a, null).andExpect(jsonPath("$.accepted").value(false))
                .andExpect(jsonPath("$.upToDate").value(false)).andExpect(jsonPath("$.currentVersion").value("1.0"));
        send("GET", "/api/consent/document", a, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value("1.0")).andExpect(jsonPath("$.purpose").isNotEmpty())
                .andExpect(jsonPath("$.dataProcessed").isNotEmpty()).andExpect(jsonPath("$.voluntary").isNotEmpty())
                .andExpect(jsonPath("$.howToRevoke").isNotEmpty()).andExpect(jsonPath("$.body").isNotEmpty());
        send("POST", "/api/consent", a, "{\"version\":\"0.1\"}").andExpect(status().isBadRequest());

        acceptConsent(a);
        send("GET", "/api/profile", a, null).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PERFIL_NO_REGISTRADO"));

        // assessment before the profile: ML estimate unavailable, everything else works
        send("POST", "/api/assessments", a, ANSWERS_LOW).andExpect(status().isCreated())
                .andExpect(jsonPath("$.prediction.status").value("UNAVAILABLE"));

        send("PUT", "/api/profile", a, PROFILE).andExpect(status().isOk())
                .andExpect(jsonPath("$.pss4Score").value(1 + 3 + 1 + 2))
                .andExpect(jsonPath("$.socialSupportScore").value(15))
                .andExpect(jsonPath("$.pss4Items").doesNotExist()).andExpect(jsonPath("$.mspssItems").doesNotExist())
                .andExpect(jsonPath("$.sex").value("FEMALE"));
        send("GET", "/api/profile", a, null).andExpect(jsonPath("$.sleepHours").value(6.5));

        JsonNode first = body(send("POST", "/api/assessments", a, ANSWERS_LOW).andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalScore").value(4)).andExpect(jsonPath("$.severityLevel").value("MINIMAL"))
                .andExpect(jsonPath("$.highRisk").value(false)).andExpect(jsonPath("$.item9Positive").value(false))
                .andExpect(jsonPath("$.riskBand").value("low"))
                .andExpect(jsonPath("$.helpResources").isEmpty())
                .andExpect(jsonPath("$.prediction.status").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.screeningNotice").value(
                        "Resultado de tamizaje, no diagnóstico. No reemplaza la evaluación de un profesional de salud mental.")));
        assertEquals(9, first.get("answers").size());

        JsonNode high = body(send("POST", "/api/assessments", a, "{\"answers\":[0,0,0,0,0,0,0,0,1]}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.highRisk").value(true))
                .andExpect(jsonPath("$.item9Positive").value(true)).andExpect(jsonPath("$.riskBand").value("high"))
                .andExpect(jsonPath("$.helpResources[0].phone").value("113"))
                .andExpect(jsonPath("$.helpResources[0].name").value("Línea 113, opción 5"))
                .andExpect(jsonPath("$.helpResources[1].phone").value("106"))
                .andExpect(jsonPath("$.helpResources[1].name").value("SAMU")));

        // incomplete answers
        for (String bad : List.of("{\"answers\":[1,2]}", "{\"answers\":[0,0,0,0,0,0,0,0,4]}", "{}",
                "{\"answers\":[0,0,0,0,0,0,0,0,null]}")) {
            send("POST", "/api/assessments", a, bad).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("RESPUESTAS_INCOMPLETAS"));
        }

        // history: newest first, 3 rows (the first one had no profile)
        JsonNode history = body(send("GET", "/api/assessments", a, null).andExpect(status().isOk()));
        assertEquals(3, history.size());
        assertEquals(high.get("id").asText(), history.get(0).get("id").asText());
        assertEquals(1, history.get(0).get("answers").get(8).asInt());
        send("GET", "/api/assessments/" + first.get("id").asText(), a, null).andExpect(status().isOk());

        // another user cannot see it
        Session b = register();
        send("GET", "/api/assessments/" + first.get("id").asText(), b, null).andExpect(status().isNotFound());
        send("GET", "/api/assessments", b, null).andExpect(jsonPath("$").isEmpty());
        send("GET", "/api/profile", b, null).andExpect(status().isNotFound());

        // encryption at rest
        List<String> stored = jdbc.queryForList("SELECT value FROM respuesta_item WHERE evaluacion_id = ?::uuid",
                String.class, first.get("id").asText());
        assertEquals(9, stored.size());
        stored.forEach(v -> assertFalse(v.matches("[0-3]"), "answer stored in plaintext"));
        var row = jdbc.queryForMap("SELECT sex, age, sleep_hours FROM perfil_estudiante WHERE usuario_id = ?::uuid",
                a.userId());
        assertNotEquals("FEMALE", row.get("sex"));
        assertNotEquals("21", row.get("age"));
        assertNotEquals("6.5", row.get("sleep_hours"));

        // revoke -> 403 again, new version flag
        send("DELETE", "/api/consent", a, null).andExpect(status().isNoContent());
        send("GET", "/api/consent", a, null).andExpect(jsonPath("$.accepted").value(false))
                .andExpect(jsonPath("$.revokedAt").isNotEmpty());
        send("POST", "/api/assessments", a, ANSWERS_LOW).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CONSENTIMIENTO_REQUERIDO"));
        // history stays readable
        send("GET", "/api/assessments", a, null).andExpect(status().isOk());
        acceptConsent(a);
        send("POST", "/api/assessments", a, ANSWERS_LOW).andExpect(status().isCreated());
    }

    @Test
    void outdatedConsentVersionIsNotUpToDate() throws Exception {
        Session s = register();
        UUID uid = UUID.fromString(s.userId());
        jdbc.update("INSERT INTO consentimiento (usuario_id, version) VALUES (?, '0.9')", uid);
        send("GET", "/api/consent", s, null).andExpect(jsonPath("$.accepted").value(true))
                .andExpect(jsonPath("$.upToDate").value(false)).andExpect(jsonPath("$.version").value("0.9"));
        send("POST", "/api/assessments", s, ANSWERS_LOW).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CONSENTIMIENTO_REQUERIDO"));
        acceptConsent(s);
        send("POST", "/api/assessments", s, ANSWERS_LOW).andExpect(status().isCreated());
    }

    @Test
    void invalidMissingAndExpiredTokensGive401SesionExpirada() throws Exception {
        mvc.perform(get("/api/assessments")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SESION_EXPIRADA"));
        mvc.perform(get("/api/assessments").header("Authorization", "Bearer garbage"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SESION_EXPIRADA"));
        String expired = new JwtService(jwtSecret, -1).generate(UUID.randomUUID()).token();
        mvc.perform(get("/api/consent").header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("SESION_EXPIRADA"));
        mvc.perform(get("/api/content")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/actuator/prometheus")).andExpect(status().isOk());
    }

    @Test
    void storesAvailablePredictionWithModelVersionWhenMlResponds() throws Exception {
        HttpServer stub = HttpServer.create(new InetSocketAddress("127.0.0.1", ML_PORT), 0);
        stub.createContext("/predict", ex -> reply(ex, "{\"probability\":0.62,\"positive\":true,\"threshold\":0.45,"
                + "\"eligible\":true,\"model_version\":\"2026.12-test\",\"algorithm\":\"logistic_regression\"}"));
        stub.createContext("/model-info", ex -> reply(ex, "{\"algorithm\":\"logistic_regression\","
                + "\"model_version\":\"2026.12-test\",\"threshold\":0.45,\"metrics\":{\"auc\":{\"mean\":0.74}}}"));
        stub.start();
        try {
            Session s = register();
            acceptConsent(s);
            send("PUT", "/api/profile", s, PROFILE).andExpect(status().isOk());
            send("POST", "/api/assessments", s, "{\"answers\":[3,3,3,3,3,3,3,3,0]}").andExpect(status().isCreated())
                    .andExpect(jsonPath("$.prediction.status").value("AVAILABLE"))
                    .andExpect(jsonPath("$.prediction.probability").value(0.62))
                    .andExpect(jsonPath("$.prediction.positive").value(true))
                    .andExpect(jsonPath("$.prediction.threshold").value(0.45))
                    .andExpect(jsonPath("$.prediction.modelVersion").value("2026.12-test"));
            send("POST", "/api/assessments", s, ANSWERS_LOW).andExpect(status().isCreated());
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM modelo_version WHERE version = '2026.12-test'",
                    Integer.class));
            assertEquals("logistic_regression", jdbc.queryForObject(
                    "SELECT algorithm FROM modelo_version WHERE version = '2026.12-test'", String.class));
            assertNotNull(jdbc.queryForObject(
                    "SELECT metrics_json FROM modelo_version WHERE version = '2026.12-test'", String.class));
            assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM prediccion p JOIN evaluacion e ON e.id = p.evaluacion_id "
                    + "WHERE e.usuario_id = ?::uuid AND p.status = 'AVAILABLE' AND p.latency_ms IS NOT NULL",
                    Integer.class, s.userId()));
        } finally {
            stub.stop(0);
        }
    }

    static void reply(com.sun.net.httpserver.HttpExchange ex, String json) throws IOException {
        ex.getRequestBody().readAllBytes();
        byte[] out = json.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(200, out.length);
        ex.getResponseBody().write(out);
        ex.close();
    }

    @Test
    void profileValidationRejectsOutOfRangeValues() throws Exception {
        Session s = register();
        acceptConsent(s);
        send("PUT", "/api/profile", s, PROFILE.replace("\"age\":21", "\"age\":17")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDACION_FALLIDA"));
        send("PUT", "/api/profile", s, PROFILE.replace("\"semester\":5", "\"semester\":11")).andExpect(status().isBadRequest());
        send("PUT", "/api/profile", s, PROFILE.replace("\"sleepHours\":6.5", "\"sleepHours\":17")).andExpect(status().isBadRequest());
        send("PUT", "/api/profile", s, PROFILE.replace("[1,1,3,2]", "[1,1,3,5]")).andExpect(status().isBadRequest());
        send("PUT", "/api/profile", s, PROFILE.replace("[5,6,4]", "[5,6,0]")).andExpect(status().isBadRequest());
        send("PUT", "/api/profile", s, PROFILE.replace("FEMALE", "ROBOT")).andExpect(status().isBadRequest());
        send("PUT", "/api/profile", s, PROFILE).andExpect(status().isOk());
        send("PUT", "/api/profile", s, PROFILE.replace("\"age\":21", "\"age\":30")).andExpect(jsonPath("$.age").value(30));
    }

    @Test
    void remindersWellbeingAndContent() throws Exception {
        Session s = register();
        acceptConsent(s);

        send("GET", "/api/reminders", s, null).andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.intervalDays").value(14)).andExpect(jsonPath("$.nextDueAt").isNotEmpty());
        send("PUT", "/api/reminders", s, "{\"enabled\":true,\"intervalDays\":7}").andExpect(status().isOk())
                .andExpect(jsonPath("$.intervalDays").value(7));
        send("PUT", "/api/reminders", s, "{\"enabled\":true,\"intervalDays\":91}").andExpect(status().isBadRequest());
        send("PUT", "/api/reminders", s, "{\"enabled\":false,\"intervalDays\":7}").andExpect(jsonPath("$.enabled").value(false));

        JsonNode a = body(send("POST", "/api/assessments", s, ANSWERS_LOW).andExpect(status().isCreated()));
        send("PUT", "/api/reminders", s, "{\"enabled\":true,\"intervalDays\":10}").andExpect(status().isOk());
        JsonNode r = body(send("GET", "/api/reminders", s, null));
        long seconds = java.time.Duration.between(java.time.Instant.parse(a.get("createdAt").asText()),
                java.time.Instant.parse(r.get("nextDueAt").asText())).toSeconds();
        assertEquals(10 * 86400, seconds, 1); // last assessment + 10 days (DB keeps microseconds)

        String id = body(send("POST", "/api/wellbeing-contacts", s,
                "{\"channel\":\"PHONE\",\"contactValue\":\"+51 999 888 777\",\"message\":\"Quisiera hablar con alguien\","
                        + "\"shareLatestResult\":true,\"assessmentId\":\"" + a.get("id").asText() + "\"}")
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("PENDIENTE"))).get("id").asText();
        String stored = jdbc.queryForObject("SELECT contact_value FROM contacto_bienestar WHERE id = ?::uuid", String.class, id);
        assertFalse(stored.contains("999"));
        assertNotEquals("Quisiera hablar con alguien", jdbc.queryForObject(
                "SELECT message FROM contacto_bienestar WHERE id = ?::uuid", String.class, id));
        send("POST", "/api/wellbeing-contacts", s,
                "{\"channel\":\"EMAIL\",\"contactValue\":\"not-an-email\",\"shareLatestResult\":false}")
                .andExpect(status().isBadRequest());
        send("POST", "/api/wellbeing-contacts", s, "{\"channel\":\"EMAIL\",\"contactValue\":\"a@b.pe\","
                + "\"shareLatestResult\":false,\"assessmentId\":\"" + UUID.randomUUID() + "\"}")
                .andExpect(status().isNotFound());

        JsonNode all = body(send("GET", "/api/content", s, null).andExpect(status().isOk()));
        assertTrue(all.size() >= 6);
        for (JsonNode c : all) {
            assertEquals("Este contenido no reemplaza la atención de un profesional de salud mental.",
                    c.get("disclaimer").asText());
            assertFalse(c.get("technique").asText().isBlank());
        }
        for (String band : List.of("low", "moderate", "high")) {
            JsonNode list = body(send("GET", "/api/content?risk=" + band, s, null).andExpect(status().isOk()));
            assertFalse(list.isEmpty(), band);
            list.forEach(c -> assertTrue(c.get("riskLevels").toString().contains(band)));
        }
        send("GET", "/api/content?risk=other", s, null).andExpect(status().isBadRequest());
        send("GET", "/api/content/" + all.get(0).get("id").asText(), s, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.body").isNotEmpty());
        send("GET", "/api/content/" + UUID.randomUUID(), s, null).andExpect(status().isNotFound());
    }
}
