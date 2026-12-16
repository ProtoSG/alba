package pe.edu.unmsm.tamizaje.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class JwtServiceTest {
    static final String SECRET = "test-secret-test-secret-test-secret-test-secret-0123";

    @Test
    void tokenExpiresInSixtyMinutesAndCarriesTheUserUuid() {
        JwtService jwt = new JwtService(SECRET, 60);
        UUID id = UUID.randomUUID();
        var issued = jwt.generate(id);
        long seconds = Duration.between(java.time.Instant.now(), issued.expiresAt()).toSeconds();
        assertTrue(seconds > 59 * 60 && seconds <= 60 * 60, "expires in " + seconds + " s");
        assertEquals(id, jwt.parseUserId(issued.token()));
    }

    @Test
    void expiredAndInvalidTokensAreRejected() {
        UUID id = UUID.randomUUID();
        assertNull(new JwtService(SECRET, -1).parseUserId(new JwtService(SECRET, -1).generate(id).token()));
        assertNull(new JwtService(SECRET, 60).parseUserId("garbage"));
        String other = new JwtService("other-secret-other-secret-other-secret-other-0123", 60).generate(id).token();
        assertNull(new JwtService(SECRET, 60).parseUserId(other));
    }
}
