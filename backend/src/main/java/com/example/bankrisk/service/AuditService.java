package com.example.bankrisk.service;

import com.example.bankrisk.security.UserPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class AuditService {
    private final JdbcTemplate jdbcTemplate;

    public AuditService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void operation(UserPrincipal user, String action, String targetType, String targetId, String detail) {
        jdbcTemplate.update("""
                INSERT INTO operation_log(username, role_code, action, target_type, target_id, detail)
                VALUES (?, ?, ?, ?, ?, ?)
                """, user.username(), user.roleCode(), action, targetType, targetId, detail);
    }

    public void sqlLog(UserPrincipal user, String rawSql, String normalizedSql, boolean success,
                       String rejectedReason, Integer returnedRows, Long elapsedMs) {
        jdbcTemplate.update("""
                INSERT INTO sql_query_log(username, role_code, raw_sql, normalized_sql, success, rejected_reason, returned_rows, elapsed_ms)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """, user.username(), user.roleCode(), rawSql, normalizedSql, success, rejectedReason, returnedRows, elapsedMs);
    }
}
