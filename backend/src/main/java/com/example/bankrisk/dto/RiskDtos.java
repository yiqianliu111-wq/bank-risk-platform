package com.example.bankrisk.dto;

import jakarta.validation.constraints.NotBlank;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class RiskDtos {
    private RiskDtos() {
    }

    public record RiskRuleDto(
            Long id,
            String ruleCode,
            String ruleName,
            String ruleType,
            String description,
            Boolean enabled,
            String riskLevel,
            Integer riskScore,
            BigDecimal thresholdAmount,
            Integer thresholdCount,
            Integer windowMinutes,
            Integer startHour,
            Integer endHour
    ) {
    }

    public record RiskEventDto(
            Long id,
            String eventNo,
            String transactionNo,
            String ruleCode,
            String riskType,
            String riskLevel,
            Integer riskScore,
            String eventReason,
            String handleStatus,
            String handler,
            LocalDateTime handleTime,
            String handleComment,
            LocalDateTime createdAt
    ) {
    }

    public record HandleEventRequest(@NotBlank(message = "处置状态不能为空") String handleStatus, String handleComment) {
    }

    public record ScanResponse(int createdEvents) {
    }
}
