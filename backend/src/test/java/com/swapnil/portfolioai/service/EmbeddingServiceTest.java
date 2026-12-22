package com.swapnil.portfolioai.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.ai.embedding.EmbeddingModel;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EmbeddingServiceTest {

    private final EmbeddingModel model = mock(EmbeddingModel.class);
    private final EmbeddingService service = new EmbeddingService(model, 768);

    @Test
    void singleTextUsesConfiguredDimensions() {
        var custom = new EmbeddingService(model, 1536);
        float[] vector = new float[1536];
        vector[0] = 1;
        when(model.embed("Hello")).thenReturn(vector);

        assertEquals(1536, custom.embed("Hello").length);
    }

    @Test
    void rejectsZeroEmbeddingsBeforeCosineSearchOrIndexing() {
        when(model.embed("Text")).thenReturn(new float[768]);
        when(model.embed(List.of("Text"))).thenReturn(List.of(new float[768]));
        assertThrows(IllegalStateException.class, () -> service.embed("Text"));
        assertThrows(IllegalStateException.class, () -> service.embedBatch(List.of("Text")));
    }

    @Test
    void embedsBatchInOrderWithOneModelCall() {
        var texts = List.of("First", "Second");
        float[] first = new float[768];
        float[] second = new float[768];
        first[0] = 1;
        second[0] = -1;
        when(model.embed(texts)).thenReturn(List.of(first, second));

        List<float[]> results = service.embedBatch(texts);

        assertEquals(2, results.size());
        assertEquals(1f, results.getFirst()[0]);
        assertEquals(-1f, results.getLast()[0]);
        verify(model).embed(texts);
    }

    @ParameterizedTest
    @ValueSource(ints = {127, 3073})
    void rejectsUnsupportedDimensions(int dimensions) {
        assertThrows(IllegalArgumentException.class, () -> new EmbeddingService(model, dimensions));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n"})
    void validatesAllInputBeforeCallingModel(String invalid) {
        assertThrows(IllegalArgumentException.class, () -> service.embed(invalid));
        assertThrows(IllegalArgumentException.class, () -> service.embedBatch(Arrays.asList("Valid", invalid)));
        verifyNoInteractions(model);
    }

    @Test
    void rejectsMissingAndEmptyBatches() {
        assertThrows(IllegalArgumentException.class, () -> service.embedBatch(null));
        assertThrows(IllegalArgumentException.class, () -> service.embedBatch(List.of()));
        verifyNoInteractions(model);
    }

    @Test
    void rejectsMissingAndWrongSizedVectors() {
        when(model.embed("Hello")).thenReturn(null).thenReturn(new float[767]);
        assertThrows(IllegalStateException.class, () -> service.embed("Hello"));
        assertThrows(IllegalStateException.class, () -> service.embed("Hello"));
    }

    @Test
    void rejectsMissingAndIncompleteBatchResponses() {
        var texts = List.of("First", "Second");
        when(model.embed(texts)).thenReturn(null).thenReturn(List.of(new float[768]));
        assertThrows(IllegalStateException.class, () -> service.embedBatch(texts));
        assertThrows(IllegalStateException.class, () -> service.embedBatch(texts));
    }

    @ParameterizedTest
    @ValueSource(floats = {Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY})
    void checksEveryComponentOfEveryVector(float invalid) {
        var texts = List.of("First", "Second");
        float[] valid = new float[768];
        valid[0] = 1;
        float[] vector = new float[768];
        vector[0] = 1;
        vector[767] = invalid;
        when(model.embed(texts)).thenReturn(List.of(valid, vector));
        when(model.embed("Second")).thenReturn(vector);

        assertThrows(IllegalStateException.class, () -> service.embedBatch(texts));
        assertThrows(IllegalStateException.class, () -> service.embed("Second"));
    }
}
