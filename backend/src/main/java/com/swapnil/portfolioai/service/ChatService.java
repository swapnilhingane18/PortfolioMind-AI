package com.swapnil.portfolioai.service;

import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;

@Service
public class ChatService {

    private final AiGenerationService generationService;

    public ChatService(AiGenerationService generationService) {
        this.generationService = generationService;
    }

    public String chat(String message) {

        return generationService.generate(
                new UserMessage(message)
        );
    }
}
