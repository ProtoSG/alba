package pe.edu.unmsm.tamizaje.assessment;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "evaluacion")
public class Assessment {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "usuario_id", nullable = false)
    private UUID userId;
    @Column(name = "total_score", nullable = false)
    private int totalScore;
    @Enumerated(EnumType.STRING)
    @Column(name = "severity_level", nullable = false)
    private SeverityLevel severityLevel;
    @Column(name = "high_risk", nullable = false)
    private boolean highRisk;
    @Column(name = "item9_positive", nullable = false)
    private boolean item9Positive;
    @Enumerated(EnumType.STRING)
    @Column(name = "risk_band", nullable = false)
    private RiskBand riskBand;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected Assessment() {}

    public Assessment(UUID userId, int totalScore, SeverityLevel severityLevel, boolean highRisk,
                      boolean item9Positive, RiskBand band) {
        this.userId = userId;
        this.totalScore = totalScore;
        this.severityLevel = severityLevel;
        this.highRisk = highRisk;
        this.item9Positive = item9Positive;
        this.riskBand = band;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public int getTotalScore() { return totalScore; }
    public SeverityLevel getSeverityLevel() { return severityLevel; }
    public boolean isHighRisk() { return highRisk; }
    public boolean isItem9Positive() { return item9Positive; }
    public RiskBand getRiskBand() { return riskBand; }
    public Instant getCreatedAt() { return createdAt; }
}
