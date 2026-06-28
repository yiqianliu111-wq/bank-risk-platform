package com.example.bankrisk.dto;

import jakarta.validation.constraints.NotBlank;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank(message = "账号不能为空") String username,
            @NotBlank(message = "密码不能为空") String password
    ) {
    }

    public record LoginResponse(String token, String username, String displayName, String roleCode) {
    }
}
