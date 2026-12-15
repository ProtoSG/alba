package pe.edu.unmsm.tamizaje.assessment;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import pe.edu.unmsm.tamizaje.assessment.AssessmentDtos.*;
import pe.edu.unmsm.tamizaje.prediction.ModelVersion;
import pe.edu.unmsm.tamizaje.prediction.ModelVersionRepository;
import pe.edu.unmsm.tamizaje.prediction.Prediction;
import pe.edu.unmsm.tamizaje.prediction.PredictionRepository;
import pe.edu.unmsm.tamizaje.prediction.PredictionStatus;

/** Builds the Assessment payload (answers + prediction + notices) for a batch of assessments with 4 queries. */
@Component
public class AssessmentAssembler {
    public static final String SCREENING_NOTICE =
            "Resultado de tamizaje, no diagnóstico. No reemplaza la evaluación de un profesional de salud mental.";

    static final List<HelpResource> HELP_RESOURCES = List.of(
            new HelpResource("Línea 113, opción 5", "113",
                    "Orientación en salud mental, gratuita, las 24 horas."),
            new HelpResource("SAMU", "106",
                    "Emergencias médicas. Llame si hay peligro inmediato para su vida."));

    private final AssessmentItemRepository items;
    private final PredictionRepository predictions;
    private final ModelVersionRepository versions;

    public AssessmentAssembler(AssessmentItemRepository items, PredictionRepository predictions,
                               ModelVersionRepository versions) {
        this.items = items;
        this.predictions = predictions;
        this.versions = versions;
    }

    public List<AssessmentResponse> assemble(List<Assessment> assessments) {
        if (assessments.isEmpty()) return List.of();
        List<UUID> ids = assessments.stream().map(Assessment::getId).toList();
        Map<UUID, List<Integer>> answers = items.findByAssessmentIdInOrderByItemNumber(ids).stream()
                .collect(Collectors.groupingBy(AssessmentItem::getAssessmentId,
                        Collectors.mapping(AssessmentItem::getValue, Collectors.toList())));
        Map<UUID, Prediction> preds = predictions.findByAssessmentIdIn(ids).stream()
                .collect(Collectors.toMap(Prediction::getAssessmentId, Function.identity()));
        Collection<UUID> versionIds = preds.values().stream().map(Prediction::getModelVersionId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        Map<UUID, String> versionNames = versions.findAllById(versionIds).stream()
                .collect(Collectors.toMap(ModelVersion::getId, ModelVersion::getVersion));
        return assessments.stream().map(a -> toResponse(a, answers.getOrDefault(a.getId(), List.of()),
                view(preds.get(a.getId()), versionNames))).toList();
    }

    private static PredictionView view(Prediction p, Map<UUID, String> names) {
        if (p == null) return new PredictionView(PredictionStatus.UNAVAILABLE, null, null, null, null);
        String version = p.getModelVersionId() == null ? null : names.get(p.getModelVersionId());
        if (p.getStatus() != PredictionStatus.AVAILABLE) {
            return new PredictionView(p.getStatus(), null, null, null, version);
        }
        return new PredictionView(p.getStatus(), p.getProbability(), p.getPositive(), p.getThreshold(), version);
    }

    private static AssessmentResponse toResponse(Assessment a, List<Integer> answers, PredictionView prediction) {
        return new AssessmentResponse(a.getId(), a.getCreatedAt(), answers, a.getTotalScore(), a.getSeverityLevel(),
                a.isHighRisk(), a.isItem9Positive(), a.getRiskBand(), SCREENING_NOTICE,
                a.isHighRisk() ? HELP_RESOURCES : List.of(), prediction);
    }
}
