package com.swapnil.portfolioai.config;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;

import org.springframework.ai.google.genai.embedding.GoogleGenAiEmbeddingConnectionDetails;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.retry.RetryTemplate;
import org.springframework.util.Assert;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "GEMINI_API_KEY")
public class GeminiClientConfig {

    // Spring AI otherwise creates a second SDK client with independent timeout and retry settings.
    @Bean
    GoogleGenAiEmbeddingConnectionDetails embeddingConnection(Client googleGenAiClient) {
        return GoogleGenAiEmbeddingConnectionDetails.builder().genAiClient(googleGenAiClient).build();
    }

    // Only the SDK retries requests. Avoid multiplying attempts or logging provider error bodies.
    @Bean
    RetryTemplate retryTemplate() {
        return new RetryTemplate(failure -> false);
    }

    @Bean(destroyMethod = "close")
    public Client googleGenAiClient(
            @Value("${spring.ai.google.genai.api-key}") String apiKey,
            @Value("${AI_TIMEOUT_MS:10000}") int timeoutMs,
            @Value("${AI_MAX_ATTEMPTS:2}") int maxAttempts,
            @Value("${AI_RETRY_DELAY_SECONDS:1.0}") double retryDelay) {

        Assert.hasText(apiKey, "Gemini API key is required");

        Assert.isTrue(timeoutMs > 0,
                "Timeout must be positive");

        Assert.isTrue(maxAttempts >= 1 && maxAttempts <= 5,
                "Maximum attempts must be between 1 and 5");

        Assert.isTrue(Double.isFinite(retryDelay) && retryDelay > 0,
                "Retry delay must be positive and finite");

        HttpRetryOptions retryOptions = HttpRetryOptions.builder()
                .attempts(maxAttempts)
                .initialDelay(retryDelay)
                .build();

        HttpOptions httpOptions = HttpOptions.builder()
                .timeout(timeoutMs)
                .retryOptions(retryOptions)
                .build();

        return Client.builder()
                .apiKey(apiKey)
                .httpOptions(httpOptions)
                .build();
    }
}
