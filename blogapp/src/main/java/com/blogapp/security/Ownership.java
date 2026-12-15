package com.blogapp.security;

import com.blogapp.models.CustomUserDetails;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

public final class Ownership {
    private Ownership() {}

    public static CustomUserDetails current() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof CustomUserDetails user)) {
            throw new AccessDeniedException("Login required");
        }
        return user;
    }

    public static void requireOwnerOrAdmin(Integer ownerId) {
        var user = current();
        if (!Integer.valueOf(user.getId()).equals(ownerId)
                && user.getAuthorities().stream().noneMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))) {
            throw new AccessDeniedException("Owner or administrator required");
        }
    }
}
