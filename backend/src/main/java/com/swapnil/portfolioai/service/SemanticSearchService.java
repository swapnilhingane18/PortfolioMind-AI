package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.SearchResult;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class SemanticSearchService {

    private final JdbcTemplate jdbcTemplate;
    private final EmbeddingService embeddingService;
    private final String embeddingModel;
    private final int topK;
    private final double similarityThreshold;

    public SemanticSearchService(
            JdbcTemplate jdbcTemplate,
            EmbeddingService embeddingService,
            @Value("${spring.ai.google.genai.embedding.text.model}")
            String embeddingModel,
            @Value("${chatbot.retrieval.top-k:5}")
            int topK,
            @Value("${chatbot.retrieval.similarity-threshold:0.60}")
            double similarityThreshold) {

        Assert.isTrue(
                topK > 0 && topK <= 50,
                "Top K must be between 1 and 50"
        );

        Assert.isTrue(
                similarityThreshold >= -1.0
                && similarityThreshold <= 1.0,
                "Invalid similarity threshold"
        );

        this.jdbcTemplate = jdbcTemplate;
        this.embeddingService = embeddingService;
        this.embeddingModel = embeddingModel;
        this.topK = topK;
        this.similarityThreshold = similarityThreshold;
    }

    public List<SearchResult> search(String question) {
        return retrieve(question, false);
    }

    // The upload editor accepts a single approved profile of at most 20,000 characters.
    List<SearchResult> resumeContext(String question) {
        return retrieve(question, true);
    }

    private List<SearchResult> retrieve(String question, boolean resume) {

        Assert.hasText(question, "Question cannot be blank");

        float[] queryVector = embeddingService.embed(question);

        if (queryVector.length != 768) {
            throw new IllegalStateException(
                    "Query vector dimension mismatch"
            );
        }

        boolean nonZero = false;

        for (float value : queryVector) {
            if (value != 0.0f) {
                nonZero = true;
                break;
            }
        }

        if (!nonZero) {
            throw new IllegalStateException(
                    "Query embedding cannot be a zero vector"
            );
        }

        String vector = Arrays.toString(queryVector);

        // Keep genuine similarity scores for the existing response contract.
        // Preserve document order and never mix another source into the profile.
        if (resume) {
            return jdbcTemplate.query("""
                    SELECT c.document_id, d.source, c.chunk_index, c.content,
                           1 - (c.embedding <=> CAST(? AS vector)) AS similarity
                    FROM document_chunks c JOIN documents d ON d.id = c.document_id
                    WHERE d.source = 'profile.md' AND c.embedding_model = ?
                    ORDER BY c.chunk_index
                    LIMIT 50
                    """, (rs, rowNum) -> new SearchResult(
                        rs.getObject("document_id", UUID.class), rs.getString("source"),
                        rs.getInt("chunk_index"), rs.getString("content"),
                        rs.getDouble("similarity")), vector, embeddingModel);
        }

        String sql = """
                SELECT
                    c.document_id,
                    d.source,
                    c.chunk_index,
                    c.content,
                    1 - (c.embedding <=> CAST(? AS vector))
                        AS similarity
                FROM document_chunks c
                JOIN documents d
                    ON d.id = c.document_id
                WHERE c.embedding_model = ?
                AND 1 - (c.embedding <=> CAST(? AS vector)) >= ?
                ORDER BY c.embedding <=> CAST(? AS vector),
                         c.document_id,
                         c.chunk_index
                LIMIT ?
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new SearchResult(
                        rs.getObject("document_id", UUID.class),
                        rs.getString("source"),
                        rs.getInt("chunk_index"),
                        rs.getString("content"),
                        rs.getDouble("similarity")
                ),
                vector,
                embeddingModel,
                vector,
                similarityThreshold,
                vector,
                topK
        );
    }
}
