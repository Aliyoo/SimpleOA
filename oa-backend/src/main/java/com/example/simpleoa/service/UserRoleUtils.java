package com.example.simpleoa.service;

import com.example.simpleoa.model.User;

public final class UserRoleUtils {

    private UserRoleUtils() {
    }

    public static boolean isAdmin(User user) {
        return user != null && user.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_ADMIN".equals(authority.getAuthority()));
    }
}
