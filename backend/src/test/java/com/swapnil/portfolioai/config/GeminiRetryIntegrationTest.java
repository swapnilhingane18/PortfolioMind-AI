package com.swapnil.portfolioai.config;

import com.google.genai.Client;
import com.google.genai.types.GenerateContentConfig;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.parallel.Isolated;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@Isolated
@Timeout(15)
class GeminiRetryIntegrationTest {

    private HttpServer server;

    private final AtomicInteger requests =
            new AtomicInteger();

    private final GeminiClientConfig config =
            new GeminiClientConfig();

    @BeforeEach
    void setUp() throws Exception {

        server = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        server.createContext("/", exchange -> {

            int attempt = requests.incrementAndGet();

            exchange.getRequestBody().readAllBytes();

            String response;
            int status;

            if (attempt == 1) {
                status = 503;
                response = """
                        {
                          "error": {
                            "code": 503,
                            "message": "Service unavailable",
                            "status": "UNAVAILABLE"
                          }
                        }
                        """;
            } else {
                status = 200;
                response = """
                        {
                          "candidates": [{
                            "content": {
                              "role": "model",
                              "parts": [{"text": "OK"}]
                            },
                            "finishReason": "STOP"
                          }]
                        }
                        """;
            }

            byte[] bytes = response.getBytes(
                    StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json");

            exchange.sendResponseHeaders(status, bytes.length);

            try (var output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        });

        server.start();

        String url = "http://127.0.0.1:"
                + server.getAddress().getPort();

        Client.setDefaultBaseUrls(
                Optional.of(url),
                Optional.empty()
        );
    }

    @AfterEach
    void tearDown() {

        Client.setDefaultBaseUrls(
                Optional.empty(),
                Optional.empty()
        );

        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldRetryAfter503AndRecover() {

        try (Client client = config.googleGenAiClient(
                "test-key", 3000, 2, 0.1)) {

            var result = client.models.generateContent(
                    "gemini-3.5-flash-lite",
                    "Reply OK",
                    GenerateContentConfig.builder().build()
            );

            assertEquals("OK", result.text());
            assertEquals(2, requests.get());
        }
    }

    @Test
    void shouldNotRetryWhenAttemptsSetToOne() {

        try (Client client = config.googleGenAiClient(
                "test-key", 3000, 1, 0.1)) {

            assertThrows(RuntimeException.class, () ->
                    client.models.generateContent(
                            "gemini-3.5-flash-lite",
                            "Reply OK",
                            GenerateContentConfig.builder().build()
                    )
            );

            assertEquals(1, requests.get());
        }
    }

    @Test
    void shouldTimeoutWhenServerRespondsSlowly() {

        server.removeContext("/");

        server.createContext("/", exchange -> {

            requests.incrementAndGet();
            exchange.getRequestBody().readAllBytes();

            try {
                Thread.sleep(5000);
                exchange.sendResponseHeaders(200, -1);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });

        try (Client client = config.googleGenAiClient(
                "test-key", 1000, 1, 0.1)) {

            long start = System.nanoTime();

            RuntimeException exception = assertThrows(
                    RuntimeException.class,
                    () -> client.models.generateContent(
                            "gemini-3.5-flash-lite",
                            "Reply OK",
                            GenerateContentConfig.builder().build()
                    )
            );

            long elapsedMs =
                    (System.nanoTime() - start) / 1_000_000;

            System.out.println("Elapsed: " + elapsedMs + " ms");

            assertInstanceOf(
                    com.google.genai.errors.GenAiIOException.class,
                    exception
            );

            assertTrue(elapsedMs >= 800,
                    "Request failed too early to indicate timeout");

            assertEquals(1, requests.get());

            assertTrue(elapsedMs < 4000,
                    "Client waited too long");
        }
    }
}
