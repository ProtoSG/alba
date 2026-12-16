package pe.edu.unmsm.tamizaje.consent;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "consentimiento")
public class Consent {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "usuario_id", nullable = false)
    private UUID userId;
    @Column(nullable = false)
    private String version;
    @Column(name = "accepted_at", nullable = false)
    private Instant acceptedAt;
    @Column(name = "revoked_at")
    private Instant revokedAt;

    protected Consent() {}

    public Consent(UUID userId, String version) {
        this.userId = userId;
        this.version = version;
        this.acceptedAt = Instant.now();
    }

    public String getVersion() { return version; }
    public Instant getAcceptedAt() { return acceptedAt; }
    public Instant getRevokedAt() { return revokedAt; }
    public void revoke() { this.revokedAt = Instant.now(); }
}
