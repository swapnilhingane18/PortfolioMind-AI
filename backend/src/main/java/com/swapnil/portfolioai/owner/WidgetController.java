package com.swapnil.portfolioai.owner;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WidgetController {
    private final ProfileReader reader;
    private final boolean resumeEnabled;

    WidgetController(ProfileReader reader, @Value("${resume.enabled:false}") boolean resumeEnabled) {
        this.reader = reader;
        this.resumeEnabled = resumeEnabled;
    }

    @GetMapping("/api/widget/config")
    ResponseEntity<?> config() {
        // File-based installations keep using the script's existing data attributes.
        if (!resumeEnabled) return ResponseEntity.ok(Map.of());
        try {
            return ResponseEntity.ok(reader.settings());
        } catch (RuntimeException ex) {
            return ResponseEntity.status(503).body(Map.of("error", "Chatbot settings unavailable."));
        }
    }
}
