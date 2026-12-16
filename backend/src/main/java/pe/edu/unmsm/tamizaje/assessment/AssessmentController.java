package pe.edu.unmsm.tamizaje.assessment;

import pe.edu.unmsm.tamizaje.consent.RequiresConsent;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unmsm.tamizaje.assessment.AssessmentDtos.*;
import pe.edu.unmsm.tamizaje.config.CurrentUser;

@RestController
@RequestMapping("/api/assessments")
public class AssessmentController {
    private final AssessmentService service;

    public AssessmentController(AssessmentService service) { this.service = service; }

    @RequiresConsent
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AssessmentResponse create(@RequestBody CreateAssessmentRequest req) {
        return service.submit(CurrentUser.id(), req.answers());
    }
}
