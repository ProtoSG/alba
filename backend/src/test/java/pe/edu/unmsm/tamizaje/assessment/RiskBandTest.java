package pe.edu.unmsm.tamizaje.assessment;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RiskBandTest {
    @ParameterizedTest
    @CsvSource({"0,false,low", "9,false,low", "10,false,moderate", "14,false,moderate",
                "15,true,high", "27,true,high", "1,true,high", "0,true,high"})
    void riskBandFollowsScoreAndHighRisk(int score, boolean highRisk, String expected) {
        assertEquals(expected, RiskBand.of(score, highRisk).value());
    }

    @Test
    void highRiskIsScore15OrItem9() {
        // Item 9 positive with a minimal score is still high risk.
        List<Integer> item9Only = List.of(0, 0, 0, 0, 0, 0, 0, 0, 1);
        int s1 = Phq9Scoring.totalScore(item9Only);
        boolean hr1 = Phq9Scoring.referralRecommended(SeverityLevel.fromScore(s1), Phq9Scoring.suicideIdeationAlert(item9Only));
        assertTrue(hr1);
        assertEquals(RiskBand.HIGH, RiskBand.of(s1, hr1));

        // Score 14 without item 9 is moderate, not high.
        List<Integer> s14 = List.of(2, 2, 2, 2, 2, 2, 2, 0, 0);
        int s2 = Phq9Scoring.totalScore(s14);
        boolean hr2 = Phq9Scoring.referralRecommended(SeverityLevel.fromScore(s2), Phq9Scoring.suicideIdeationAlert(s14));
        assertEquals(14, s2);
        assertFalse(hr2);
        assertEquals(RiskBand.MODERATE, RiskBand.of(s2, hr2));

        // Score 15 without item 9 is high.
        List<Integer> s15 = List.of(2, 2, 2, 2, 2, 2, 2, 1, 0);
        int s3 = Phq9Scoring.totalScore(s15);
        assertTrue(Phq9Scoring.referralRecommended(SeverityLevel.fromScore(s3), false));
    }
}
