package pe.edu.unmsm.tamizaje.profile;

import jakarta.validation.constraints.*;
import java.util.List;

public final class ProfileDtos {
    private ProfileDtos() {}

    public enum Sex { FEMALE, MALE, PREFER_NOT_TO_SAY }
    public enum LivesWith { ALONE, FAMILY, OTHERS }

    public record ProfileRequest(
            @NotNull Sex sex,
            @NotNull @Min(18) @Max(80) Integer age,
            @NotNull @Min(1) @Max(10) Integer semester,
            @NotNull Boolean healthSciences,
            @NotNull LivesWith livesWith,
            @NotNull Boolean works,
            @NotNull Boolean incomeReduction,
            @NotNull @Min(1) @Max(5) Integer perceivedSes,
            @NotNull @Size(min = 4, max = 4) List<@NotNull @Min(0) @Max(4) Integer> pss4Items,
            @NotNull @DecimalMin("0") @DecimalMax("16") Double sleepHours,
            @NotNull @Min(1) @Max(4) Integer sleepQuality,
            @NotNull @Size(min = 3, max = 3) List<@NotNull @Min(1) @Max(7) Integer> mspssItems) {}

    public record ProfileResponse(
            Sex sex, int age, int semester, boolean healthSciences, LivesWith livesWith, boolean works,
            boolean incomeReduction, int perceivedSes, double sleepHours, int sleepQuality,
            int pss4Score, int socialSupportScore) {}
}
