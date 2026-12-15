package pe.edu.unmsm.tamizaje.content;

import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pe.edu.unmsm.tamizaje.assessment.RiskBand;
import pe.edu.unmsm.tamizaje.config.ApiException;

/** Static CBT-based psychoeducation catalogue (read only). */
@RestController
@RequestMapping("/api/content")
public class ContentController {
    public record ContentSummary(UUID id, String title, String summary, String technique,
                                 List<String> riskLevels, String disclaimer) {}

    public record ContentDetail(UUID id, String title, String summary, String body, String technique,
                                List<String> riskLevels, String disclaimer) {}

    private final ContentRepository repo;

    public ContentController(ContentRepository repo) { this.repo = repo; }

    @GetMapping
    public List<ContentSummary> list(@RequestParam(required = false) String risk) {
        String band = null;
        if (risk != null && !risk.isBlank()) {
            try {
                band = RiskBand.fromValue(risk).value();
            } catch (IllegalArgumentException e) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "NIVEL_RIESGO_INVALIDO",
                        "El nivel de riesgo debe ser low, moderate o high.");
            }
        }
        final String b = band;
        return repo.findAllByOrderByTitleAsc().stream()
                .filter(c -> b == null || c.getRiskLevels().contains(b))
                .map(c -> new ContentSummary(c.getId(), c.getTitle(), c.getSummary(), c.getTechnique(),
                        c.getRiskLevels(), c.getDisclaimer()))
                .toList();
    }

    @GetMapping("/{id}")
    public ContentDetail get(@PathVariable UUID id) {
        return repo.findById(id)
                .map(c -> new ContentDetail(c.getId(), c.getTitle(), c.getSummary(), c.getBody(), c.getTechnique(),
                        c.getRiskLevels(), c.getDisclaimer()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "CONTENIDO_NO_ENCONTRADO",
                        "No se encontró el contenido."));
    }
}
