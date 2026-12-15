package com.blogapp.auth;

import com.blogapp.models.CustomUserDetails;
import com.blogapp.payloads.JwtAuthResponse;
import com.blogapp.payloads.LoginRequest;
import com.blogapp.utils.JwtUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthenticationService {
    private final AuthenticationManager manager;
    private final JwtUtil tokens;

    public JwtAuthResponse login(LoginRequest request) {
        var credentials = UsernamePasswordAuthenticationToken.unauthenticated(
                request.getUsername(), request.getPassword());
        var principal = (CustomUserDetails) manager.authenticate(credentials).getPrincipal();
        return new JwtAuthResponse("Login successful", tokens.generateToken(principal));
    }

    public void logout() {
        tokens.logout();
    }
}
