package pe.edu.unmsm.tamizaje.prediction;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import pe.edu.unmsm.tamizaje.profile.StudentProfile;

/** HTTP client of the ML service (contract C1). Connect and read timeout: app.ml.timeout-ms (1500 ms). */
@Component
public class MlClient {
    private static final Logger log = LoggerFactory.getLogger(MlClient.class);
    private final RestClient client;

    public MlClient(@Value("${app.ml.url}") String url, @Value("${app.ml.timeout-ms}") long timeoutMs) {
        var settings = ClientHttpRequestFactorySettings.DEFAULTS
                .withConnectTimeout(Duration.ofMillis(timeoutMs))
                .withReadTimeout(Duration.ofMillis(timeoutMs));
        this.client = RestClient.builder()
                .baseUrl(url)
                .requestFactory(ClientHttpRequestFactories.get(settings))
                .build();
    }

    /** Exactly the 12 predictor variables. PHQ-9 items, score and severity are never part of it. */
    public record MlRequest(
            String sex, int age, int semester,
            @JsonProperty("health_sciences") boolean healthSciences,
            @JsonProperty("lives_with") String livesWith,
            boolean works,
            @JsonProperty("income_reduction") boolean incomeReduction,
            @JsonProperty("perceived_ses") int perceivedSes,
            int pss4,
            @JsonProperty("sleep_hours") double sleepHours,
            @JsonProperty("sleep_quality") int sleepQuality,
            @JsonProperty("social_support") int socialSupport) {

        public static MlRequest from(StudentProfile p) {
            return new MlRequest(p.getSex().toLowerCase(), p.getAge(), p.getSemester(), p.isHealthSciences(),
                    p.getLivesWith().toLowerCase(), p.isWorks(), p.isIncomeReduction(), p.getPerceivedSes(),
                    p.getPss4Score(), p.getSleepHours(), p.getSleepQuality(), p.getSocialSupportScore());
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record MlResponse(
            double probability, boolean positive, double threshold, boolean eligible,
            @JsonProperty("model_version") String modelVersion, String algorithm) {}

    /** Throws a RestClientException on any transport, timeout or HTTP error. */
    public MlResponse predict(MlRequest req) {
        MlResponse r = client.post().uri("/predict").body(req).retrieve().body(MlResponse.class);
        if (r == null || r.modelVersion() == null) throw new IllegalStateException("Empty ML response");
        return r;
    }

    /** Best-effort model metadata (the full metadata.json), same timeouts. */
    public Optional<JsonNode> modelInfo() {
        try {
            return Optional.ofNullable(client.get().uri("/model-info").retrieve().body(JsonNode.class));
        } catch (Exception e) {
            log.warn("ML model-info unavailable: {}", e.getClass().getSimpleName());
            return Optional.empty();
        }
    }
}
