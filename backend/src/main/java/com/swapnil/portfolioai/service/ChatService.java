package com.swapnil.portfolioai.service;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ChatService {

    private final ChatClient chatClient;

    public ChatService(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    public String chat(String message) {
        String reply = chatClient.prompt()
                .messages(new UserMessage(message))
                .call()
                .content();

        if (!StringUtils.hasText(reply)) {
            throw new IllegalStateException("The chat model returned no text.");
        }
        return reply;
    }
}
