package pe.edu.unmsm.tamizaje.assessment;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import pe.edu.unmsm.tamizaje.assessment.AssessmentDtos.AssessmentResponse;
import pe.edu.unmsm.tamizaje.config.ApiException;
import pe.edu.unmsm.tamizaje.prediction.MlClient.MlRequest;
import pe.edu.unmsm.tamizaje.prediction.PredictionService;
import pe.edu.unmsm.tamizaje.profile.ProfileService;

/**
 * Submission flow (thesis section 9). Deliberately not @Transactional: the DB transaction covers only the
 * assessment + answers; the ML call and the prediction row come after it.
 */
@Service
public class AssessmentService {
    private final AssessmentPersistence persistence;
    private final ProfileService profiles;
    private final PredictionService predictions;
    private final AssessmentAssembler assembler;

    public AssessmentService(AssessmentPersistence persistence, ProfileService profiles,
                             PredictionService predictions, AssessmentAssembler assembler) {
        this.persistence = persistence;
        this.profiles = profiles;
        this.predictions = predictions;
        this.assembler = assembler;
    }

    public AssessmentResponse submit(UUID userId, List<Integer> answers) {
        validate(answers);
        int score = Phq9Scoring.totalScore(answers);
        SeverityLevel level = SeverityLevel.fromScore(score);
        boolean item9 = Phq9Scoring.suicideIdeationAlert(answers);
        boolean highRisk = Phq9Scoring.referralRecommended(level, item9);
        Assessment saved = persistence.save(userId, answers, score, level, highRisk, item9,
                RiskBand.of(score, highRisk));

        MlRequest request = profiles.find(userId).map(MlRequest::from).orElse(null);
        predictions.estimateAndStore(saved.getId(), request);
        return assembler.assemble(List.of(saved)).get(0);
    }

    static void validate(List<Integer> answers) {
        boolean ok = answers != null && answers.size() == 9
                && answers.stream().allMatch(a -> a != null && a >= 0 && a <= 3);
        if (!ok) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "RESPUESTAS_INCOMPLETAS",
                    "Debe responder las 9 preguntas con valores de 0 a 3.");
        }
    }
}
