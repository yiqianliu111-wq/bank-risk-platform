package com.example.bankrisk.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class DashboardService {
    private final JdbcTemplate jdbcTemplate;

    public DashboardService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public Map<String, Object> summary() {
        return Map.of(
                "transactionCount", count("transaction_flow"),
                "riskEventCount", count("risk_event"),
                "pendingRiskCount", jdbcTemplate.queryForObject("SELECT COUNT(*) FROM risk_event WHERE handle_status = 'PENDING'", Long.class),
                "sqlQueryCount", count("sql_query_log"),
                "totalAmount", jdbcTemplate.queryForObject("SELECT COALESCE(SUM(transaction_amount), 0) FROM transaction_flow", Object.class)
        );
    }

    public Map<String, Object> charts() {
        List<Map<String, Object>> dailyAmount = jdbcTemplate.queryForList("""
                SELECT CAST(transaction_time AS DATE) AS day, SUM(transaction_amount) AS amount, COUNT(*) AS count
                FROM transaction_flow
                GROUP BY CAST(transaction_time AS DATE)
                ORDER BY day
                """);
        List<Map<String, Object>> riskLevel = jdbcTemplate.queryForList("""
                SELECT risk_level, COUNT(*) AS count
                FROM risk_event
                GROUP BY risk_level
                ORDER BY risk_level
                """);
        List<Map<String, Object>> ruleHits = jdbcTemplate.queryForList("""
                SELECT rule_code, COUNT(*) AS count
                FROM risk_event
                GROUP BY rule_code
                ORDER BY count DESC
                """);
        List<Map<String, Object>> highRiskAccounts = jdbcTemplate.queryForList("""
                SELECT payer_account_no AS account_no, COUNT(*) AS count, SUM(transaction_amount) AS amount
                FROM transaction_flow tf
                JOIN risk_event re ON re.transaction_no = tf.transaction_no
                GROUP BY payer_account_no
                ORDER BY count DESC, amount DESC
                LIMIT 8
                """);
        return Map.of(
                "dailyAmount", dailyAmount,
                "riskLevel", riskLevel,
                "ruleHits", ruleHits,
                "highRiskAccounts", highRiskAccounts
        );
    }

    private Long count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }
}
