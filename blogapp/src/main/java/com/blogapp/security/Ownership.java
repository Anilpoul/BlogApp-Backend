package com.blogapp.security;

import com.blogapp.models.CustomUserDetails;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

public final class Ownership {
    private Ownership() {}

    public static boolean canManage(Integer ownerId) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof CustomUserDetails user
                && (Integer.valueOf(user.getId()).equals(ownerId)
                || user.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN")));
    }

    public static Integer readerId() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof CustomUserDetails user
                ? user.getId() : null;
    }

    public static CustomUserDetails current() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof CustomUserDetails user)) {
            throw new AccessDeniedException("Login required");
        }
        return user;
    }

    public static void requireOwnerOrAdmin(Integer ownerId) {
        if (!canManage(ownerId)) {
            throw new AccessDeniedException("Owner or administrator required");
        }
    }
}
