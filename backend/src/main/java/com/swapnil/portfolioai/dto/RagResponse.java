package com.swapnil.portfolioai.dto;

import java.util.List;

public record RagResponse(
        String reply,
        List<SourceReference> sources
) {

    public record SourceReference(
            String source,
            int chunkIndex,
            double similarity
    ) {
    }
}
