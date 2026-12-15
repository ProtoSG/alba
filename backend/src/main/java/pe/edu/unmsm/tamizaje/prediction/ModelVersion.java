package pe.edu.unmsm.tamizaje.prediction;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "modelo_version")
public class ModelVersion {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, unique = true)
    private String version;
    @Column(nullable = false)
    private String algorithm;
    @Column(nullable = false)
    private double threshold;
    @Column(name = "metrics_json")
    private String metricsJson;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected ModelVersion() {}

    public ModelVersion(String version, String algorithm, double threshold, String metricsJson) {
        this.version = version;
        this.algorithm = algorithm;
        this.threshold = threshold;
        this.metricsJson = metricsJson;
    }

    public UUID getId() { return id; }
    public String getVersion() { return version; }
    public String getAlgorithm() { return algorithm; }
    public double getThreshold() { return threshold; }
    public String getMetricsJson() { return metricsJson; }
}
