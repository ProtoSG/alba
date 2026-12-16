package pe.edu.unmsm.tamizaje.profile;

import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.edu.unmsm.tamizaje.config.ApiException;
import pe.edu.unmsm.tamizaje.profile.ProfileDtos.*;

@Service
public class ProfileService {
    private final ProfileRepository repo;

    public ProfileService(ProfileRepository repo) { this.repo = repo; }

    public Optional<StudentProfile> find(UUID userId) { return repo.findByUserId(userId); }

    public ProfileResponse get(UUID userId) {
        return find(userId).map(ProfileService::toResponse)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "PERFIL_NO_REGISTRADO",
                        "Aún no registró su perfil."));
    }

    @Transactional
    public ProfileResponse put(UUID userId, ProfileRequest r) {
        StudentProfile p = repo.findByUserId(userId).orElseGet(() -> new StudentProfile(userId));
        p.fill(r.sex().name(), r.age(), r.semester(), r.healthSciences(), r.livesWith().name(), r.works(),
                r.incomeReduction(), r.perceivedSes(), ProfileScoring.pss4(r.pss4Items()), r.sleepHours(),
                r.sleepQuality(), ProfileScoring.socialSupport(r.mspssItems()));
        return toResponse(repo.save(p));
    }

    static ProfileResponse toResponse(StudentProfile p) {
        return new ProfileResponse(Sex.valueOf(p.getSex()), p.getAge(), p.getSemester(), p.isHealthSciences(),
                LivesWith.valueOf(p.getLivesWith()), p.isWorks(), p.isIncomeReduction(), p.getPerceivedSes(),
                p.getSleepHours(), p.getSleepQuality(), p.getPss4Score(), p.getSocialSupportScore());
    }
}
