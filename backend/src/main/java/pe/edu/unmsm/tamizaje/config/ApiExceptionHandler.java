package pe.edu.unmsm.tamizaje.config;

import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    private static ResponseEntity<Map<String, String>> body(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(Map.of("code", code, "message", message));
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Map<String, String>> api(ApiException ex) {
        return body(ex.status(), ex.code(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException ex) {
        // Field names only: never echo submitted values.
        String fields = ex.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField()).distinct().collect(Collectors.joining(", "));
        return body(HttpStatus.BAD_REQUEST, "VALIDACION_FALLIDA", "Datos no válidos en: " + fields + ".");
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, String>> unreadable(HttpMessageNotReadableException ex) {
        return body(HttpStatus.BAD_REQUEST, "SOLICITUD_INVALIDA", "El cuerpo de la solicitud no es válido.");
    }

    @ExceptionHandler(org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class)
    ResponseEntity<Map<String, String>> typeMismatch(Exception ex) {
        return body(HttpStatus.BAD_REQUEST, "SOLICITUD_INVALIDA", "Un parámetro de la solicitud no es válido.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, String>> other(Exception ex) {
        if (ex instanceof ErrorResponse er) {
            return body(HttpStatus.valueOf(er.getStatusCode().value()), "SOLICITUD_INVALIDA",
                    "No se pudo procesar la solicitud.");
        }
        // Exception messages can embed row data (e.g. constraint details), so log only the type and origin.
        StackTraceElement top = ex.getStackTrace().length > 0 ? ex.getStackTrace()[0] : null;
        log.error("Unhandled error {} at {}", ex.getClass().getName(), top);
        return body(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO", "Ocurrió un error inesperado.");
    }
}
