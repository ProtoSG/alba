package pe.edu.unmsm.tamizaje.wellbeing;

import pe.edu.unmsm.tamizaje.consent.RequiresConsent;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unmsm.tamizaje.assessment.AssessmentRepository;
import pe.edu.unmsm.tamizaje.config.ApiException;
import pe.edu.unmsm.tamizaje.config.CurrentUser;

/** RF07: the student always initiates the contact; the request is stored for Bienestar to follow up. */
@RestController
@RequestMapping("/api/wellbeing-contacts")
public class WellbeingController {
    public enum Channel { EMAIL, PHONE }

    public record ContactRequest(
            @NotNull Channel channel,
            @NotBlank @Size(max = 255) String contactValue,
            @Size(max = 1000) String message,
            @NotNull Boolean shareLatestResult,
            UUID assessmentId) {}

    public record ContactResponse(UUID id, Instant createdAt, String status) {}

    private final WellbeingContactRepository contacts;
    private final AssessmentRepository assessments;

    public WellbeingController(WellbeingContactRepository contacts, AssessmentRepository assessments) {
        this.contacts = contacts;
        this.assessments = assessments;
    }

    @RequiresConsent
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContactResponse create(@Valid @RequestBody ContactRequest req) {
        UUID userId = CurrentUser.id();
        String value = req.contactValue().trim();
        boolean valid = req.channel() == Channel.EMAIL
                ? value.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
                : value.matches("\\+?[0-9 ()-]{6,20}");
        if (!valid) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION_FALLIDA",
                    "El dato de contacto no es válido para el canal elegido.");
        }
        UUID assessmentId = null;
        if (req.assessmentId() != null) {
            assessmentId = assessments.findByIdAndUserId(req.assessmentId(), userId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EVALUACION_NO_ENCONTRADA",
                            "No se encontró la evaluación."))
                    .getId();
        }
        WellbeingContact c = contacts.save(new WellbeingContact(userId, assessmentId, req.channel().name(), value,
                req.message(), req.shareLatestResult()));
        return new ContactResponse(c.getId(), c.getCreatedAt(), c.getStatus());
    }
}
