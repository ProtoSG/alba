package pe.edu.unmsm.tamizaje.assessment;

import com.fasterxml.jackson.annotation.JsonValue;

/** high if highRisk (RN03), moderate if score >= 10, else low. Used to pick content and the result tone. */
public enum RiskBand {
    LOW("low"), MODERATE("moderate"), HIGH("high");

    private final String value;

    RiskBand(String value) { this.value = value; }

    @JsonValue
    public String value() { return value; }

    public static RiskBand of(int totalScore, boolean highRisk) {
        if (highRisk) return HIGH;
        return totalScore >= 10 ? MODERATE : LOW;
    }

    public static RiskBand fromValue(String v) {
        for (RiskBand b : values()) if (b.value.equals(v)) return b;
        throw new IllegalArgumentException("Unknown risk band");
    }
}
