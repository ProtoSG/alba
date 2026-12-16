package pe.edu.unmsm.tamizaje.reminder;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import pe.edu.unmsm.tamizaje.assessment.AssessmentRepository;
import pe.edu.unmsm.tamizaje.config.CurrentUser;

/** RF08/RN09: re-assessment reminder, 14 days by default, configurable and switchable off. */
@RestController
@RequestMapping("/api/reminders")
public class ReminderController {
    public record ReminderRequest(@NotNull Boolean enabled, @NotNull @Min(1) @Max(90) Integer intervalDays) {}

    public record ReminderResponse(boolean enabled, int intervalDays, Instant nextDueAt) {}

    private final ReminderRepository reminders;
    private final AssessmentRepository assessments;

    public ReminderController(ReminderRepository reminders, AssessmentRepository assessments) {
        this.reminders = reminders;
        this.assessments = assessments;
    }

    @GetMapping
    @Transactional
    public ReminderResponse get() {
        UUID userId = CurrentUser.id();
        return toResponse(userId, load(userId));
    }

    @PutMapping
    @Transactional
    public ReminderResponse put(@Valid @RequestBody ReminderRequest req) {
        UUID userId = CurrentUser.id();
        Reminder r = load(userId);
        r.update(req.enabled(), req.intervalDays());
        return toResponse(userId, reminders.save(r));
    }

    private Reminder load(UUID userId) {
        return reminders.findByUserId(userId).orElseGet(() -> {
            reminders.insertDefault(userId);
            return reminders.findByUserId(userId).orElseThrow();
        });
    }

    /** Next due = last assessment + interval, or now + interval when there is none. Null while disabled. */
    private ReminderResponse toResponse(UUID userId, Reminder r) {
        Instant base = assessments.findFirstByUserIdOrderByCreatedAtDesc(userId)
                .map(a -> a.getCreatedAt()).orElseGet(Instant::now);
        Instant next = r.isEnabled() ? base.plus(Duration.ofDays(r.getIntervalDays())) : null;
        return new ReminderResponse(r.isEnabled(), r.getIntervalDays(), next);
    }
}
