package com.swapnil.portfolioai.controller;

import com.swapnil.portfolioai.service.DatabaseHealthService;
import com.swapnil.portfolioai.service.DatabaseHealthService.VectorStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final String chatbotName;
    private final DatabaseHealthService databaseHealthService;

    public HealthController(
            @Value("${chatbot.name}") String chatbotName,
            DatabaseHealthService databaseHealthService) {
        this.chatbotName = chatbotName;
        this.databaseHealthService = databaseHealthService;
    }

    @GetMapping("/health")
    public Map<String, String> healthCheck() {

        return Map.of(
            "status", "UP",
            "application", chatbotName
        );
    }

    @GetMapping("/health/database")
    public ResponseEntity<Map<String, String>> databaseHealth() {
        VectorStatus vector = databaseHealthService.checkVector();
        boolean healthy = vector == VectorStatus.ENABLED;
        return ResponseEntity.status(healthy ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
                .body(Map.of("status", healthy ? "UP" : "DOWN", "pgvector", vector.name()));
    }
}
