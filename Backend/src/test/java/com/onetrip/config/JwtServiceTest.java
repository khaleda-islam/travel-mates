package com.onetrip.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;
import java.time.*;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
    private static final String SECRET = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=";
    private static final Instant NOW = Instant.parse("2026-10-19T12:00:00Z");
    private JwtService service(Instant instant) {
        return new JwtService(SECRET, 86400, Clock.fixed(instant, ZoneOffset.UTC));
    }

    @Test
    void issuedToken_HasUuidSubjectAnd24HourExpiration() {
        UUID id = UUID.randomUUID();
        var jwt = service(NOW).issue(id);
        var decoded = service(NOW).jwtDecoder().decode(jwt.getTokenValue());
        assertEquals(id.toString(), decoded.getSubject());
        assertEquals(NOW, decoded.getIssuedAt());
        assertEquals(NOW.plusSeconds(86400), decoded.getExpiresAt());
    }

    @Test
    void expiration_IsEnforcedWithoutSleeping() {
        String token = service(NOW).issue(UUID.randomUUID()).getTokenValue();
        assertDoesNotThrow(() -> service(NOW.plusSeconds(86399)).jwtDecoder().decode(token));
        assertThrows(JwtException.class, () -> service(NOW.plusSeconds(86400)).jwtDecoder().decode(token));
        assertThrows(JwtException.class, () -> service(NOW.plusSeconds(86401)).jwtDecoder().decode(token));
    }

    @Test
    void wrongKeyAndMalformedToken_AreRejected() {
        var other = new JwtService("AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE=", 86400,
                Clock.fixed(NOW, ZoneOffset.UTC));
        String token = other.issue(UUID.randomUUID()).getTokenValue();
        assertThrows(JwtException.class, () -> service(NOW).jwtDecoder().decode(token));
        assertThrows(JwtException.class, () -> service(NOW).jwtDecoder().decode("invalid"));
    }

    @Test
    void invalidConfiguration_FailsFast() {
        assertThrows(IllegalArgumentException.class, () -> new JwtService("AAAA", 86400));
        assertThrows(IllegalArgumentException.class, () -> new JwtService(SECRET, 0));
    }
}
