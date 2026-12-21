package com.swapnil.portfolioai.owner;

import com.swapnil.portfolioai.service.DocumentIngestionService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/owner/resume")
@ConditionalOnProperty(name = "resume.enabled", havingValue = "true")
public class ResumeController {
    private final byte[] secret;
    private final DocumentIngestionService ingestion;

    public ResumeController(@Value("${RESUME_OWNER_TOKEN:}") String token, DocumentIngestionService ingestion) {
        if (!token.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Start the resume editor with a random 32-byte owner token");
        }
        this.secret = token.getBytes(StandardCharsets.UTF_8);
        this.ingestion = ingestion;
    }

    @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
    public ResponseEntity<Resource> page() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer")
                .header("Content-Security-Policy", "default-src 'none'; script-src 'unsafe-inline'; style-src 'unsafe-inline'; connect-src 'self'; img-src data:; frame-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'")
                .body(new ClassPathResource("owner/editor.html"));
    }

    @PostMapping(value = "/extract", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> extract(@RequestHeader(value="X-Owner-Token", required=false) String token,
            @RequestParam("file") MultipartFile file) {
        if (!authorized(token)) return error(403, "Reopen the editor from the owner launcher.");
        try {
            return ok(Map.of("text", ResumeReader.extract(file)));
        } catch (IllegalArgumentException ex) {
            return error(400, "Use a readable PDF (up to 12 pages), TXT or MD under 1 MiB and 20,000 characters. You can paste text instead.");
        } catch (IOException | RuntimeException ex) {
            return error(400, "Cannot read this file. Try an unlocked text PDF or paste the text.");
        }
    }

    public record Draft(String text) {
        @Override public String toString() { return "Draft[redacted]"; }
    }

    @PostMapping(value = "/publish", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> publish(@RequestHeader(value="X-Owner-Token", required=false) String token,
            @RequestBody Draft draft) {
        if (!authorized(token)) return error(403, "Reopen the editor from the owner launcher.");
        String text;
        try {
            text = ResumeReader.clean(draft.text());
        } catch (IllegalArgumentException ex) {
            return error(400, ex.getMessage());
        }
        try {
            var result = ingestion.publishResume(text);
            return ok(Map.of("status", result.status(), "chunkCount", result.chunkCount()));
        } catch (RuntimeException ex) {
            return error(503, "Could not index this profile. Check the database and Gemini settings, then retry.");
        }
    }

    private boolean authorized(String token) {
        return token != null && MessageDigest.isEqual(secret, token.getBytes(StandardCharsets.UTF_8));
    }

    private ResponseEntity<?> ok(Map<String, ?> data) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(data);
    }

    private ResponseEntity<?> error(int status, String message) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(Map.of("error", message));
    }
}
