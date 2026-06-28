package com.example.bankrisk.service;

import com.example.bankrisk.config.AppProperties;
import com.example.bankrisk.exception.ApiException;
import com.example.bankrisk.security.UserPrincipal;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.select.Select;
import net.sf.jsqlparser.util.TablesNamesFinder;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class SqlSecurityService {
    private static final Set<String> SENSITIVE_COLUMNS = Set.of("id_no", "mobile", "account_no", "payer_account_no", "payee_account_no", "counterparty_account");
    private static final Set<String> LOG_TABLES = Set.of("sql_query_log", "operation_log");

    private final Set<String> allowedTables;

    public SqlSecurityService(AppProperties appProperties) {
        this.allowedTables = new HashSet<>(appProperties.getSql().getAllowedTables().stream().map(this::normalize).toList());
    }

    public CheckedSql check(String rawSql, UserPrincipal user) {
        String normalized = rawSql == null ? "" : rawSql.trim();
        if (normalized.isBlank()) {
            throw new ApiException(400, "SQL 不能为空");
        }
        try {
            Statements statements = CCJSqlParserUtil.parseStatements(normalized);
            if (statements.getStatements().size() != 1) {
                throw new ApiException(400, "只允许提交一条 SQL 语句");
            }
            Statement statement = statements.getStatements().getFirst();
            if (!(statement instanceof Select select)) {
                throw new ApiException(400, "只允许执行 SELECT 只读查询");
            }
            Set<String> tables = new HashSet<>();
            for (String table : new TablesNamesFinder().getTables(statement)) {
                tables.add(normalize(table));
            }
            if (tables.isEmpty()) {
                throw new ApiException(400, "查询必须引用至少一张数据表");
            }
            for (String table : tables) {
                if (!allowedTables.contains(table)) {
                    throw new ApiException(403, "无权查询该数据表：" + table);
                }
                if (LOG_TABLES.contains(table) && !(user.isAdmin() || user.isAuditor())) {
                    throw new ApiException(403, "只有系统管理员或审计员可以查询审计日志表");
                }
            }
            boolean containsSensitiveColumn = containsSensitiveColumn(normalized);
            boolean masked = containsSensitiveColumn && !(user.isAdmin() || user.isAuditor());
            if (masked && looksLikeSensitiveFunction(normalized)) {
                throw new ApiException(403, "普通用户不能在函数或表达式中直接使用敏感字段");
            }
            return new CheckedSql(normalized, masked);
        } catch (ApiException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ApiException(400, "SQL 解析失败：" + ex.getMessage());
        }
    }

    public Set<String> sensitiveColumns() {
        return SENSITIVE_COLUMNS;
    }

    private boolean containsSensitiveColumn(String sql) {
        String lower = sql.toLowerCase(Locale.ROOT);
        return SENSITIVE_COLUMNS.stream().anyMatch(col -> lower.matches("(?s).*\\b" + col + "\\b.*"));
    }

    private boolean looksLikeSensitiveFunction(String sql) {
        String lower = sql.toLowerCase(Locale.ROOT);
        return SENSITIVE_COLUMNS.stream().anyMatch(col -> lower.matches("(?s).*[a-z_]+\\s*\\([^)]*\\b" + col + "\\b.*"));
    }

    private String normalize(String value) {
        return value == null ? "" : value.replace("\"", "").toLowerCase(Locale.ROOT);
    }

    public record CheckedSql(String sql, boolean masked) {
    }
}
