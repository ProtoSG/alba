package pe.edu.unmsm.tamizaje.prediction;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import pe.edu.unmsm.tamizaje.prediction.MlClient.MlRequest;
import pe.edu.unmsm.tamizaje.prediction.MlClient.MlResponse;

/** Turns a profile into an estimate without touching the database. Never throws. */
@Component
public class PredictionEstimator {
    private static final Logger log = LoggerFactory.getLogger(PredictionEstimator.class);

    public record Estimate(PredictionStatus status, Double probability, Boolean positive, Double threshold,
                           String modelVersion, String algorithm, int latencyMs) {
        static Estimate of(PredictionStatus s) { return new Estimate(s, null, null, null, null, null, 0); }
    }

    private final MlClient ml;
    private final MeterRegistry registry;
    private final boolean enabled;

    public PredictionEstimator(MlClient ml, MeterRegistry registry, @Value("${app.ml.enabled:true}") boolean enabled) {
        this.ml = ml;
        this.registry = registry;
        this.enabled = enabled;
    }

    /** @param request the 12 variables, or null when the user has no profile */
    public Estimate estimate(MlRequest request) {
        if (!enabled) return Estimate.of(PredictionStatus.DISABLED);
        if (request == null) return Estimate.of(PredictionStatus.UNAVAILABLE);
        long start = System.nanoTime();
        String outcome = "error";
        try {
            MlResponse r = ml.predict(request);
            outcome = r.eligible() ? "ok" : "not_eligible";
            int ms = elapsedMs(start);
            if (!r.eligible()) {
                // The model did not meet RNF06: keep the estimate switched off.
                return new Estimate(PredictionStatus.DISABLED, null, null, r.threshold(), r.modelVersion(), r.algorithm(), ms);
            }
            return new Estimate(PredictionStatus.AVAILABLE, r.probability(), r.positive(), r.threshold(),
                    r.modelVersion(), r.algorithm(), ms);
        } catch (Exception e) {
            log.warn("ML estimate unavailable: {}", e.getClass().getSimpleName());
            return new Estimate(PredictionStatus.UNAVAILABLE, null, null, null, null, null, elapsedMs(start));
        } finally {
            Timer.builder("alba.ml.prediction.latency")
                    .description("Latency of the ML prediction call as seen by the backend")
                    .tag("outcome", outcome)
                    .publishPercentileHistogram()
                    .register(registry)
                    .record(System.nanoTime() - start, TimeUnit.NANOSECONDS);
        }
    }

    private static int elapsedMs(long startNanos) { return (int) ((System.nanoTime() - startNanos) / 1_000_000L); }
}
