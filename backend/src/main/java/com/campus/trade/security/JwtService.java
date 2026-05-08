package com.campus.trade.security;

import com.campus.trade.model.UserInfo;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import java.security.Key;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Date;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_USER_ID = "userId";
    private static final String CLAIM_PURPOSE = "purpose";
    private static final String PURPOSE_SUPPORT_STREAM = "support-stream";

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.expiration-hours}")
    private long expirationHours;

    @Value("${app.jwt.support-stream-expiration-minutes:5}")
    private long supportStreamExpirationMinutes;

    public String generateToken(UserInfo user) {
        return buildToken(user, Map.of(), expirationHours * 3600);
    }

    public String generateSupportStreamToken(UserInfo user) {
        return buildToken(user, Map.of(CLAIM_PURPOSE, PURPOSE_SUPPORT_STREAM), supportStreamExpirationMinutes * 60);
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public LocalDateTime extractExpiration(String token) {
        return LocalDateTime.ofInstant(parseClaims(token).getExpiration().toInstant(), ZoneId.systemDefault());
    }

    public boolean isTokenValid(String token, UserInfo user) {
        Claims claims = parseClaims(token);
        return isClaimsForUser(claims, user) && claims.getExpiration().after(new Date());
    }

    public boolean isSupportStreamTokenValid(String token, UserInfo user) {
        Claims claims = parseClaims(token);
        return PURPOSE_SUPPORT_STREAM.equals(claims.get(CLAIM_PURPOSE, String.class))
            && isClaimsForUser(claims, user)
            && claims.getExpiration().after(new Date());
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
            .verifyWith((javax.crypto.SecretKey) signingKey())
            .build()
            .parseSignedClaims(token)
            .getPayload();
    }

    private Key signingKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secret));
    }

    private String buildToken(UserInfo user, Map<String, Object> extraClaims, long expirationSeconds) {
        Instant now = Instant.now();
        Map<String, Object> claims = new HashMap<>();
        claims.put(CLAIM_ROLE, user.getRole());
        claims.put(CLAIM_USER_ID, user.getUserId());
        claims.putAll(extraClaims);

        return Jwts.builder()
            .claims(claims)
            .id(UUID.randomUUID().toString())
            .subject(user.getUsername())
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusSeconds(expirationSeconds)))
            .signWith(signingKey())
            .compact();
    }

    private boolean isClaimsForUser(Claims claims, UserInfo user) {
        if (claims == null || user == null || user.getUserId() == null) {
            return false;
        }
        Number tokenUserId = claims.get(CLAIM_USER_ID, Number.class);
        String tokenRole = claims.get(CLAIM_ROLE, String.class);
        return user.getUsername().equals(claims.getSubject())
            && tokenUserId != null
            && user.getUserId().equals(tokenUserId.longValue())
            && user.getRole().equals(tokenRole);
    }
}
