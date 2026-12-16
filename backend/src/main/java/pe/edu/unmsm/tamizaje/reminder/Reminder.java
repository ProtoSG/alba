package pe.edu.unmsm.tamizaje.reminder;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recordatorio")
public class Reminder {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "usuario_id", nullable = false, unique = true)
    private UUID userId;
    @Column(nullable = false)
    private boolean enabled;
    @Column(name = "interval_days", nullable = false)
    private int intervalDays;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Reminder() {}

    public boolean isEnabled() { return enabled; }
    public int getIntervalDays() { return intervalDays; }

    public void update(boolean enabled, int intervalDays) {
        this.enabled = enabled;
        this.intervalDays = intervalDays;
        this.updatedAt = Instant.now();
    }
}
