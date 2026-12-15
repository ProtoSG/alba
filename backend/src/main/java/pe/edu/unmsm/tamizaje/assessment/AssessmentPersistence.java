package pe.edu.unmsm.tamizaje.assessment;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Step 4 of the flow: the assessment and its 9 answers are saved in one transaction. */
@Component
public class AssessmentPersistence {
    private final AssessmentRepository assessments;
    private final AssessmentItemRepository items;

    public AssessmentPersistence(AssessmentRepository assessments, AssessmentItemRepository items) {
        this.assessments = assessments;
        this.items = items;
    }

    @Transactional
    public Assessment save(UUID userId, List<Integer> answers, int score, SeverityLevel level, boolean highRisk,
                           boolean item9Positive, RiskBand band) {
        Assessment a = assessments.save(new Assessment(userId, score, level, highRisk, item9Positive, band));
        List<AssessmentItem> rows = new ArrayList<>();
        for (int i = 0; i < answers.size(); i++) rows.add(new AssessmentItem(a.getId(), i + 1, answers.get(i)));
        items.saveAll(rows);
        return a;
    }
}
