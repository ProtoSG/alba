package pe.edu.unmsm.tamizaje.prediction;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import pe.edu.unmsm.tamizaje.prediction.MlClient.MlRequest;
import pe.edu.unmsm.tamizaje.prediction.PredictionEstimator.Estimate;

/** Estimates and stores one prediction row per assessment. Not transactional: the HTTP call must not hold a DB transaction. */
@Service
public class PredictionService {
    private final PredictionEstimator estimator;
    private final MlClient ml;
    private final PredictionRepository predictions;
    private final ModelVersionRepository versions;

    public PredictionService(PredictionEstimator estimator, MlClient ml, PredictionRepository predictions,
                             ModelVersionRepository versions) {
        this.estimator = estimator;
        this.ml = ml;
        this.predictions = predictions;
        this.versions = versions;
    }

    public Prediction estimateAndStore(UUID assessmentId, MlRequest request) {
        Estimate e = estimator.estimate(request);
        UUID versionId = e.modelVersion() == null ? null : upsertVersion(e).getId();
        return predictions.save(new Prediction(assessmentId, versionId, e.status(), e.probability(),
                e.positive(), e.threshold(), e.latencyMs()));
    }

    private ModelVersion upsertVersion(Estimate e) {
        return versions.findByVersion(e.modelVersion()).orElseGet(() -> {
            String metrics = ml.modelInfo().map(n -> n.get("metrics")).filter(n -> n != null && !n.isNull())
                    .map(JsonNode::toString).orElse(null);
            try {
                return versions.saveAndFlush(new ModelVersion(e.modelVersion(), e.algorithm(), e.threshold(), metrics));
            } catch (DataIntegrityViolationException race) {
                return versions.findByVersion(e.modelVersion()).orElseThrow();
            }
        });
    }
}
