package com.swapnil.portfolioai.dto;

import java.util.UUID;

public record ConversationSession(
        UUID conversationId,
        String ownerToken
) {

    @Override
    public String toString() {
        return "ConversationSession[conversationId="
                + conversationId
                + ", ownerToken=REDACTED]";
    }
}
