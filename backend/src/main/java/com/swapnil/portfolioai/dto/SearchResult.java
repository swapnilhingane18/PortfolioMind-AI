package com.swapnil.portfolioai.dto;

import java.util.UUID;

public record SearchResult(
        UUID documentId,
        String source,
        int chunkIndex,
        String content,
        double similarity
) {
}
