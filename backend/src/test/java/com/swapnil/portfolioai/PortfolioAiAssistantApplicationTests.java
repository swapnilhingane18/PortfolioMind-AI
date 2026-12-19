package com.swapnil.portfolioai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Answers;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.CannotGetJdbcConnectionException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.ai.model.chat=none",
		"spring.ai.model.embedding.text=none",
		"CHATBOT_NAME=Test Assistant",
		"spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration,"
				+ "org.springframework.ai.model.google.genai.autoconfigure.embedding.GoogleGenAiEmbeddingConnectionAutoConfiguration"
})
@AutoConfigureMockMvc
class PortfolioAiAssistantApplicationTests {

	@Autowired
	MockMvc mvc;

	@Autowired
	JsonMapper json;

	@MockitoBean(answers = Answers.CALLS_REAL_METHODS)
	ChatModel chatModel;

	@MockitoBean
	EmbeddingModel embeddingModel;

	@MockitoBean
	JdbcTemplate jdbcTemplate;

	@Test
	void contextLoads() {
	}

	@Test
	void healthReflectsConfiguredBranding() throws Exception {
		mvc.perform(get("/api/health"))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{"status":"UP","application":"Test Assistant"}
						""", JsonCompareMode.STRICT));
	}

	@Test
	void databaseIsHealthyWithVectorEnabled() throws Exception {
		when(jdbcTemplate.queryForObject(contains("pg_catalog.pg_extension WHERE extname = 'vector'"),
				eq(Boolean.class))).thenReturn(true);

		mvc.perform(get("/api/health/database"))
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{"status":"UP","pgvector":"ENABLED"}
						""", JsonCompareMode.STRICT));
	}

	@Test
	void missingVectorExtensionReturnsUnavailable() throws Exception {
		when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class))).thenReturn(false);

		mvc.perform(get("/api/health/database"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(content().json("""
						{"status":"DOWN","pgvector":"DISABLED"}
						""", JsonCompareMode.STRICT));
	}

	@Test
	void databaseConnectionFailureHidesInternalDetails() throws Exception {
		when(jdbcTemplate.queryForObject(anyString(), eq(Boolean.class)))
				.thenThrow(new CannotGetJdbcConnectionException("Private connection details"));

		mvc.perform(get("/api/health/database"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(content().json("""
						{"status":"DOWN","pgvector":"UNKNOWN"}
						""", JsonCompareMode.STRICT));
	}

	@ParameterizedTest
	@ValueSource(strings = {"What is Java?", "Explain:\nclass Example { String s = \"hello\"; }"})
	void sendsLiteralMessageAndReturnsReply(String message) throws Exception {
		when(chatModel.call(any(Prompt.class))).thenReturn(response("Generated AI response"));

		sendMessage(message)
				.andExpect(status().isOk())
				.andExpect(content().json("""
						{"reply":"Generated AI response"}
						""", JsonCompareMode.STRICT));
		verify(chatModel).call(argThat((Prompt prompt) -> message.equals(prompt.getUserMessage().getText())));
	}

	@ParameterizedTest
	@ValueSource(strings = {"", "{", "{}", "{\"message\":null}", "{\"message\":\"\"}", "{\"message\":\"   \"}",
			"{\"message\":42}", "{\"message\":false}"})
	void rejectsInvalidInputBeforeCallingModel(String body) throws Exception {
		mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isBadRequest());
		verify(chatModel, never()).call(any(Prompt.class));
	}

	@Test
	void enforcesMessageLengthLimit() throws Exception {
		when(chatModel.call(any(Prompt.class))).thenReturn(response("OK"));

		sendMessage("a".repeat(2000)).andExpect(status().isOk());
		sendMessage("a".repeat(2001)).andExpect(status().isBadRequest());
		verify(chatModel).call(any(Prompt.class));
	}

	@Test
	void hidesProviderErrors() throws Exception {
		when(chatModel.call(any(Prompt.class))).thenThrow(new IllegalStateException("Private provider details"));
		assertChatUnavailable();
	}

	@Test
	void rejectsEmptyReplies() throws Exception {
		when(chatModel.call(any(Prompt.class))).thenReturn(response(" "));
		assertChatUnavailable();
	}

	private void assertChatUnavailable() throws Exception {
		sendMessage("Hello")
				.andExpect(status().isBadGateway())
				.andExpect(content().json("""
						{"error":"Chat is temporarily unavailable."}
						""", JsonCompareMode.STRICT));
		verify(chatModel).call(any(Prompt.class));
	}

	private ResultActions sendMessage(String message) throws Exception {
		return mvc.perform(post("/api/chat").contentType(MediaType.APPLICATION_JSON)
				.content(json.writeValueAsBytes(Map.of("message", message))));
	}

	private ChatResponse response(String text) {
		return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
	}

}
