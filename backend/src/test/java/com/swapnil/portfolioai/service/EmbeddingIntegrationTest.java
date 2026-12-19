package com.swapnil.portfolioai.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiEmbeddingConnectionAutoConfiguration;
import org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiTextEmbeddingAutoConfiguration;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfSystemProperty(named = "liveEmbeddings", matches = "true")
@EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".*\\S.*")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "logging.level.root=OFF", classes = {
        EmbeddingService.class,
        GoogleGenAiEmbeddingConnectionAutoConfiguration.class,
        GoogleGenAiTextEmbeddingAutoConfiguration.class
})
class EmbeddingIntegrationTest {

    @Test
    void relatedSentencesHaveHigherCosineSimilarity(@Autowired EmbeddingService service) {
        var sentences = List.of(
                "A puppy is chasing a red ball in the park.",
                "A young dog runs after a red ball on the grass.",
                "The central bank raised interest rates to slow inflation.");

        List<float[]> vectors;
        try {
            vectors = service.embedBatch(sentences);
        } catch (RuntimeException ex) {
            throw new AssertionError("Embedding request failed. Check model access, configuration and quota.");
        }

        double related = cosine(vectors.get(0), vectors.get(1));
        double unrelated = cosine(vectors.get(0), vectors.get(2));
        System.out.printf(Locale.ROOT, "%d dimensions, cosine similarity %.4f (related) and %.4f (unrelated)%n",
                vectors.getFirst().length, related, unrelated);
        assertTrue(related > unrelated, "The two sentences about dogs should be more similar");
    }

    private static double cosine(float[] first, float[] second) {
        double dot = 0, firstSquared = 0, secondSquared = 0;
        for (int i = 0; i < first.length; i++) {
            double a = first[i];
            double b = second[i];
            dot += a * b;
            firstSquared += a * a;
            secondSquared += b * b;
        }
        assertTrue(firstSquared > 0 && secondSquared > 0, "Cosine similarity requires nonzero vectors");
        return dot / Math.sqrt(firstSquared * secondSquared);
    }
}
