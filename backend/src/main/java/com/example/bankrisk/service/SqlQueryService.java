package com.example.bankrisk.service;

import com.example.bankrisk.config.AppProperties;
import com.example.bankrisk.dto.SqlDtos.SqlExecuteRequest;
import com.example.bankrisk.dto.SqlDtos.SqlExecuteResponse;
import com.example.bankrisk.exception.ApiException;
import com.example.bankrisk.security.AuthContext;
import com.example.bankrisk.security.UserPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class SqlQueryService {
    private final JdbcTemplate jdbcTemplate;
    private final SqlSecurityService securityService;
    private final AuditService auditService;
    private final int maxRows;
    private final int timeoutSeconds;

    public SqlQueryService(JdbcTemplate jdbcTemplate,
                           SqlSecurityService securityService,
                           AuditService auditService,
                           AppProperties appProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.securityService = securityService;
        this.auditService = auditService;
        this.maxRows = appProperties.getSql().getMaxRows();
        this.timeoutSeconds = appProperties.getSql().getTimeoutSeconds();
    }

    public SqlExecuteResponse execute(SqlExecuteRequest request) {
        UserPrincipal user = AuthContext.current();
        long start = System.currentTimeMillis();
        SqlSecurityService.CheckedSql checked;
        try {
            checked = securityService.check(request.sql(), user);
        } catch (ApiException ex) {
            auditService.sqlLog(user, request.sql(), null, false, ex.getMessage(), null, null);
            throw ex;
        }
        int page = Math.max(request.page() == null ? 1 : request.page(), 1);
        int size = Math.min(Math.max(request.size() == null ? 50 : request.size(), 1), maxRows);
        int offset = (page - 1) * size;
        String pagedSql = "SELECT * FROM (" + checked.sql() + ") secure_query LIMIT " + size + " OFFSET " + offset;
        try {
            jdbcTemplate.setQueryTimeout(timeoutSeconds);
            QueryResult result = jdbcTemplate.query(pagedSql, rs -> {
                ResultSetMetaData meta = rs.getMetaData();
                List<String> columns = new ArrayList<>();
                for (int i = 1; i <= meta.getColumnCount(); i++) {
                    columns.add(meta.getColumnLabel(i));
                }
                List<Map<String, Object>> rows = new ArrayList<>();
                boolean hasSensitiveLabels = columns.stream().anyMatch(this::isSensitive);
                boolean resultMasked = false;
                while (rs.next()) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    for (String column : columns) {
                        Object value = rs.getObject(column);
                        boolean maskColumn = shouldMaskColumn(user, column, checked.masked(), hasSensitiveLabels);
                        if (maskColumn) {
                            resultMasked = true;
                        }
                        row.put(column, maskColumn ? mask(value) : value);
                    }
                    rows.add(row);
                }
                return new QueryResult(columns, rows, resultMasked);
            });
            long elapsed = System.currentTimeMillis() - start;
            auditService.sqlLog(user, request.sql(), pagedSql, true, null, result.rows().size(), elapsed);
            return new SqlExecuteResponse(result.columns(), result.rows(), page, size, result.rows().size(), elapsed, result.masked());
        } catch (Exception ex) {
            long elapsed = System.currentTimeMillis() - start;
            auditService.sqlLog(user, request.sql(), pagedSql, false, ex.getMessage(), null, elapsed);
            throw new ApiException(400, "查询执行失败：" + ex.getMessage());
        }
    }

    private boolean isSensitive(String column) {
        String normalized = column.toLowerCase(Locale.ROOT);
        Set<String> sensitiveColumns = securityService.sensitiveColumns();
        return sensitiveColumns.contains(normalized) || normalized.contains("account");
    }

    private boolean shouldMaskColumn(UserPrincipal user, String column, boolean queryContainsSensitiveColumn, boolean hasSensitiveLabels) {
        if (user.isAdmin() || user.isAuditor()) {
            return false;
        }
        if (isSensitive(column)) {
            return true;
        }
        // 敏感字段如果被别名隐藏，保守脱敏，避免原始值泄漏。
        return queryContainsSensitiveColumn && !hasSensitiveLabels;
    }

    private String mask(Object value) {
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value);
        if (text.length() <= 4) {
            return "****";
        }
        return text.substring(0, Math.min(3, text.length())) + "****" + text.substring(text.length() - 4);
    }

    private record QueryResult(List<String> columns, List<Map<String, Object>> rows, boolean masked) {
    }
}
