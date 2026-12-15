package pe.edu.unmsm.tamizaje.consent;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Set;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import pe.edu.unmsm.tamizaje.config.ApiException;
import pe.edu.unmsm.tamizaje.config.CurrentUser;

/**
 * RN05: without a current, non-revoked consent of the current version the server answers
 * 403 CONSENTIMIENTO_REQUERIDO on the routes that process personal data.
 */
@Component
public class ConsentInterceptor implements HandlerInterceptor {
    private static final Set<String> GUARDED = Set.of(
            "POST /api/assessments", "PUT /api/profile", "POST /api/wellbeing-contacts");

    private final ConsentService consent;

    public ConsentInterceptor(ConsentService consent) { this.consent = consent; }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if (GUARDED.contains(req.getMethod() + " " + req.getRequestURI()) && !consent.hasCurrent(CurrentUser.id())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "CONSENTIMIENTO_REQUERIDO",
                    "Se requiere un consentimiento vigente para realizar esta acción.");
        }
        return true;
    }

    @Configuration
    static class Registration implements WebMvcConfigurer {
        private final ConsentInterceptor interceptor;

        Registration(ConsentInterceptor interceptor) { this.interceptor = interceptor; }

        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(interceptor).addPathPatterns("/api/assessments", "/api/profile", "/api/wellbeing-contacts");
        }
    }
}
