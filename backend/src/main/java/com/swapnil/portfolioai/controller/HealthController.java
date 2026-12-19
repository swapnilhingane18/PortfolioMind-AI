package com.swapnil.portfolioai.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api")
public class HealthController {

    private final String chatbotName;

    public HealthController(
            @Value("${chatbot.name}") String chatbotName) {

        this.chatbotName = chatbotName;
    }

    @GetMapping("/health")
    public Map<String, String> healthCheck() {

        return Map.of(
            "status", "UP",
            "application", chatbotName
        );
    }
}