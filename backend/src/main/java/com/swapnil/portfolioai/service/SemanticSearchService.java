package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.SearchResult;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
public class SemanticSearchService {

    static final int MAX_PROFILE_CHUNKS = 100;
    static final int MAX_RETRIEVED_CHARACTERS = 40_000;

    private static final RowMapper<SearchResult> RESULT = (rs, rowNum) -> new SearchResult(
            rs.getObject("document_id", UUID.class),
            rs.getString("source"),
            rs.getInt("chunk_index"),
            rs.getString("content"),
            rs.getDouble("similarity"));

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
        Assert.hasText(question, "Question cannot be blank");
        String vector = queryVector(question);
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
                RESULT,
                vector,
                embeddingModel,
                vector,
                similarityThreshold,
                vector,
                topK
        );
    }

    // Short questions such as "cgpa" may score poorly. Return the approved
    // profile in reading order with real scores, including low-scoring passages.
    List<SearchResult> resumeContext(String question) {
        Assert.hasText(question, "Question cannot be blank");
        // A fresh install should not send visitor questions to an embedding
        // provider until an owner has published a searchable profile.
        Boolean published = jdbcTemplate.queryForObject("""
                SELECT EXISTS (
                    SELECT 1 FROM document_chunks c JOIN documents d ON d.id = c.document_id
                    WHERE d.source = 'profile.md' AND c.embedding_model = ?
                )
                """, Boolean.class, embeddingModel);
        if (!Boolean.TRUE.equals(published)) {
            return List.of();
        }

        var results = jdbcTemplate.query("""
                SELECT c.document_id, d.source, c.chunk_index, c.content,
                       1 - (c.embedding <=> CAST(? AS vector)) AS similarity
                FROM document_chunks c JOIN documents d ON d.id = c.document_id
                WHERE d.source = 'profile.md' AND c.embedding_model = ?
                ORDER BY c.chunk_index
                LIMIT ?
                """, RESULT, queryVector(question), embeddingModel, MAX_PROFILE_CHUNKS + 1);
        if (results.size() > MAX_PROFILE_CHUNKS) {
            throw new IllegalStateException("Profile exceeds the supported passage count");
        }
        return results;
    }

    private String queryVector(String question) {
        float[] vector = embeddingService.embed(question);
        if (vector.length != 768) {
            throw new IllegalStateException("Query vector dimension mismatch");
        }
        return Arrays.toString(vector);
    }
}
