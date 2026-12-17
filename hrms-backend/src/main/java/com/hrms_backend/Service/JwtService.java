package com.hrms_backend.Service;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey signingKey;
    private final JwtParser parser;
    private final long jwtExpire;

    public JwtService(@Value("${hrms.jwt.secret}") String secretKey,
                      @Value("${hrms.jwt.expiration}") long jwtExpire) {
        if (jwtExpire <= 0) {
            throw new IllegalArgumentException("JWT expiration must be positive");
        }
        signingKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
        parser = Jwts.parser().verifyWith(signingKey).build();
        this.jwtExpire = jwtExpire;
    }

    public String generateToken(String email) {

        long currentTime = System.currentTimeMillis();

        return Jwts.builder()
                .subject(email)
                .issuedAt(new Date(currentTime))
                .expiration(new Date(currentTime + jwtExpire))
                .signWith(signingKey)
                .compact();
    }

    public String extractEmail(String token) {
        Claims claims = parser.parseSignedClaims(token).getPayload();
        String email = claims.getSubject();
        if (email == null || email.isBlank() || claims.getExpiration() == null) {
            throw new MalformedJwtException("JWT subject and expiration are required");
        }
        return email;
    }
}
