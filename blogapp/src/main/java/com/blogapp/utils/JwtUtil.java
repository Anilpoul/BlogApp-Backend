package com.blogapp.utils;

import com.blogapp.models.CustomUserDetails;
import com.blogapp.repositories.UserRepo;
import com.blogapp.security.Ownership;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Component
public class JwtUtil {
    private final SecretKey key;
    private final Duration ttl;
    private final UserRepo users;

    public JwtUtil(@Value("${app.jwt.secret}") String secret,
                   @Value("${app.jwt.ttl}") Duration ttl, UserRepo users) {
        key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(secret));
        if (ttl.isNegative() || ttl.isZero()) throw new IllegalArgumentException("Invalid JWT lifetime");
        this.ttl = ttl;
        this.users = users;
    }

    public String generateToken(UserDetails details) {
        var user = (CustomUserDetails) details;
        Instant now = Instant.now();
        return Jwts.builder().setId(UUID.randomUUID().toString())
                .setSubject(user.getUsername()).claim("userId", user.getId())
                .claim("role", user.getAuthorities().toString()).claim("session", user.sessionVersion())
                .setIssuedAt(Date.from(now)).setExpiration(Date.from(now.plus(ttl)))
                .signWith(key, SignatureAlgorithm.HS256).compact();
    }

    public Claims parse(String token) {
        Claims claims = Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
        if (claims.getExpiration() == null || claims.getSubject() == null
                || !claims.getExpiration().after(new Date())) throw new JwtException("Invalid token");
        return claims;
    }

    @Transactional
    public void logout() {
        var user = users.findById(Ownership.current().getId()).orElseThrow();
        user.setSessionVersion(user.getSessionVersion() + 1);
    }
}
