package com.example.bankrisk.security;

public record UserPrincipal(Long id, String username, String displayName, String roleCode) {
    public boolean isAdmin() {
        return "ADMIN".equals(roleCode);
    }

    public boolean isAuditor() {
        return "AUDITOR".equals(roleCode);
    }
}
