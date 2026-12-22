package com.swapnil.portfolioai.service;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.util.List;

@Service
public class EmbeddingService {

    private final EmbeddingModel model;
    private final int dimensions;

    public EmbeddingService(EmbeddingModel model,
            @Value("${spring.ai.google.genai.embedding.text.dimensions}") int dimensions) {
        Assert.isTrue(dimensions >= 128 && dimensions <= 3072,
                "Gemini embedding dimensions must be between 128 and 3072");
        this.model = model;
        this.dimensions = dimensions;
    }

    public float[] embed(String text) {
        validateText(text);
        float[] vector = model.embed(text);
        validateVector(vector);
        return vector;
    }

    public List<float[]> embedBatch(List<String> texts) {
        Assert.notEmpty(texts, "Provide at least one text to embed");
        texts.forEach(EmbeddingService::validateText);

        List<float[]> vectors = model.embed(texts);
        if (vectors == null || vectors.size() != texts.size()) {
            throw new IllegalStateException("Expected one embedding per input text");
        }
        vectors.forEach(this::validateVector);
        return vectors;
    }

    private static void validateText(String text) {
        Assert.hasText(text, "Embedding text must not be blank");
    }

    private void validateVector(float[] vector) {
        if (vector == null || vector.length != dimensions) {
            throw new IllegalStateException("Expected an embedding with " + dimensions + " dimensions");
        }
        boolean nonZero = false;
        for (float value : vector) {
            if (!Float.isFinite(value)) {
                throw new IllegalStateException("Embedding contains a non-finite value");
            }
            nonZero |= value != 0.0f;
        }
        if (!nonZero) {
            throw new IllegalStateException("Zero vectors cannot be used for cosine similarity");
        }
    }
}
