package com.example.bankrisk.service;

import com.example.bankrisk.dto.AuthDtos.LoginResponse;
import com.example.bankrisk.exception.ApiException;
import com.example.bankrisk.security.JwtService;
import com.example.bankrisk.security.UserPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@Service
public class AuthService {
    private final JdbcTemplate jdbcTemplate;
    private final JwtService jwtService;

    public AuthService(JdbcTemplate jdbcTemplate, JwtService jwtService) {
        this.jdbcTemplate = jdbcTemplate;
        this.jwtService = jwtService;
    }

    public LoginResponse login(String username, String password) {
        UserPrincipal user = jdbcTemplate.query("""
                        SELECT id, username, display_name, role_code
                        FROM app_user
                        WHERE username = ? AND password_hash = ? AND enabled = TRUE
                        """,
                rs -> rs.next()
                        ? new UserPrincipal(rs.getLong("id"), rs.getString("username"), rs.getString("display_name"), rs.getString("role_code"))
                        : null,
                username, sha256(password));
        if (user == null) {
            throw new ApiException(401, "账号或密码错误");
        }
        return new LoginResponse(jwtService.issue(user), user.username(), user.displayName(), user.roleCode());
    }

    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
