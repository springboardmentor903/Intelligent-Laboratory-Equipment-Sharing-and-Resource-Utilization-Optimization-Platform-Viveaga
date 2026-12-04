
package com.labresource.platform.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.security.Keys;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final SecretKey secretKey;

    public JwtService() {
        String secret = System.getenv("JWT_SECRET");

        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException(
                    "JWT_SECRET environment variable must contain at least 32 characters"
            );
        }

        this.secretKey = Keys.hmacShaKeyFor(
                secret.getBytes(StandardCharsets.UTF_8)
        );
    }

    public String generateToken(String email, String role) {

        long expirationTime = 1000L * 60 * 60; // 1 hour

        return Jwts.builder()
                .subject(email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + expirationTime))
                .signWith(secretKey)
                .compact();
    }

    public Claims extractClaims(String token) {
        return Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    public boolean isTokenValid(String token, String email) {
        Claims claims = extractClaims(token);

        return claims.getSubject().equals(email)
                && claims.getExpiration().after(new Date());
    }

    public String generateSignedFileToken(Long fileId, Long userId, long ttlSeconds) {
        long nowMillis = System.currentTimeMillis();
        return Jwts.builder()
                .subject(String.valueOf(fileId))
                .claim("purpose", "FILE_DOWNLOAD")
                .claim("fileId", fileId)
                .claim("userId", userId)
                .issuedAt(new Date(nowMillis))
                .expiration(new Date(nowMillis + ttlSeconds * 1000L))
                .signWith(secretKey)
                .compact();
    }

    public Claims parseSignedFileToken(String token) {
        Claims claims = extractClaims(token);
        String purpose = claims.get("purpose", String.class);
        if (!"FILE_DOWNLOAD".equals(purpose)) {
            throw new IllegalArgumentException("Invalid file download token");
        }
        return claims;
    }
}
