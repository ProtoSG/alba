package pe.edu.unmsm.tamizaje.wellbeing;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import pe.edu.unmsm.tamizaje.crypto.EncryptedConverters;

/** A voluntary contact request. It is only stored here; nothing is sent anywhere without the student's decision. */
@Entity
@Table(name = "contacto_bienestar")
public class WellbeingContact {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "usuario_id", nullable = false)
    private UUID userId;
    @Column(name = "evaluacion_id")
    private UUID assessmentId;
    @Column(nullable = false)
    private String channel;
    @Convert(converter = EncryptedConverters.OfString.class)
    @Column(name = "contact_value", nullable = false)
    private String contactValue;
    @Convert(converter = EncryptedConverters.OfString.class)
    private String message;
    @Column(name = "share_latest_result", nullable = false)
    private boolean shareLatestResult;
    @Column(nullable = false)
    private String status = "PENDIENTE";
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected WellbeingContact() {}

    public WellbeingContact(UUID userId, UUID assessmentId, String channel, String contactValue, String message,
                            boolean shareLatestResult) {
        this.userId = userId;
        this.assessmentId = assessmentId;
        this.channel = channel;
        this.contactValue = contactValue;
        this.message = message;
        this.shareLatestResult = shareLatestResult;
    }

    public UUID getId() { return id; }
    public Instant getCreatedAt() { return createdAt; }
    public String getStatus() { return status; }
}
