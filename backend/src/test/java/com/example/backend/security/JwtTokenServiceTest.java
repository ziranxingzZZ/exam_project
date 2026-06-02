package com.example.backend.security;

import com.example.backend.user.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtTokenServiceTest {

    private static final String SECRET = "test-secret-key-for-unit-testing-must-be-long-enough";
    private static final long EXPIRATION_SECONDS = 3600;

    private JwtTokenService jwtTokenService;

    @BeforeEach
    void setUp() {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET);
        props.setExpirationSeconds(EXPIRATION_SECONDS);
        jwtTokenService = new JwtTokenService(props);
        jwtTokenService.init();
    }

    @Test
    void createToken_andExtractClaims_correctly() {
        String token = jwtTokenService.createToken(42L, "testuser", Role.STUDENT);

        Claims claims = jwtTokenService.parseClaims(token);

        assertEquals("testuser", claims.getSubject());
        assertEquals(42, claims.get("uid", Integer.class));
        assertEquals("STUDENT", claims.get("role", String.class));
    }

    @Test
    void createToken_notExpired() {
        String token = jwtTokenService.createToken(1L, "admin", Role.SUPER_ADMIN);

        Claims claims = jwtTokenService.parseClaims(token);

        assertNotNull(claims.getExpiration());
        assertTrue(claims.getExpiration().after(claims.getIssuedAt()));
    }

    @Test
    void parseClaims_expiredToken_throws() {
        JwtProperties props = new JwtProperties();
        props.setSecret(SECRET);
        props.setExpirationSeconds(0); // already expired
        JwtTokenService shortLivedService = new JwtTokenService(props);
        shortLivedService.init();

        // Create token with 0-second expiration; add a small delay so it expires
        String token = shortLivedService.createToken(1L, "expired", Role.TEACHER);

        assertThrows(ExpiredJwtException.class, () -> shortLivedService.parseClaims(token));
    }

    @Test
    void parseClaims_malformedToken_throws() {
        assertThrows(MalformedJwtException.class, () -> jwtTokenService.parseClaims("this.is.not.a.valid.jwt"));
    }

    @Test
    void parseClaims_wrongSecret_throws() {
        String token = jwtTokenService.createToken(1L, "user", Role.STUDENT);

        JwtProperties otherProps = new JwtProperties();
        otherProps.setSecret("completely-different-secret-key-for-testing");
        otherProps.setExpirationSeconds(EXPIRATION_SECONDS);
        JwtTokenService otherService = new JwtTokenService(otherProps);
        otherService.init();

        assertThrows(SignatureException.class, () -> otherService.parseClaims(token));
    }

    @Test
    void createToken_differentRoles_storedCorrectly() {
        for (Role role : Role.values()) {
            String token = jwtTokenService.createToken(1L, "user", role);
            Claims claims = jwtTokenService.parseClaims(token);
            assertEquals(role.getValue(), claims.get("role", String.class));
        }
    }
}
