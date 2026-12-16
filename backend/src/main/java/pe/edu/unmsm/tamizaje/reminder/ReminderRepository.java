package pe.edu.unmsm.tamizaje.reminder;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReminderRepository extends JpaRepository<Reminder, UUID> {
    Optional<Reminder> findByUserId(UUID userId);

    /** Lazy creation that is safe under concurrent first requests. */
    @Modifying
    @Query(value = "INSERT INTO recordatorio (usuario_id, enabled, interval_days) VALUES (:userId, TRUE, 14) "
            + "ON CONFLICT (usuario_id) DO NOTHING", nativeQuery = true)
    void insertDefault(@Param("userId") UUID userId);
}
