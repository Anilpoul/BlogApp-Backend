package com.blogapp.filters;

import com.blogapp.utils.JwtUtil;
import com.blogapp.security.CustomUserDetailService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final CustomUserDetailService userDetailsService;

    public JwtAuthenticationFilter(JwtUtil jwtUtil, CustomUserDetailService userDetailsService) {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String authHeader = request.getHeader("Authorization");

        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            chain.doFilter(request, response);
            return;
        }

        try {
            var claims = jwtUtil.parse(authHeader.substring(7));
            var user = (com.blogapp.models.CustomUserDetails) userDetailsService.loadUserByUsername(claims.getSubject());
            if (!Integer.valueOf(user.getId()).equals(claims.get("userId", Integer.class))
                    || !Long.valueOf(user.sessionVersion()).equals(claims.get("session", Long.class))) {
                throw new io.jsonwebtoken.JwtException("Invalid session");
            }
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities()));
        } catch (io.jsonwebtoken.JwtException | IllegalArgumentException |
                 org.springframework.security.core.AuthenticationException ex) {
            SecurityContextHolder.clearContext();
            com.blogapp.exceptions.ApiError.write(response, 401);
            return;
        }
        chain.doFilter(request, response);
    }
}
