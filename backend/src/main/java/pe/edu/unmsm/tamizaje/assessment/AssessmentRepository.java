package pe.edu.unmsm.tamizaje.assessment;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssessmentRepository extends JpaRepository<Assessment, UUID> {
    List<Assessment> findByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<Assessment> findByIdAndUserId(UUID id, UUID userId);
    Optional<Assessment> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);
}
