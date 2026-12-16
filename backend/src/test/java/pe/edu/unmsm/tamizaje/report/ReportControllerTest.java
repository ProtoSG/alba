package pe.edu.unmsm.tamizaje.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;
import pe.edu.unmsm.tamizaje.config.ApiException;

class ReportControllerTest {
    @Test
    void reportsAreOffWhenNoTokenIsConfigured() {
        ReportController controller = new ReportController(null, "  ");
        ApiException e = assertThrows(ApiException.class, () -> controller.summary("anything", null, null));
        assertEquals(404, e.status().value());
        assertEquals("REPORTES_DESHABILITADOS", e.code());
    }
}
