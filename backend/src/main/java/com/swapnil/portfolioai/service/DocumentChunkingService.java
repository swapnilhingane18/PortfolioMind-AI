package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.DocumentChunk;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@Service
public class DocumentChunkingService {

    private final int chunkSize;
    private final int overlap;

    public DocumentChunkingService(
            @Value("${chatbot.chunking.size:200}") int chunkSize,
            @Value("${chatbot.chunking.overlap:30}") int overlap) {

        Assert.isTrue(chunkSize > 0,
                "Chunk size must be greater than zero");

        Assert.isTrue(overlap >= 0 && overlap < chunkSize,
                "Overlap must be non-negative and smaller than chunk size");

        this.chunkSize = chunkSize;
        this.overlap = overlap;
    }

    public List<DocumentChunk> chunkDocument(
            String source, String content) {

        Assert.hasText(source, "Source must not be blank");
        Assert.hasText(content, "Content must not be blank");

        String[] words = content.strip().split("(?U)\\s+");

        List<DocumentChunk> chunks = new ArrayList<>();

        int start = 0;
        int index = 0;

        while (start < words.length) {

            int end = start + Math.min(
                    chunkSize, words.length - start
            );

            String chunkText = String.join(
                    " ",
                    Arrays.copyOfRange(words, start, end)
            );

            String chunkId = source + "#" + index;

            DocumentChunk chunk = new DocumentChunk(
                    chunkId,
                    source,
                    index,
                    chunkText
            );

            chunks.add(chunk);

            if (end == words.length) {
                break;
            }

            start = end - overlap;
            index++;
        }

        return List.copyOf(chunks);
    }
}