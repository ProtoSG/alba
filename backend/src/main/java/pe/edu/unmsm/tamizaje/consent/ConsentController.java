package pe.edu.unmsm.tamizaje.consent;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unmsm.tamizaje.config.CurrentUser;

@RestController
@RequestMapping("/api/consent")
public class ConsentController {
    public record AcceptRequest(@NotBlank String version) {}

    private final ConsentService service;

    public ConsentController(ConsentService service) { this.service = service; }

    @GetMapping("/document")
    public ConsentDocuments.Document document() { return service.currentDocument(); }

    @GetMapping
    public ConsentService.Status status() { return service.status(CurrentUser.id()); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConsentService.Status accept(@Valid @RequestBody AcceptRequest req) {
        return service.accept(CurrentUser.id(), req.version());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoke() { service.revoke(CurrentUser.id()); }
}
