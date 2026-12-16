package pe.edu.unmsm.tamizaje.auth;

import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import pe.edu.unmsm.tamizaje.auth.AuthDtos.*;
import pe.edu.unmsm.tamizaje.config.ApiException;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final String dummyHash;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users;
        this.encoder = encoder;
        this.jwt = jwt;
        this.dummyHash = encoder.encode("not-a-real-password");
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest req) {
        String email = req.email().trim().toLowerCase();
        User u;
        try {
            if (users.existsByEmail(email)) throw duplicated();
            u = users.saveAndFlush(new User(email, encoder.encode(req.password())));
        } catch (DataIntegrityViolationException e) {
            throw duplicated();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(response(u));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest req) {
        User u = users.findByEmail(req.email().trim().toLowerCase()).orElse(null);
        // Same work and same error for an unknown email and for a wrong password.
        boolean ok = encoder.matches(req.password(), u != null ? u.getPasswordHash() : dummyHash) && u != null;
        if (!ok) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "CREDENCIALES_INVALIDAS", "Correo o contraseña incorrectos.");
        }
        return response(u);
    }

    private AuthResponse response(User u) {
        JwtService.IssuedToken t = jwt.generate(u.getId());
        return new AuthResponse(t.token(), t.expiresAt(), u.getId());
    }

    private static ApiException duplicated() {
        return new ApiException(HttpStatus.CONFLICT, "CORREO_REGISTRADO", "El correo ya está registrado.");
    }
}
