package com.swapnil.portfolioai.dto;

public record DocumentChunk(
        String chunkId,
        String source,
        int chunkIndex,
        String content
) {
}