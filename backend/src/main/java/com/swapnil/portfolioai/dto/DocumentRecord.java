package com.swapnil.portfolioai.dto;

import java.time.OffsetDateTime;
import java.util.UUID;

public record DocumentRecord(
        UUID id,
        String source,
        String fileName,
        String fileType,
        String fileHash,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt
) {
}
