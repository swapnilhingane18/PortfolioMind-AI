package com.swapnil.portfolioai.owner;

import com.swapnil.portfolioai.service.DocumentIngestionService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verifyNoInteractions;

// Use the real servlet container here. MockMvc multipart requests arrive pre-parsed.
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1", "resume.enabled=true", "RESUME_OWNER_TOKEN=" + ResumeSecurityTest.TOKEN,
        "spring.ai.model.chat=none", "spring.ai.model.embedding.text=none",
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
                + "org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiEmbeddingConnectionAutoConfiguration"
})
class ResumeSecurityTest {
    static final String TOKEN = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    @LocalServerPort int port;
    @MockitoBean ChatModel chat;
    @MockitoBean EmbeddingModel embeddings;
    @MockitoBean JdbcTemplate jdbc;
    @MockitoBean DocumentIngestionService ingestion;

    private HttpResponse<String> post(String path, String type, String body, String token) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10)).header("Content-Type", type)
                .POST(HttpRequest.BodyPublishers.ofString(body));
        if (token != null) request.header("X-Owner-Token", token);
        try (var client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        }
    }

    @Test void authenticatesBeforeParsingMultipartOrJson() throws Exception {
        String path = "/owner/resume/extract";
        String malformed = "multipart/form-data"; // Missing boundary
        for (String target : new String[]{path, "/%6fwner/resume/extract", "/owner/resume/extract;v=1",
                "/api/conversations"}) {
            var denied = post(target, malformed, "unread", null);
            assertEquals(403, denied.statusCode());
            assertEquals("no-store", denied.headers().firstValue("Cache-Control").orElseThrow());
        }
        assertEquals(403, post("/owner/resume/publish", "application/json", "{", "invalid").statusCode());
        assertEquals(400, post(path, malformed, "unread", TOKEN).statusCode());
        assertEquals(400, post("/owner/resume/publish", "application/json", "{", TOKEN).statusCode());
        verifyNoInteractions(chat, embeddings, ingestion);
    }

    @Test void acceptsValidOwnerUploadAndEnforcesServletLimit() throws Exception {
        String path = "/owner/resume/extract";
        String type = "multipart/form-data; boundary=example";
        String part = "--example\r\nContent-Disposition: form-data; name=\"file\"; filename=\"cv.txt\"\r\n"
                + "Content-Type: text/plain\r\n\r\n";
        String end = "\r\n--example--\r\n";
        var result = post(path, type, part + "Java" + end, TOKEN);
        assertEquals(200, result.statusCode());
        assertEquals("{\"text\":\"Java\"}", result.body());
        assertEquals(413, post(path, type, part + "a".repeat(1_048_577) + end, TOKEN).statusCode());
        verifyNoInteractions(ingestion, chat, embeddings);
    }

    @Test void rawChatIsUnavailableInResumeMode() throws Exception {
        var result = post("/api/chat", "application/json", "{\"message\":\"hello\"}", null);
        assertTrue(result.statusCode() == 404 || result.statusCode() == 405);
        verifyNoInteractions(chat, embeddings);
    }
}
