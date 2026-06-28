package com.example.bankrisk.service;

import com.example.bankrisk.dto.RiskDtos.RiskEventDto;
import com.example.bankrisk.dto.RiskDtos.RiskRuleDto;
import com.example.bankrisk.exception.ApiException;
import com.example.bankrisk.security.AuthContext;
import com.example.bankrisk.security.UserPrincipal;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RuleEngineService {
    private final JdbcTemplate jdbcTemplate;
    private final AuditService auditService;

    public RuleEngineService(JdbcTemplate jdbcTemplate, AuditService auditService) {
        this.jdbcTemplate = jdbcTemplate;
        this.auditService = auditService;
    }

    public List<RiskRuleDto> rules() {
        return jdbcTemplate.query("""
                SELECT id, rule_code, rule_name, rule_type, description, enabled, risk_level, risk_score,
                       threshold_amount, threshold_count, window_minutes, start_hour, end_hour
                FROM risk_rule
                ORDER BY id
                """, (rs, rowNum) -> mapRule(rs));
    }

    public List<RiskEventDto> events(String status) {
        String sql = """
                SELECT id, event_no, transaction_no, rule_code, risk_type, risk_level, risk_score,
                       event_reason, handle_status, handler, handle_time, handle_comment, created_at
                FROM risk_event
                """;
        List<Object> args = new ArrayList<>();
        if (status != null && !status.isBlank()) {
            sql += " WHERE handle_status = ?";
            args.add(status);
        }
        sql += " ORDER BY created_at DESC, id DESC LIMIT 200";
        return jdbcTemplate.query(sql, (rs, rowNum) -> mapEvent(rs), args.toArray());
    }

    public int scan() {
        UserPrincipal user = AuthContext.current();
        List<RiskRuleDto> enabledRules = rules().stream().filter(RiskRuleDto::enabled).toList();
        List<TransactionRow> transactions = loadTransactions();
        List<String> blacklist = jdbcTemplate.queryForList(
                "SELECT account_no FROM blacklist_account WHERE active = TRUE", String.class);
        int created = 0;
        for (RiskRuleDto rule : enabledRules) {
            switch (rule.ruleCode()) {
                case "LARGE_AMOUNT" -> {
                    for (TransactionRow tx : transactions) {
                        if (tx.amount().compareTo(defaultAmount(rule, "50000")) >= 0) {
                            created += createEvent(tx, rule, "单笔交易金额达到大额阈值：" + defaultAmount(rule, "50000"));
                        }
                    }
                }
                case "HIGH_FREQUENCY" -> created += highFrequency(transactions, rule);
                case "NIGHT_TRANSFER" -> {
                    for (TransactionRow tx : transactions) {
                        int hour = tx.transactionTime().getHour();
                        if (hour >= defaultInt(rule.startHour(), 22) || hour <= defaultInt(rule.endHour(), 5)) {
                            created += createEvent(tx, rule, "交易发生在夜间风险时段");
                        }
                    }
                }
                case "NEW_ACCOUNT_LARGE" -> created += newAccountLarge(transactions, rule);
                case "BLACKLIST_HIT" -> {
                    for (TransactionRow tx : transactions) {
                        if (blacklist.contains(tx.payerAccountNo()) || blacklist.contains(tx.payeeAccountNo())) {
                            created += createEvent(tx, rule, "付款方或收款方命中黑名单账户");
                        }
                    }
                }
                default -> {
                    // 未识别的规则编码按草稿处理，不参与扫描。
                }
            }
        }
        auditService.operation(user, "扫描风控规则", "风控规则", null, "新增风险事件 " + created + " 条");
        return created;
    }

    public void handleEvent(long id, String status, String comment) {
        if (!List.of("PENDING", "CONFIRMED", "FALSE_POSITIVE", "CLOSED").contains(status)) {
            throw new ApiException(400, "风险事件处置状态不合法");
        }
        UserPrincipal user = AuthContext.current();
        int updated = jdbcTemplate.update("""
                UPDATE risk_event
                SET handle_status = ?, handler = ?, handle_time = CURRENT_TIMESTAMP, handle_comment = ?
                WHERE id = ?
                """, status, user.username(), comment, id);
        if (updated == 0) {
            throw new ApiException(404, "风险事件不存在");
        }
        auditService.operation(user, "处置风险事件", "风险事件", String.valueOf(id), statusText(status) + "：" + comment);
    }

    private int highFrequency(List<TransactionRow> transactions, RiskRuleDto rule) {
        int created = 0;
        int thresholdCount = defaultInt(rule.thresholdCount(), 5);
        int windowMinutes = defaultInt(rule.windowMinutes(), 10);
        Map<String, List<TransactionRow>> byPayer = transactions.stream()
                .sorted(Comparator.comparing(TransactionRow::transactionTime))
                .collect(Collectors.groupingBy(TransactionRow::payerAccountNo));
        for (List<TransactionRow> rows : byPayer.values()) {
            for (TransactionRow tx : rows) {
                LocalDateTime windowStart = tx.transactionTime().minusMinutes(windowMinutes);
                long count = rows.stream()
                        .filter(candidate -> !candidate.transactionTime().isBefore(windowStart)
                                && !candidate.transactionTime().isAfter(tx.transactionTime()))
                        .count();
                if (count >= thresholdCount) {
                    created += createEvent(tx, rule, "同一付款账户在 " + windowMinutes + " 分钟内发生 " + count + " 笔转账");
                }
            }
        }
        return created;
    }

    private int newAccountLarge(List<TransactionRow> transactions, RiskRuleDto rule) {
        int created = 0;
        for (TransactionRow tx : transactions) {
            LocalDate openDate = jdbcTemplate.query("""
                            SELECT open_date FROM account_info WHERE account_no = ?
                            """,
                    rs -> rs.next() ? rs.getObject("open_date", LocalDate.class) : null,
                    tx.payerAccountNo());
            if (openDate != null
                    && !openDate.isBefore(tx.transactionTime().toLocalDate().minusDays(30))
                    && tx.amount().compareTo(defaultAmount(rule, "30000")) >= 0) {
                created += createEvent(tx, rule, "开户 30 天内账户发生大额转出");
            }
        }
        return created;
    }

    private String statusText(String status) {
        return switch (status) {
            case "PENDING" -> "待处理";
            case "CONFIRMED" -> "已确认";
            case "FALSE_POSITIVE" -> "误报";
            case "CLOSED" -> "已关闭";
            default -> status;
        };
    }

    private int createEvent(TransactionRow tx, RiskRuleDto rule, String reason) {
        int exists = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM risk_event WHERE transaction_no = ? AND rule_code = ?
                """, Integer.class, tx.transactionNo(), rule.ruleCode());
        if (exists > 0) {
            return 0;
        }
        jdbcTemplate.update("""
                INSERT INTO risk_event(event_no, transaction_id, transaction_no, rule_id, rule_code, risk_type,
                                       risk_level, risk_score, event_reason, handle_status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING')
                """,
                "RE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                tx.id(), tx.transactionNo(), rule.id(), rule.ruleCode(), rule.ruleType(),
                rule.riskLevel(), rule.riskScore(), reason);
        return 1;
    }

    private List<TransactionRow> loadTransactions() {
        return jdbcTemplate.query("""
                SELECT id, transaction_no, payer_account_no, payee_account_no, transaction_amount, transaction_time
                FROM transaction_flow
                WHERE trans_status = 'SUCCESS'
                ORDER BY transaction_time
                """, (rs, rowNum) -> new TransactionRow(
                rs.getLong("id"),
                rs.getString("transaction_no"),
                rs.getString("payer_account_no"),
                rs.getString("payee_account_no"),
                rs.getBigDecimal("transaction_amount"),
                rs.getObject("transaction_time", LocalDateTime.class)
        ));
    }

    private RiskRuleDto mapRule(ResultSet rs) throws SQLException {
        return new RiskRuleDto(
                rs.getLong("id"),
                rs.getString("rule_code"),
                rs.getString("rule_name"),
                rs.getString("rule_type"),
                rs.getString("description"),
                rs.getBoolean("enabled"),
                rs.getString("risk_level"),
                rs.getInt("risk_score"),
                rs.getBigDecimal("threshold_amount"),
                (Integer) rs.getObject("threshold_count"),
                (Integer) rs.getObject("window_minutes"),
                (Integer) rs.getObject("start_hour"),
                (Integer) rs.getObject("end_hour")
        );
    }

    private RiskEventDto mapEvent(ResultSet rs) throws SQLException {
        return new RiskEventDto(
                rs.getLong("id"),
                rs.getString("event_no"),
                rs.getString("transaction_no"),
                rs.getString("rule_code"),
                rs.getString("risk_type"),
                rs.getString("risk_level"),
                rs.getInt("risk_score"),
                rs.getString("event_reason"),
                rs.getString("handle_status"),
                rs.getString("handler"),
                rs.getObject("handle_time", LocalDateTime.class),
                rs.getString("handle_comment"),
                rs.getObject("created_at", LocalDateTime.class)
        );
    }

    private BigDecimal defaultAmount(RiskRuleDto rule, String fallback) {
        return rule.thresholdAmount() == null ? new BigDecimal(fallback) : rule.thresholdAmount();
    }

    private int defaultInt(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private record TransactionRow(Long id, String transactionNo, String payerAccountNo,
                                  String payeeAccountNo, BigDecimal amount, LocalDateTime transactionTime) {
    }
}
