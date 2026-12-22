package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.ConversationMessage;

import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.util.List;
import java.util.regex.Pattern;

@Service
public class ContextualQueryService {

    private static final int MAX_CONTEXT_MESSAGES = 4;

    private static final int MAX_CONTEXT_CHARS = 1200;

    private static final Pattern FOLLOW_UP_PATTERN =
            Pattern.compile(
                    "\\b(he|she|his|her|him|they|their|them|it|its|"
                    + "this|that|these|those|first one|second one|"
                    + "previous|above|more details|tell me more|"
                    + "what about|which one|explain further)\\b",
                    Pattern.CASE_INSENSITIVE
            );

    public String buildQuery(
            String question,
            List<ConversationMessage> history) {

        Assert.hasText(question, "Question cannot be blank");

        String currentQuestion = question.strip();

        if (history == null || history.isEmpty()) {
            return currentQuestion;
        }

        if (!isFollowUp(currentQuestion)) {
            return currentQuestion;
        }

        StringBuilder context = new StringBuilder();

        int start = Math.max(
                0,
                history.size() - MAX_CONTEXT_MESSAGES
        );

        for (int i = history.size() - 1; i >= start; i--) {

            ConversationMessage message = history.get(i);

            if (message == null
                    || message.content() == null
                    || message.content().isBlank()) {
                continue;
            }

            String content = message.content().strip();

            int remaining = MAX_CONTEXT_CHARS - context.length();

            if (remaining <= 1) {
                break;
            }

            if (content.length() >= remaining) {
                int end = remaining - 1;
                if (Character.isHighSurrogate(content.charAt(end - 1))) {
                    end--;
                }
                content = content.substring(0, end);
            }

            context.insert(0, content + "\n");
        }

        if (context.isEmpty()) {
            return currentQuestion;
        }

        return currentQuestion
                + "\nPrevious conversation:\n"
                + context.toString().strip();
    }

    public boolean isFollowUp(String question) {

        return question != null
                && FOLLOW_UP_PATTERN.matcher(question).find();
    }
}
