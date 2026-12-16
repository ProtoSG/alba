package pe.edu.unmsm.tamizaje.tracking;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unmsm.tamizaje.assessment.AssessmentAssembler;
import pe.edu.unmsm.tamizaje.assessment.AssessmentDtos.AssessmentResponse;
import pe.edu.unmsm.tamizaje.assessment.AssessmentRepository;
import pe.edu.unmsm.tamizaje.config.ApiException;
import pe.edu.unmsm.tamizaje.config.CurrentUser;

/** History of the caller's assessments. Every query filters by the token's user. */
@RestController
@RequestMapping("/api/assessments")
public class TrackingController {
    private final AssessmentRepository assessments;
    private final AssessmentAssembler assembler;

    public TrackingController(AssessmentRepository assessments, AssessmentAssembler assembler) {
        this.assessments = assessments;
        this.assembler = assembler;
    }

    @GetMapping
    public List<AssessmentResponse> history() {
        return assembler.assemble(assessments.findByUserIdOrderByCreatedAtDesc(CurrentUser.id()));
    }

    @GetMapping("/{id}")
    public AssessmentResponse get(@PathVariable UUID id) {
        return assessments.findByIdAndUserId(id, CurrentUser.id())
                .map(a -> assembler.assemble(List.of(a)).get(0))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "EVALUACION_NO_ENCONTRADA",
                        "No se encontró la evaluación."));
    }
}
