package com.swapnil.portfolioai.repository;

import com.swapnil.portfolioai.dto.DocumentRecord;
import com.swapnil.portfolioai.dto.WidgetSettings;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

@Repository
public class DocumentRepository {

    private final JdbcTemplate jdbcTemplate;

    public DocumentRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    private static final RowMapper<DocumentRecord> ROW_MAPPER =
            (rs, rowNum) -> new DocumentRecord(
                    rs.getObject("id", UUID.class),
                    rs.getString("source"),
                    rs.getString("file_name"),
                    rs.getString("file_type"),
                    rs.getString("file_hash"),
                    rs.getObject("created_at", OffsetDateTime.class),
                    rs.getObject("updated_at", OffsetDateTime.class)
            );

    public Optional<DocumentRecord> findBySource(String source) {

        String sql = """
                SELECT id, source, file_name, file_type,
                       file_hash, created_at, updated_at
                FROM documents
                WHERE source = ?
                """;

        return jdbcTemplate.query(sql, ROW_MAPPER, source)
                .stream()
                .findFirst();
    }

    public UUID upsertDocument(
            String source,
            String fileName,
            String fileType,
            String fileHash) {

        String sql = """
                INSERT INTO documents
                    (source, file_name, file_type, file_hash)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (source)
                DO UPDATE SET
                    file_name = EXCLUDED.file_name,
                    file_type = EXCLUDED.file_type,
                    file_hash = EXCLUDED.file_hash,
                    updated_at = CURRENT_TIMESTAMP
                RETURNING id
                """;

        return jdbcTemplate.queryForObject(
                sql,
                UUID.class,
                source,
                fileName,
                fileType,
                fileHash
        );
    }

    public boolean deleteBySource(String source) {

        String sql = """
                DELETE FROM documents
                WHERE source = ?
                """;

        return jdbcTemplate.update(sql, source) > 0;
    }

    public void requireResumeDatabase() {
        Boolean isolated = jdbcTemplate.queryForObject("""
                SELECT current_database() = 'resume_ai'
                   AND NOT EXISTS (SELECT 1 FROM documents WHERE source <> 'profile.md')
                """, Boolean.class);
        if (!Boolean.TRUE.equals(isolated)) {
            throw new IllegalStateException("Expected a dedicated resume database");
        }
    }

    public void saveProfile(String hash, String text, WidgetSettings settings) {
        // A concurrent publish may have replaced the index after the duplicate check.
        int updated = jdbcTemplate.update("""
                UPDATE documents SET profile_text = ?, widget_name = ?, widget_theme = ?,
                    widget_color = ?, widget_welcome = ?, updated_at = CURRENT_TIMESTAMP
                WHERE source = 'profile.md' AND file_hash = ? AND current_database() = 'resume_ai'
                """, text, settings.name(), settings.theme(), settings.color(), settings.welcome(), hash);
        if (updated != 1) {
            throw new IllegalStateException("Published profile changed during update");
        }
    }

    public long countDocuments() {

        String sql = "SELECT COUNT(*) FROM documents";

        Long count = jdbcTemplate.queryForObject(sql, Long.class);

        return count == null ? 0L : count;
    }
}
