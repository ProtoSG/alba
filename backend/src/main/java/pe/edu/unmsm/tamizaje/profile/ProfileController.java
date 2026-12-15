package pe.edu.unmsm.tamizaje.profile;

import pe.edu.unmsm.tamizaje.consent.RequiresConsent;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import pe.edu.unmsm.tamizaje.config.CurrentUser;
import pe.edu.unmsm.tamizaje.profile.ProfileDtos.*;

@RestController
@RequestMapping("/api/profile")
public class ProfileController {
    private final ProfileService service;

    public ProfileController(ProfileService service) { this.service = service; }

    @GetMapping
    public ProfileResponse get() { return service.get(CurrentUser.id()); }

    @RequiresConsent
    @PutMapping
    public ProfileResponse put(@Valid @RequestBody ProfileRequest req) { return service.put(CurrentUser.id(), req); }
}
