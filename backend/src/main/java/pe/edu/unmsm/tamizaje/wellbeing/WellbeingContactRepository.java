package pe.edu.unmsm.tamizaje.wellbeing;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WellbeingContactRepository extends JpaRepository<WellbeingContact, UUID> {}
