package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.RagResponse;
import com.swapnil.portfolioai.dto.SearchResult;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Service
public class RagService {

    private final SemanticSearchService searchService;
    private final ChatClient chatClient;
    private final String systemPrompt;
    private final String fallbackMessage;

    public RagService(
            SemanticSearchService searchService,
            ChatClient.Builder builder,
            @Value("${chatbot.rag.system-prompt:classpath:prompts/rag-system.txt}")
            Resource promptResource,
            @Value("${chatbot.rag.fallback:I could not find that information in the knowledge base.}")
            String fallbackMessage) throws IOException {

        this.searchService = searchService;
        this.chatClient = builder.build();

        this.systemPrompt = promptResource
                .getContentAsString(StandardCharsets.UTF_8)
                .strip();

        Assert.hasText(systemPrompt, "System prompt cannot be empty");

        this.fallbackMessage = fallbackMessage;
    }

    public RagResponse chat(String question) {

        Assert.hasText(question, "Question cannot be blank");

        // Step 1: Retrieve relevant knowledge
        List<SearchResult> results =
                searchService.search(question);

        // Step 2: Avoid generation when no evidence exists
        if (results.isEmpty()) {

            return new RagResponse(
                    fallbackMessage,
                    List.of()
            );
        }

        // Step 3: Construct knowledge context
        String context = buildContext(results);

        // Step 4: Combine context and question
        String userPrompt = """
                Retrieved knowledge:

                %s

                User question:

                %s

                Answer using only the retrieved knowledge.
                """.formatted(context, question);

        // Step 5: Generate grounded response
        String reply = chatClient.prompt()
                .messages(
                        new SystemMessage(systemPrompt),
                        new UserMessage(userPrompt)
                )
                .call()
                .content();

        if (!StringUtils.hasText(reply)) {

            throw new IllegalStateException(
                    "The AI model returned an empty response"
            );
        }

        // Step 6: Prepare source references
        List<RagResponse.SourceReference> sources =
                results.stream()
                        .map(result ->
                                new RagResponse.SourceReference(
                                        result.source(),
                                        result.chunkIndex(),
                                        result.similarity()
                                )
                        )
                        .toList();

        // Step 7: Return response
        return new RagResponse(reply.strip(), sources);
    }

    private String buildContext(List<SearchResult> results) {

        StringBuilder context = new StringBuilder();

        for (int i = 0; i < results.size(); i++) {

            SearchResult result = results.get(i);

            context.append("[Document ")
                    .append(i + 1)
                    .append("]\n")
                    .append(result.content())
                    .append("\n\n");
        }

        return context.toString();
    }
}
