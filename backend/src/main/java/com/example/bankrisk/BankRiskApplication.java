package com.example.bankrisk;

import com.example.bankrisk.config.AppProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@EnableConfigurationProperties(AppProperties.class)
public class BankRiskApplication {
    public static void main(String[] args) {
        SpringApplication.run(BankRiskApplication.class, args);
    }
}
