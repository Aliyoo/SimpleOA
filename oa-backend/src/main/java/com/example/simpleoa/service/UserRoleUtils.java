package com.example.simpleoa.service;

import com.example.simpleoa.model.User;

public final class UserRoleUtils {

    private UserRoleUtils() {
    }

    public static boolean isAdmin(User user) {
        return hasAnyRole(user, "ROLE_ADMIN");
    }

    public static boolean hasAnyRole(User user, String... roleNames) {
        if (user == null || roleNames == null || roleNames.length == 0) {
            return false;
        }
        for (String roleName : roleNames) {
            if (roleName == null || roleName.isBlank()) {
                continue;
            }
            String expected = normalizeRoleName(roleName);
            if (user.getRoles() != null && user.getRoles().stream()
                    .anyMatch(role -> role != null && expected.equals(normalizeRoleName(role.getName())))) {
                return true;
            }
            if (user.getAuthorities() != null && user.getAuthorities().stream()
                    .anyMatch(authority -> authority != null && expected.equals(normalizeRoleName(authority.getAuthority())))) {
                return true;
            }
        }
        return false;
    }

    private static String normalizeRoleName(String roleName) {
        String trimmed = roleName.trim();
        return trimmed.startsWith("ROLE_") ? trimmed : "ROLE_" + trimmed;
    }
}
