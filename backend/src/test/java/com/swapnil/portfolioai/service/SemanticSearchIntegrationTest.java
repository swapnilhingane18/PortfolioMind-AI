package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.DocumentChunk;
import com.swapnil.portfolioai.dto.SearchResult;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.flyway.enabled=false",
        "chatbot.retrieval.top-k=3",
        "chatbot.retrieval.similarity-threshold=-1.0"
})
@EnabledIfSystemProperty(
        named = "liveSemanticSearch",
        matches = "true"
)
@Transactional
class SemanticSearchIntegrationTest {

    @Autowired
    private SemanticSearchService searchService;

    @Autowired
    private EmbeddingService embeddingService;

    @Autowired
    private VectorStorageService storageService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Value("${spring.ai.google.genai.embedding.text.model}")
    private String embeddingModel;

    @Test
    void shouldRetrieveMostRelevantDocument() {

        // Isolate test data from existing documents
        jdbcTemplate.execute("""
                CREATE TEMP TABLE documents
                (LIKE public.documents INCLUDING ALL)
                ON COMMIT DROP
                """);

        jdbcTemplate.execute("""
                CREATE TEMP TABLE document_chunks
                (LIKE public.document_chunks INCLUDING ALL)
                ON COMMIT DROP
                """);

        List<String> sources = List.of(
                "technical.md",
                "education.md",
                "hobbies.md"
        );

        List<String> contents = List.of(
                "Experienced Java backend developer skilled in "
                + "Spring Boot, REST APIs and PostgreSQL.",

                "Completed a Bachelor of Engineering degree in "
                + "Electronics and Telecommunication Engineering.",

                "Enjoys playing cricket, travelling, photography "
                + "and exploring new places."
        );

        // Generate real Gemini embeddings
        List<float[]> embeddings =
                embeddingService.embedBatch(contents);

        assertEquals(3, embeddings.size());

        // Store test documents
        for (int i = 0; i < contents.size(); i++) {

            String source = sources.get(i);

            DocumentChunk chunk = new DocumentChunk(
                    source + "#0",
                    source,
                    0,
                    contents.get(i)
            );

            storageService.storeDocument(
                    source,
                    source,
                    "md",
                    String.valueOf(i + 1).repeat(64),
                    List.of(chunk),
                    List.of(embeddings.get(i)),
                    embeddingModel
            );
        }

        // Search using natural language
        String question =
                "Which technologies are used for backend development?";

        List<SearchResult> results =
                searchService.search(question);

        assertEquals(3, results.size());

        System.out.println("Question: " + question);

        for (SearchResult result : results) {

            System.out.printf(
                    "Source: %s | Similarity: %.4f%n",
                    result.source(),
                    result.similarity()
            );
        }

        // Verify the most relevant document
        assertEquals(
                "technical.md",
                results.get(0).source()
        );

        // Verify descending similarity ranking
        for (int i = 1; i < results.size(); i++) {

            assertTrue(
                    results.get(i - 1).similarity()
                    >= results.get(i).similarity()
            );
        }

        System.out.println("Semantic search verified");
    }
}
