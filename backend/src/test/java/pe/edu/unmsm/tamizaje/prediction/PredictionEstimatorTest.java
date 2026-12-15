package pe.edu.unmsm.tamizaje.prediction;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pe.edu.unmsm.tamizaje.prediction.MlClient.MlRequest;
import pe.edu.unmsm.tamizaje.prediction.PredictionEstimator.Estimate;

class PredictionEstimatorTest {
    static final Set<String> C1_KEYS = Set.of("sex", "age", "semester", "health_sciences", "lives_with", "works",
            "income_reduction", "perceived_ses", "pss4", "sleep_hours", "sleep_quality", "social_support");

    HttpServer server;
    final AtomicReference<String> lastBody = new AtomicReference<>();
    final AtomicInteger calls = new AtomicInteger();
    volatile String responseJson;
    volatile long delayMs;
    volatile long trickleMs;

    final MlRequest request = new MlRequest("female", 21, 5, true, "family", false, true, 3, 8, 6.5, 2, 15);

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/predict", ex -> {
            calls.incrementAndGet();
            lastBody.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try { Thread.sleep(delayMs); } catch (InterruptedException ignored) { }
            byte[] out = responseJson.getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            try {
                if (trickleMs > 0) {
                    // Chunked body sent slowly: every gap is shorter than the read timeout.
                    ex.sendResponseHeaders(200, 0);
                    for (int i = 0; i < out.length; i += 10) {
                        ex.getResponseBody().write(out, i, Math.min(10, out.length - i));
                        ex.getResponseBody().flush();
                        Thread.sleep(trickleMs);
                    }
                } else {
                    ex.sendResponseHeaders(200, out.length);
                    ex.getResponseBody().write(out);
                }
            } catch (IOException | InterruptedException ignored) { /* client gave up */ }
            ex.close();
        });
        server.start();
        responseJson = "{\"probability\":0.7,\"positive\":true,\"threshold\":0.4,\"eligible\":true,"
                + "\"model_version\":\"v1\",\"algorithm\":\"logreg\"}";
    }

    @AfterEach
    void stop() { server.stop(0); }

    PredictionEstimator estimator(boolean enabled, long timeoutMs) {
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        return new PredictionEstimator(new MlClient(url, timeoutMs), new SimpleMeterRegistry(), enabled);
    }

    @Test
    void sendsExactlyTheTwelveC1KeysAndNoPhq9Data() throws Exception {
        Estimate e = estimator(true, 1500).estimate(request);
        assertEquals(PredictionStatus.AVAILABLE, e.status());
        assertEquals(0.7, e.probability());
        assertEquals("v1", e.modelVersion());

        JsonNode body = new ObjectMapper().readTree(lastBody.get());
        Set<String> keys = new TreeSet<>();
        body.fieldNames().forEachRemaining(keys::add);
        assertEquals(new TreeSet<>(C1_KEYS), keys);
        for (String k : keys) {
            assertFalse(k.startsWith("phq"), k);
            assertFalse(k.contains("score") || k.contains("severity"), k);
        }
        assertEquals("female", body.get("sex").asText());
        assertEquals("family", body.get("lives_with").asText());
    }

    @Test
    void timeoutMeansUnavailable() {
        delayMs = 1500;
        long t0 = System.nanoTime();
        Estimate e = estimator(true, 300).estimate(request);
        assertEquals(PredictionStatus.UNAVAILABLE, e.status());
        assertNull(e.probability());
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 1400);
    }

    @Test
    void timeoutBoundsTheWholeCallNotEachRead() {
        // RN07: 1.5 s in total. A slow body must not stretch the call past the timeout.
        trickleMs = 250;
        long t0 = System.nanoTime();
        Estimate e = estimator(true, 300).estimate(request);
        long elapsed = (System.nanoTime() - t0) / 1_000_000;
        assertEquals(PredictionStatus.UNAVAILABLE, e.status());
        assertTrue(elapsed < 900, "took " + elapsed + " ms");
    }

    @Test
    void serverErrorAndNoProfileMeanUnavailable() {
        responseJson = "not json";
        assertEquals(PredictionStatus.UNAVAILABLE, estimator(true, 1500).estimate(request).status());
        assertEquals(PredictionStatus.UNAVAILABLE, estimator(true, 1500).estimate(null).status());
    }

    @Test
    void notEligibleModelMeansDisabled() {
        responseJson = "{\"probability\":0.7,\"positive\":true,\"threshold\":0.4,\"eligible\":false,"
                + "\"model_version\":\"v1\",\"algorithm\":\"logreg\"}";
        Estimate e = estimator(true, 1500).estimate(request);
        assertEquals(PredictionStatus.DISABLED, e.status());
        assertNull(e.probability());
        assertEquals("v1", e.modelVersion());
    }

    @Test
    void disabledSwitchMeansDisabledWithoutCallingTheService() {
        Estimate e = estimator(false, 1500).estimate(request);
        assertEquals(PredictionStatus.DISABLED, e.status());
        assertEquals(0, calls.get());
    }
}
