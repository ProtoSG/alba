package pe.edu.unmsm.tamizaje.report;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import pe.edu.unmsm.tamizaje.config.ApiException;

/**
 * RF14: aggregate, anonymous reports for Bienestar. Access uses a shared report token
 * ({@code X-Report-Token}), never a student session; with no token configured the endpoint is off.
 */
@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService service;
    private final byte[] token;

    public ReportController(ReportService service, @Value("${app.reports.token:}") String token) {
        this.service = service;
        this.token = token == null ? new byte[0] : token.trim().getBytes(StandardCharsets.UTF_8);
    }

    @GetMapping("/summary")
    public ReportService.Summary summary(
            @RequestHeader(name = "X-Report-Token", required = false) String provided,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (token.length == 0) {
            throw new ApiException(HttpStatus.NOT_FOUND, "REPORTES_DESHABILITADOS",
                    "Los reportes agregados no están habilitados en este servidor.");
        }
        if (provided == null || !MessageDigest.isEqual(token, provided.getBytes(StandardCharsets.UTF_8))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO",
                    "No tiene permiso para ver los reportes agregados.");
        }
        if (from != null && to != null && from.isAfter(to)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDACION_FALLIDA",
                    "La fecha inicial no puede ser posterior a la final.");
        }
        return service.summary(from, to);
    }
}
