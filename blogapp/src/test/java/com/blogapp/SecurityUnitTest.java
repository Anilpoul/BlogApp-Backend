package com.blogapp;

import com.blogapp.models.*;
import com.blogapp.repositories.UserRepo;
import com.blogapp.utils.JwtUtil;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;

class SecurityUnitTest {
    private final byte[] key = new byte[32];
    private final JwtUtil jwt = new JwtUtil(Base64.getEncoder().encodeToString(key), Duration.ofHours(1),
            mock(UserRepo.class));

    @Test void expiredTokensAreRejected() {
        String expired = Jwts.builder().setSubject("test").setExpiration(Date.from(Instant.EPOCH))
                .signWith(Keys.hmacShaKeyFor(key)).compact();
        assertThrows(ExpiredJwtException.class, () -> jwt.parse(expired));
    }

    @Test void distinctLoginsHaveUniqueTokenIds() {
        var user = new User();
        user.setId(1);
        user.setEmail("test@example.org");
        var details = new CustomUserDetails(user);
        assertNotEquals(jwt.parse(jwt.generateToken(details)).getId(), jwt.parse(jwt.generateToken(details)).getId());
    }
}
