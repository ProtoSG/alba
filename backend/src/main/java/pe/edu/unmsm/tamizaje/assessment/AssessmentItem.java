package pe.edu.unmsm.tamizaje.assessment;

import jakarta.persistence.*;
import java.util.UUID;
import pe.edu.unmsm.tamizaje.crypto.EncryptedConverters;

@Entity
@Table(name = "respuesta_item")
public class AssessmentItem {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "evaluacion_id", nullable = false)
    private UUID assessmentId;
    @Column(name = "item_number", nullable = false)
    private int itemNumber;
    /** The 0-3 answer, encrypted at rest. */
    @Convert(converter = EncryptedConverters.OfInteger.class)
    @Column(name = "value", nullable = false)
    private Integer value;

    protected AssessmentItem() {}

    public AssessmentItem(UUID assessmentId, int itemNumber, int value) {
        this.assessmentId = assessmentId;
        this.itemNumber = itemNumber;
        this.value = value;
    }

    public UUID getAssessmentId() { return assessmentId; }
    public int getItemNumber() { return itemNumber; }
    public int getValue() { return value; }
}
