package com.swapnil.portfolioai.service;

import com.swapnil.portfolioai.dto.DocumentChunk;
import com.swapnil.portfolioai.dto.DocumentRecord;
import com.swapnil.portfolioai.dto.WidgetSettings;
import com.swapnil.portfolioai.repository.DocumentRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
public class DocumentIngestionService {

    private final DocumentLoaderService loaderService;
    private final DocumentChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final VectorStorageService storageService;
    private final DocumentRepository documentRepository;
    private final JdbcTemplate jdbcTemplate;

    private final String embeddingModel;
    private final Path knowledgeRoot;

    private static final int EMBEDDING_BATCH_SIZE = 20;
    private static final long MAX_FILE_SIZE = 10L * 1024 * 1024;

    public DocumentIngestionService(
            DocumentLoaderService loaderService,
            DocumentChunkingService chunkingService,
            EmbeddingService embeddingService,
            VectorStorageService storageService,
            DocumentRepository documentRepository,
            JdbcTemplate jdbcTemplate,
            @Value("${spring.ai.google.genai.embedding.text.model}")
            String embeddingModel,
            @Value("${KNOWLEDGE_PATH:../knowledge/private}")
            String knowledgePath) {

        this.loaderService = loaderService;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.storageService = storageService;
        this.documentRepository = documentRepository;
        this.jdbcTemplate = jdbcTemplate;
        this.embeddingModel = embeddingModel;

        this.knowledgeRoot = Path.of(knowledgePath)
                .toAbsolutePath()
                .normalize();
    }

    public IngestionResult ingestDocument(String relativePath)
            throws IOException {

        Assert.hasText(relativePath, "Document path is required");

        Path root = knowledgeRoot.toRealPath();

        Path file = root.resolve(relativePath)
                .normalize()
                .toRealPath();

        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new IllegalArgumentException(
                    "Document must be inside the knowledge directory"
            );
        }

        if (Files.size(file) > MAX_FILE_SIZE) {
            throw new IllegalArgumentException(
                    "Document exceeds the 10 MB size limit"
            );
        }

        String source = root.relativize(file)
                .toString()
                .replace('\\', '/');

        String fileName = file.getFileName().toString();

        String fileType = fileName
                .substring(fileName.lastIndexOf('.') + 1)
                .toLowerCase(Locale.ROOT);

        String fileHash = calculateHash(file);

        // Extract document text
        String content = loaderService.loadDocument(file);

        return index(source, fileName, fileType, fileHash, content, null);
    }

    // Owner uploads never use a client-supplied filename or the filesystem.
    public synchronized IngestionResult publishResume(String text, WidgetSettings settings) {
        Assert.hasText(text, "Resume text is required");
        Assert.notNull(settings, "Chatbot settings are required");
        documentRepository.requireResumeDatabase();
        String content = text.strip();
        Assert.isTrue(content.length() <= 20000 && content.indexOf(0) < 0, "Invalid resume");
        try {
            String hash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            return index("profile.md", "profile.md", "md", hash, content, settings);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private IngestionResult index(String source, String fileName, String fileType,
            String fileHash, String content, WidgetSettings settings) {
        // Divide document into overlapping chunks
        List<DocumentChunk> chunks =
                chunkingService.chunkDocument(source, content);

        Optional<DocumentRecord> existing =
                documentRepository.findBySource(source);

        // Avoid unnecessary embedding API calls
        if (existing.isPresent()
                && existing.get().fileHash().equals(fileHash)
                && hasMatchingChunks(existing.get().id(), chunks)) {

            // Save presentation changes without embedding again or expiring chats.
            if (settings != null) documentRepository.saveProfile(fileHash, content, settings);
            return new IngestionResult(
                    existing.get().id(),
                    source,
                    chunks.size(),
                    "SKIPPED"
            );
        }

        // Generate embeddings in smaller batches
        List<float[]> vectors = new ArrayList<>();

        for (int i = 0; i < chunks.size();
                i += EMBEDDING_BATCH_SIZE) {

            int end = Math.min(
                    i + EMBEDDING_BATCH_SIZE,
                    chunks.size()
            );

            List<String> texts = chunks.subList(i, end)
                    .stream()
                    .map(DocumentChunk::content)
                    .toList();

            vectors.addAll(embeddingService.embedBatch(texts));
        }

        // Save document and vectors transactionally
        UUID documentId = settings != null
                ? storageService.replaceResume(fileHash, chunks, vectors, embeddingModel, content, settings)
                : storageService.storeDocument(
                source,
                fileName,
                fileType,
                fileHash,
                chunks,
                vectors,
                embeddingModel
        );

        return new IngestionResult(
                documentId,
                source,
                chunks.size(),
                existing.isPresent() ? "UPDATED" : "INSERTED"
        );
    }

    private boolean hasMatchingChunks(
            UUID documentId,
            List<DocumentChunk> chunks) {

        String sql = """
                SELECT chunk_index, content, embedding_model
                FROM document_chunks
                WHERE document_id = ?
                ORDER BY chunk_index
                """;

        List<StoredChunk> stored = jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new StoredChunk(
                        rs.getInt("chunk_index"),
                        rs.getString("content"),
                        rs.getString("embedding_model")
                ),
                documentId
        );

        if (stored.size() != chunks.size()) {
            return false;
        }

        for (int i = 0; i < chunks.size(); i++) {

            StoredChunk saved = stored.get(i);

            if (saved.index() != chunks.get(i).chunkIndex()
                    || !saved.content().equals(chunks.get(i).content())
                    || !saved.model().equals(embeddingModel)) {

                return false;
            }
        }

        return true;
    }

    private String calculateHash(Path file) throws IOException {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            try (InputStream input = Files.newInputStream(file)) {

                byte[] buffer = new byte[8192];
                int bytesRead;

                while ((bytesRead = input.read(buffer)) != -1) {
                    digest.update(buffer, 0, bytesRead);
                }
            }

            return HexFormat.of().formatHex(digest.digest());

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 algorithm unavailable",
                    exception
            );
        }
    }

    private record StoredChunk(
            int index,
            String content,
            String model
    ) {
    }

    public record IngestionResult(
            UUID documentId,
            String source,
            int chunkCount,
            String status
    ) {
    }
}
