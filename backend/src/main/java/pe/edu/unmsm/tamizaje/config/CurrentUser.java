package pe.edu.unmsm.tamizaje.config;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/** The authenticated user id (JWT subject). Every query must filter by it. */
public final class CurrentUser {
    private CurrentUser() {}

    public static UUID id() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !(a.getPrincipal() instanceof UUID id)) {
            throw new ApiException(org.springframework.http.HttpStatus.UNAUTHORIZED, "SESION_EXPIRADA",
                    "La sesión expiró. Inicie sesión nuevamente.");
        }
        return id;
    }
}
