package com.swapnil.portfolioai.owner;

import com.swapnil.portfolioai.dto.WidgetSettings;
import com.swapnil.portfolioai.repository.DocumentRepository;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

@Service
class ProfileReader {
    private final JdbcTemplate jdbc;
    private final DocumentRepository documents;
    private final String defaultName;
    private final int overlap;

    ProfileReader(JdbcTemplate jdbc, DocumentRepository documents,
            @Value("${chatbot.name}") String defaultName,
            @Value("${chatbot.chunking.overlap}") int overlap) {
        this.jdbc = jdbc;
        this.documents = documents;
        this.defaultName = defaultName;
        this.overlap = overlap;
    }

    WidgetSettings settings() {
        return jdbc.query("""
                SELECT widget_name, widget_theme, widget_color, widget_welcome FROM documents
                WHERE current_database() = 'resume_ai' AND source = 'profile.md'
                  AND widget_name IS NOT NULL
                """, (rs, row) -> new WidgetSettings(rs.getString(1), rs.getString(2),
                        rs.getString(3), rs.getString(4)))
                .stream().findFirst().orElseGet(() -> new WidgetSettings(defaultName, "auto", "#4445da",
                        "Welcome! Ask me about my projects, skills or experience."));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> editor() {
        documents.requireResumeDatabase();
        var rows = jdbc.queryForList("SELECT profile_text FROM documents WHERE source = 'profile.md'", String.class);
        String text = rows.isEmpty() ? "" : rows.getFirst();
        boolean legacy = text == null;
        if (legacy) {
            text = restore(jdbc.queryForList("""
                    SELECT c.content FROM document_chunks c JOIN documents d ON d.id = c.document_id
                    WHERE d.source = 'profile.md' ORDER BY c.chunk_index
                    """, String.class));
        }
        var settings = settings();
        return Map.of("text", text, "reconstructed", legacy, "name", settings.name(),
                "theme", settings.theme(), "color", settings.color(), "welcome", settings.welcome());
    }

    // V2 stored whitespace-normalized words with overlap, never the original file.
    // If the chunking configuration changed, ask for a fresh copy instead of guessing.
    private String restore(List<String> chunks) {
        if (chunks.isEmpty()) return "";
        StringBuilder text = new StringBuilder(chunks.getFirst());
        for (String chunk : chunks.subList(1, chunks.size())) {
            String[] words = chunk.split(" ", overlap + 1);
            if (words.length <= overlap) return "";
            int start = chunk.length() - words[overlap].length();
            if (start > 0) {
                String prefix = chunk.substring(0, start - 1);
                int offset = text.length() - prefix.length();
                if (offset < 0 || !text.substring(offset).equals(prefix)
                        || (offset > 0 && text.charAt(offset - 1) != ' ')) return "";
            }
            text.append(' ').append(words[overlap]);
            if (text.length() > 20_000) return "";
        }
        return text.toString();
    }
}
