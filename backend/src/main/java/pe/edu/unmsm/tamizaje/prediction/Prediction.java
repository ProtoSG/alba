package pe.edu.unmsm.tamizaje.prediction;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "prediccion")
public class Prediction {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "evaluacion_id", nullable = false, unique = true)
    private UUID assessmentId;
    @Column(name = "modelo_version_id")
    private UUID modelVersionId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PredictionStatus status;
    private Double probability;
    private Boolean positive;
    private Double threshold;
    @Column(name = "latency_ms")
    private Integer latencyMs;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Prediction() {}

    public Prediction(UUID assessmentId, UUID modelVersionId, PredictionStatus status, Double probability,
                      Boolean positive, Double threshold, Integer latencyMs) {
        this.assessmentId = assessmentId;
        this.modelVersionId = modelVersionId;
        this.status = status;
        this.probability = probability;
        this.positive = positive;
        this.threshold = threshold;
        this.latencyMs = latencyMs;
    }

    public UUID getAssessmentId() { return assessmentId; }
    public UUID getModelVersionId() { return modelVersionId; }
    public PredictionStatus getStatus() { return status; }
    public Double getProbability() { return probability; }
    public Boolean getPositive() { return positive; }
    public Double getThreshold() { return threshold; }
}
