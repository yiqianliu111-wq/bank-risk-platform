package com.example.bankrisk.controller;

import com.example.bankrisk.dto.SqlDtos.SqlExecuteRequest;
import com.example.bankrisk.dto.SqlDtos.SqlExecuteResponse;
import com.example.bankrisk.service.SqlQueryService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sql")
public class SqlController {
    private final SqlQueryService sqlQueryService;

    public SqlController(SqlQueryService sqlQueryService) {
        this.sqlQueryService = sqlQueryService;
    }

    @PostMapping("/execute")
    public SqlExecuteResponse execute(@Valid @RequestBody SqlExecuteRequest request) {
        return sqlQueryService.execute(request);
    }
}
