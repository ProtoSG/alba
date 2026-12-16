package pe.edu.unmsm.tamizaje.assessment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import pe.edu.unmsm.tamizaje.prediction.PredictionStatus;

public final class AssessmentDtos {
    private AssessmentDtos() {}

    /** Answers are validated by the service so that every defect maps to RESPUESTAS_INCOMPLETAS. */
    public record CreateAssessmentRequest(List<Integer> answers) {}

    public record HelpResource(String name, String phone, String detail) {}

    /** The ML estimate, shown separately from the PHQ-9 result. Numbers are null unless AVAILABLE. */
    public record PredictionView(PredictionStatus status, Double probability, Boolean positive, Double threshold,
                                 String modelVersion) {}

    public record AssessmentResponse(
            UUID id,
            Instant createdAt,
            List<Integer> answers,
            int totalScore,
            SeverityLevel severityLevel,
            boolean highRisk,
            boolean item9Positive,
            RiskBand riskBand,
            String screeningNotice,
            List<HelpResource> helpResources,
            PredictionView prediction) {}
}
