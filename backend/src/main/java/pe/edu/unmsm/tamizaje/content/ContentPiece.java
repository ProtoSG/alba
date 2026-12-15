package pe.edu.unmsm.tamizaje.content;

import jakarta.persistence.*;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "contenido_psicoeducativo")
public class ContentPiece {
    @Id
    private UUID id;
    @Column(nullable = false)
    private String title;
    @Column(nullable = false)
    private String summary;
    @Column(nullable = false)
    private String body;
    @Column(name = "technique", nullable = false)
    private String technique;
    @Column(name = "risk_levels", nullable = false)
    private String riskLevels; // comma separated: low,moderate,high
    @Column(nullable = false)
    private String disclaimer;

    protected ContentPiece() {}

    public UUID getId() { return id; }
    public String getTitle() { return title; }
    public String getSummary() { return summary; }
    public String getBody() { return body; }
    public String getTechnique() { return technique; }
    public List<String> getRiskLevels() { return List.of(riskLevels.split(",")); }
    public String getDisclaimer() { return disclaimer; }
}
