package com.example.bankrisk.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.Map;

public final class SqlDtos {
    private SqlDtos() {
    }

    public record SqlExecuteRequest(@NotBlank(message = "SQL 不能为空") String sql, Integer page, Integer size) {
    }

    public record SqlExecuteResponse(
            List<String> columns,
            List<Map<String, Object>> rows,
            int page,
            int size,
            int returnedRows,
            long elapsedMs,
            boolean masked
    ) {
    }
}
