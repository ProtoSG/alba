package pe.edu.unmsm.tamizaje.prediction;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PredictionRepository extends JpaRepository<Prediction, UUID> {
    List<Prediction> findByAssessmentIdIn(Collection<UUID> assessmentIds);
}
