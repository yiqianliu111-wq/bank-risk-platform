package com.example.bankrisk.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String jwtSecret;
    private Sql sql = new Sql();

    public String getJwtSecret() {
        return jwtSecret;
    }

    public void setJwtSecret(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    public Sql getSql() {
        return sql;
    }

    public void setSql(Sql sql) {
        this.sql = sql;
    }

    public static class Sql {
        private int maxRows = 200;
        private int timeoutSeconds = 5;
        private List<String> allowedTables = new ArrayList<>();

        public int getMaxRows() {
            return maxRows;
        }

        public void setMaxRows(int maxRows) {
            this.maxRows = maxRows;
        }

        public int getTimeoutSeconds() {
            return timeoutSeconds;
        }

        public void setTimeoutSeconds(int timeoutSeconds) {
            this.timeoutSeconds = timeoutSeconds;
        }

        public List<String> getAllowedTables() {
            return allowedTables;
        }

        public void setAllowedTables(List<String> allowedTables) {
            this.allowedTables = allowedTables;
        }
    }
}
