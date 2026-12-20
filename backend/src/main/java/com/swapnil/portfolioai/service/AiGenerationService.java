package com.swapnil.portfolioai.service;

import com.google.genai.errors.ApiException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.util.Set;

@Service
public class AiGenerationService {

    private static final Logger log =
            LoggerFactory.getLogger(AiGenerationService.class);

    private static final Set<Integer> FALLBACK_STATUS_CODES =
            Set.of(500, 502, 503, 504);

    private final ChatClient chatClient;
    private final boolean fallbackEnabled;
    private final String fallbackModel;

    public AiGenerationService(
            ChatClient.Builder builder,
            @Value("${spring.ai.google.genai.chat.model}")
            String primaryModel,
            @Value("${AI_FALLBACK_ENABLED:false}")
            boolean fallbackEnabled,
            @Value("${AI_FALLBACK_MODEL:}")
            String fallbackModel) {

        Assert.hasText(primaryModel,
                "Primary model is required");

        if (fallbackEnabled) {

            Assert.hasText(fallbackModel,
                    "Fallback model is required");

            Assert.isTrue(
                    !primaryModel.strip().equals(fallbackModel.strip()),
                    "Primary and fallback models must be different"
            );
        }

        this.chatClient = builder.build();
        this.fallbackEnabled = fallbackEnabled;
        this.fallbackModel = fallbackModel.strip();
    }

    public String generate(Message... messages) {

        Assert.notEmpty(messages,
                "At least one message is required");

        Assert.noNullElements(messages,
                "Messages cannot contain null values");

        try {

            return validateReply(
                    chatClient.prompt()
                            .messages(messages)
                            .call()
                            .content()
            );

        } catch (RuntimeException ex) {

            if (!fallbackEnabled || !isFallbackEligible(ex)) {
                throw ex;
            }

            log.warn(
                    "Primary AI model unavailable. Switching to fallback model."
            );

            return validateReply(
                    chatClient.prompt()
                            .options(ChatOptions.builder()
                                    .model(fallbackModel))
                            .messages(messages)
                            .call()
                            .content()
            );
        }
    }

    private boolean isFallbackEligible(Throwable exception) {

        Throwable cause = exception;

        while (cause != null) {

            if (cause instanceof ApiException apiException) {
                return FALLBACK_STATUS_CODES.contains(
                        apiException.code()
                );
            }

            cause = cause.getCause();
        }

        return false;
    }

    private String validateReply(String reply) {

        if (!StringUtils.hasText(reply)) {
            throw new IllegalStateException(
                    "The AI model returned no text."
            );
        }

        return reply.strip();
    }
}
