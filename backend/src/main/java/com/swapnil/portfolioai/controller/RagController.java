package com.swapnil.portfolioai.controller;

import com.swapnil.portfolioai.dto.ChatRequest;
import com.swapnil.portfolioai.service.RagService;

import jakarta.validation.Valid;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/rag")
public class RagController {

    private final RagService ragService;

    public RagController(RagService ragService) {
        this.ragService = ragService;
    }

    @PostMapping("/chat")
    public ResponseEntity<?> chat(
            @Valid @RequestBody ChatRequest request) {

        try {

            return ResponseEntity.ok(
                    ragService.chat(request.message())
            );

        } catch (DataAccessException ex) {

            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(Map.of(
                            "error",
                            "Knowledge retrieval is temporarily unavailable."
                    ));

        } catch (RuntimeException ex) {

            return ResponseEntity
                    .status(HttpStatus.BAD_GATEWAY)
                    .body(Map.of(
                            "error",
                            "AI service is temporarily unavailable."
                    ));
        }
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class
    })
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> invalidRequest() {

        return Map.of(
                "error",
                "Provide a non-blank message of at most 2000 characters."
        );
    }
}
