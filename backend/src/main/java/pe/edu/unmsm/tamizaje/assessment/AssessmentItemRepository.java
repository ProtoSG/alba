package pe.edu.unmsm.tamizaje.assessment;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentItemRepository extends JpaRepository<AssessmentItem, UUID> {
    List<AssessmentItem> findByAssessmentIdInOrderByItemNumber(Collection<UUID> assessmentIds);
}
