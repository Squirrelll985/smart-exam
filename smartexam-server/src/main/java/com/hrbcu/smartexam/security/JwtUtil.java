package com.hrbcu.smartexam.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;
import java.util.Map;

/**
 * JWT 令牌签发与解析。
 */
@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expireMillis;
    private final String issuer;

    public JwtUtil(@Value("${smartexam.jwt.secret}") String secret,
                   @Value("${smartexam.jwt.expire-hours:12}") long expireHours,
                   @Value("${smartexam.jwt.issuer:smartexam}") String issuer) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireMillis = Duration.ofHours(expireHours).toMillis();
        this.issuer = issuer;
    }

    public String create(Long userId, String username, String name, String role) {
        Date now = new Date();
        return Jwts.builder()
                .issuer(issuer)
                .subject(String.valueOf(userId))
                .claims(Map.of("username", username, "name", name == null ? "" : name, "role", role))
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expireMillis))
                .signWith(key)
                .compact();
    }

    public Claims parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token).getPayload();
    }

    public long getExpireSeconds() {
        return expireMillis / 1000;
    }
}
