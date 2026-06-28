package com.example.bankrisk.controller;

import com.example.bankrisk.dto.RiskDtos.HandleEventRequest;
import com.example.bankrisk.dto.RiskDtos.RiskEventDto;
import com.example.bankrisk.dto.RiskDtos.RiskRuleDto;
import com.example.bankrisk.dto.RiskDtos.ScanResponse;
import com.example.bankrisk.service.RuleEngineService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/risk")
public class RiskController {
    private final RuleEngineService ruleEngineService;

    public RiskController(RuleEngineService ruleEngineService) {
        this.ruleEngineService = ruleEngineService;
    }

    @GetMapping("/rules")
    public List<RiskRuleDto> rules() {
        return ruleEngineService.rules();
    }

    @PostMapping("/scan")
    public ScanResponse scan() {
        return new ScanResponse(ruleEngineService.scan());
    }

    @GetMapping("/events")
    public List<RiskEventDto> events(@RequestParam(required = false) String status) {
        return ruleEngineService.events(status);
    }

    @PutMapping("/events/{id}/handle")
    public void handle(@PathVariable long id, @Valid @RequestBody HandleEventRequest request) {
        ruleEngineService.handleEvent(id, request.handleStatus(), request.handleComment());
    }
}
