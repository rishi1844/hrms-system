package com.hrms_backend.Service;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Base64;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTests {

    private static final byte[] TEST_KEY = new byte[32];
    private static final String EMAIL = "fixture@example.test";
    private final JwtService tokens = new JwtService(Base64.getEncoder().encodeToString(TEST_KEY), 60_000);

    @Test
    void validatesSubjectAndExpirationWhenReadingSignedTokens() {
        assertThat(tokens.extractEmail(tokens.generateToken(EMAIL))).isEqualTo(EMAIL);
        String expired = Jwts.builder().subject(EMAIL)
                .expiration(Date.from(Instant.now().minusSeconds(120))).signWith(Keys.hmacShaKeyFor(TEST_KEY)).compact();
        String noExpiry = Jwts.builder().subject(EMAIL).signWith(Keys.hmacShaKeyFor(TEST_KEY)).compact();
        assertThatThrownBy(() -> tokens.extractEmail(expired)).isInstanceOf(ExpiredJwtException.class);
        assertThatThrownBy(() -> tokens.extractEmail(noExpiry)).isInstanceOf(MalformedJwtException.class);
    }

    @Test
    void rejectsShortKeysAndInvalidTokenLifetimesAtStartup() {
        String shortKey = Base64.getEncoder().encodeToString(new byte[8]);
        assertThatThrownBy(() -> new JwtService(shortKey, 60_000)).isInstanceOf(WeakKeyException.class);
        assertThatThrownBy(() -> new JwtService(Base64.getEncoder().encodeToString(TEST_KEY), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
