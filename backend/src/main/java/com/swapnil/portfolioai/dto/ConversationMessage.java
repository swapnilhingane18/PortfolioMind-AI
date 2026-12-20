package com.swapnil.portfolioai.dto;

import java.time.OffsetDateTime;

public record ConversationMessage(
        long id,
        String role,
        String content,
        OffsetDateTime createdAt
) {
}
