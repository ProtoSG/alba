package pe.edu.unmsm.tamizaje.profile;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import pe.edu.unmsm.tamizaje.crypto.EncryptedConverters;

/** The 12 predictor variables, all encrypted at rest. Raw questionnaire items are never stored. */
@Entity
@Table(name = "perfil_estudiante")
public class StudentProfile {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "usuario_id", nullable = false, unique = true)
    private UUID userId;
    @Convert(converter = EncryptedConverters.OfString.class) @Column(nullable = false) private String sex;
    @Convert(converter = EncryptedConverters.OfInteger.class) @Column(nullable = false) private Integer age;
    @Convert(converter = EncryptedConverters.OfInteger.class) @Column(nullable = false) private Integer semester;
    @Convert(converter = EncryptedConverters.OfBoolean.class) @Column(name = "health_sciences", nullable = false) private Boolean healthSciences;
    @Convert(converter = EncryptedConverters.OfString.class) @Column(name = "lives_with", nullable = false) private String livesWith;
    @Convert(converter = EncryptedConverters.OfBoolean.class) @Column(nullable = false) private Boolean works;
    @Convert(converter = EncryptedConverters.OfBoolean.class) @Column(name = "income_reduction", nullable = false) private Boolean incomeReduction;
    @Convert(converter = EncryptedConverters.OfInteger.class) @Column(name = "perceived_ses", nullable = false) private Integer perceivedSes;
    @Convert(converter = EncryptedConverters.OfInteger.class) @Column(name = "pss4_score", nullable = false) private Integer pss4Score;
    @Convert(converter = EncryptedConverters.OfDouble.class) @Column(name = "sleep_hours", nullable = false) private Double sleepHours;
    @Convert(converter = EncryptedConverters.OfInteger.class) @Column(name = "sleep_quality", nullable = false) private Integer sleepQuality;
    @Convert(converter = EncryptedConverters.OfInteger.class) @Column(name = "social_support_score", nullable = false) private Integer socialSupportScore;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected StudentProfile() {}

    public StudentProfile(UUID userId) { this.userId = userId; }

    public void fill(String sex, int age, int semester, boolean healthSciences, String livesWith, boolean works,
                     boolean incomeReduction, int perceivedSes, int pss4Score, double sleepHours, int sleepQuality,
                     int socialSupportScore) {
        this.sex = sex;
        this.age = age;
        this.semester = semester;
        this.healthSciences = healthSciences;
        this.livesWith = livesWith;
        this.works = works;
        this.incomeReduction = incomeReduction;
        this.perceivedSes = perceivedSes;
        this.pss4Score = pss4Score;
        this.sleepHours = sleepHours;
        this.sleepQuality = sleepQuality;
        this.socialSupportScore = socialSupportScore;
        this.updatedAt = Instant.now();
    }

    public String getSex() { return sex; }
    public int getAge() { return age; }
    public int getSemester() { return semester; }
    public boolean isHealthSciences() { return healthSciences; }
    public String getLivesWith() { return livesWith; }
    public boolean isWorks() { return works; }
    public boolean isIncomeReduction() { return incomeReduction; }
    public int getPerceivedSes() { return perceivedSes; }
    public int getPss4Score() { return pss4Score; }
    public double getSleepHours() { return sleepHours; }
    public int getSleepQuality() { return sleepQuality; }
    public int getSocialSupportScore() { return socialSupportScore; }
}
