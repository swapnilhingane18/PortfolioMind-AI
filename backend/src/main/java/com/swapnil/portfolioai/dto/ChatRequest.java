package com.swapnil.portfolioai.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(@NotBlank @Size(max = 2000) String message) {

    @JsonCreator
    public static ChatRequest fromJson(@JsonProperty("message") Object message) {
        // Prevent Jackson from converting JSON numbers and booleans to chat messages.
        return new ChatRequest(message instanceof String text ? text : null);
    }
}
