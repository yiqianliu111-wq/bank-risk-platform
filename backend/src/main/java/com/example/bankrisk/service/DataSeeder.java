package com.example.bankrisk.service;

import org.springframework.boot.CommandLineRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Random;

@Component
public class DataSeeder implements CommandLineRunner {
    private final JdbcTemplate jdbcTemplate;

    public DataSeeder(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(String... args) {
        resetDemoDataIfNeeded();
        seedUsers();
        seedCustomersAndAccounts();
        seedRules();
        seedTransactions();
        seedBlacklist();
    }

    private void resetDemoDataIfNeeded() {
        if (count("customer_info") == 0) {
            return;
        }
        Long oldEnglishRows = jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM customer_info
                WHERE customer_name IN ('Sunrise Trading Ltd', 'North Star Supply Co')
                """, Long.class);
        if (oldEnglishRows == null || oldEnglishRows == 0) {
            return;
        }
        jdbcTemplate.update("DELETE FROM risk_event");
        jdbcTemplate.update("DELETE FROM transaction_flow");
        jdbcTemplate.update("DELETE FROM blacklist_account");
        jdbcTemplate.update("DELETE FROM risk_rule");
        jdbcTemplate.update("DELETE FROM account_info");
        jdbcTemplate.update("DELETE FROM customer_info");
    }

    private void seedUsers() {
        if (count("app_user") > 0) {
            return;
        }
        insertUser("admin", "admin123", "系统管理员", "ADMIN");
        insertUser("analyst", "analyst123", "数据分析员", "ANALYST");
        insertUser("risk", "risk123", "风控专员", "RISK");
        insertUser("auditor", "auditor123", "审计员", "AUDITOR");
    }

    private void insertUser(String username, String password, String displayName, String role) {
        jdbcTemplate.update("""
                INSERT INTO app_user(username, password_hash, display_name, role_code)
                VALUES (?, ?, ?, ?)
                """, username, AuthService.sha256(password), displayName, role);
    }

    private void seedCustomersAndAccounts() {
        if (count("customer_info") > 0) {
            return;
        }
        List<String> names = List.of("张明", "李娜", "王强", "赵敏", "陈磊", "刘洋", "周倩", "吴迪", "郑洁", "黄凯", "晨曦贸易有限公司", "北辰供应链有限公司");
        for (int i = 0; i < names.size(); i++) {
            String customerNo = "C" + String.format("%05d", i + 1);
            String customerType = i >= 10 ? "CORP" : "PERSON";
            String riskLevel = switch (i % 4) {
                case 0 -> "LOW";
                case 1 -> "MEDIUM";
                case 2 -> "HIGH";
                default -> "LOW";
            };
            LocalDate openDate = LocalDate.now().minusDays(120L - i * 7L);
            jdbcTemplate.update("""
                    INSERT INTO customer_info(customer_no, customer_name, customer_type, risk_level, id_type, id_no, mobile, open_date)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, customerNo, names.get(i), customerType, riskLevel, "ID_CARD",
                    "3201001990" + String.format("%08d", 1000 + i),
                    "1380000" + String.format("%04d", i), openDate);
            Long customerId = jdbcTemplate.queryForObject("SELECT id FROM customer_info WHERE customer_no = ?", Long.class, customerNo);
            String accountNo = "62220088" + String.format("%08d", i + 1);
            jdbcTemplate.update("""
                    INSERT INTO account_info(account_no, customer_id, account_type, account_status, account_open_channel, open_date, balance)
                    VALUES (?, ?, ?, 'NORMAL', ?, ?, ?)
                    """, accountNo, customerId, customerType.equals("CORP") ? "CORP_SETTLEMENT" : "DEBIT",
                    i % 2 == 0 ? "MOBILE_BANK" : "BRANCH", openDate, new BigDecimal("100000.00").add(BigDecimal.valueOf(i * 8888L)));
        }
    }

    private void seedRules() {
        if (count("risk_rule") > 0) {
            return;
        }
        insertRule("LARGE_AMOUNT", "单笔大额交易", "AMOUNT", "单笔交易金额超过阈值后生成风险事件", "HIGH", 80, "50000", null, null, null, null);
        insertRule("HIGH_FREQUENCY", "短时高频转账", "FREQUENCY", "同一付款账户在滑动时间窗口内转账次数超过阈值", "MEDIUM", 60, null, 5, 10, null, null);
        insertRule("NIGHT_TRANSFER", "夜间异常交易", "TIME_WINDOW", "交易发生在夜间风险窗口", "MEDIUM", 45, null, null, null, 22, 5);
        insertRule("NEW_ACCOUNT_LARGE", "新户大额转账", "ACCOUNT_AGE", "开户 30 天内账户发生大额转出", "HIGH", 75, "30000", null, null, null, null);
        insertRule("BLACKLIST_HIT", "黑名单账户命中", "BLACKLIST", "付款方或收款方命中黑名单账户", "HIGH", 95, null, null, null, null, null);
    }

    private void insertRule(String code, String name, String type, String desc, String level, int score,
                            String amount, Integer count, Integer window, Integer startHour, Integer endHour) {
        jdbcTemplate.update("""
                INSERT INTO risk_rule(rule_code, rule_name, rule_type, description, enabled, risk_level, risk_score,
                                      threshold_amount, threshold_count, window_minutes, start_hour, end_hour)
                VALUES (?, ?, ?, ?, TRUE, ?, ?, ?, ?, ?, ?, ?)
                """, code, name, type, desc, level, score,
                amount == null ? null : new BigDecimal(amount), count, window, startHour, endHour);
    }

    private void seedTransactions() {
        if (count("transaction_flow") > 0) {
            return;
        }
        List<String> accounts = jdbcTemplate.queryForList("SELECT account_no FROM account_info ORDER BY id", String.class);
        Random random = new Random(42);
        LocalDateTime base = LocalDateTime.now().minusDays(12);
        for (int i = 0; i < 160; i++) {
            String payer = accounts.get(random.nextInt(accounts.size()));
            String payee = accounts.get(random.nextInt(accounts.size()));
            if (payer.equals(payee)) {
                payee = accounts.get((accounts.indexOf(payee) + 1) % accounts.size());
            }
            BigDecimal amount = BigDecimal.valueOf(800 + random.nextInt(18000));
            LocalDateTime time = base.plusHours(i * 2L).plusMinutes(random.nextInt(45));
            insertTransaction(i + 1, payer, payee, amount, time, random);
        }
        String focus = accounts.get(2);
        for (int i = 0; i < 6; i++) {
            insertTransaction(1000 + i, focus, accounts.get((i + 4) % accounts.size()), new BigDecimal("8800.00"),
                    LocalDateTime.now().minusHours(3).plusMinutes(i), random);
        }
        insertTransaction(2001, accounts.get(4), accounts.get(7), new BigDecimal("120000.00"),
                LocalDateTime.now().minusDays(1).withHour(23).withMinute(35), random);
        insertTransaction(2002, accounts.get(10), accounts.get(1), new BigDecimal("65000.00"),
                LocalDateTime.now().minusDays(2).withHour(1).withMinute(12), random);
    }

    private void insertTransaction(int id, String payer, String payee, BigDecimal amount, LocalDateTime time, Random random) {
        jdbcTemplate.update("""
                INSERT INTO transaction_flow(transaction_no, payer_account_no, payee_account_no, counterparty_account,
                                             transaction_amount, transaction_type, transaction_time, trans_channel,
                                             location, device_id, ip_address, trans_status, remark)
                VALUES (?, ?, ?, ?, ?, 'TRANSFER', ?, ?, ?, ?, ?, 'SUCCESS', ?)
                """,
                "TX" + String.format("%08d", id), payer, payee, payee, amount, time,
                List.of("MOBILE_BANK", "ONLINE_BANK", "ATM", "BRANCH").get(random.nextInt(4)),
                List.of("南京", "上海", "北京", "杭州").get(random.nextInt(4)),
                "DEV-" + (1000 + random.nextInt(20)),
                "10.0." + random.nextInt(8) + "." + random.nextInt(240),
                id >= 1000 ? "内置风险交易样例" : "模拟正常转账");
    }

    private void seedBlacklist() {
        if (count("blacklist_account") > 0) {
            return;
        }
        String account = jdbcTemplate.queryForObject("SELECT account_no FROM account_info ORDER BY id LIMIT 1", String.class);
        jdbcTemplate.update("""
                INSERT INTO blacklist_account(account_no, list_type, reason)
                VALUES (?, '反洗钱关注名单', '用于验证黑名单命中规则的演示账户')
                """, account);
    }

    private long count(String table) {
        return jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table, Long.class);
    }
}
