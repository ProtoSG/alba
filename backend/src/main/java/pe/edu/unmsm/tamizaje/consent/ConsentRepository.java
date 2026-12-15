package pe.edu.unmsm.tamizaje.consent;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ConsentRepository extends JpaRepository<Consent, UUID> {
    Optional<Consent> findFirstByUserIdOrderByAcceptedAtDesc(UUID userId);
    List<Consent> findByUserIdAndRevokedAtIsNull(UUID userId);
}
