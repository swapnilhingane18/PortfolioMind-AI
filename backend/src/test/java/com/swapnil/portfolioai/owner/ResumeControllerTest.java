package com.swapnil.portfolioai.owner;

import com.swapnil.portfolioai.service.DocumentIngestionService;
import com.swapnil.portfolioai.dto.WidgetSettings;
import org.junit.jupiter.api.BeforeEach;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResumeControllerTest {
    private static final String TOKEN = "a".repeat(64);
    private final DocumentIngestionService service = mock(DocumentIngestionService.class);
    private final WidgetSettings settings = new WidgetSettings("Demo", "dark", "#4455aa", "Hello");
    private final ProfileReader reader = mock(ProfileReader.class);
    private final ResumeController api = new ResumeController(new OwnerAccess(TOKEN), service, reader);

    @BeforeEach void defaults() {
        when(reader.settings()).thenReturn(settings);
    }

    private MockMultipartFile file(String name, String text) {
        return new MockMultipartFile("file", name, "text/plain", text.getBytes(StandardCharsets.UTF_8));
    }

    @Test void requiresOwner() {
        assertThrows(IllegalArgumentException.class, () -> new OwnerAccess(""));
        assertEquals(403, api.extract(null, file("cv.md","Java")).getStatusCode().value());
        assertEquals(403, api.profile(null).getStatusCode().value());
        assertEquals(403, api.publish("b".repeat(64), new ResumeController.Draft("Java")).getStatusCode().value());
        verifyNoInteractions(service, reader);
    }

    @Test void extractionDoesNotPublish() throws Exception {
        assertEquals("Java\nSpring", ResumeReader.extract(file("CV.TXT", " Java\r\nSpring ")));
        assertEquals(200, api.extract(TOKEN, file("cv.md", "Java")).getStatusCode().value());
        verifyNoInteractions(service);
    }

    @Test void refusesInvalidFilesAndDrafts() {
        for (var bad : new MockMultipartFile[]{file("cv.docx","abc"), file("cv.pdf","broken"),
                file("cv.txt","   "), file("cv.md","x".repeat(1048577)),
                file("cv.md","%PDF-1.4"), file("cv.txt","Java\0"),
                new MockMultipartFile("file", "cv.txt", "text/plain", new byte[]{(byte) 0xff})}) {
            assertEquals(400, api.extract(TOKEN, bad).getStatusCode().value());
        }
        for (String text : new String[]{" ", null, "x".repeat(20001)}) {
            assertEquals(400, api.publish(TOKEN, new ResumeController.Draft(text)).getStatusCode().value());
        }
        verifyNoInteractions(service);
    }

    @Test void extractsTextFromPdf() throws Exception {
        try (var doc = new org.apache.pdfbox.pdmodel.PDDocument()) {
            var page = new org.apache.pdfbox.pdmodel.PDPage();
            doc.addPage(page);
            try (var stream = new org.apache.pdfbox.pdmodel.PDPageContentStream(doc, page)) {
                stream.beginText();
                stream.setFont(new org.apache.pdfbox.pdmodel.font.PDType1Font(
                    org.apache.pdfbox.pdmodel.font.Standard14Fonts.FontName.HELVETICA), 12);
                stream.newLineAtOffset(50, 600);
                stream.showText("Java Developer");
                stream.endText();
            }
            var bytes = new java.io.ByteArrayOutputStream();
            doc.save(bytes);
            assertEquals("Java Developer", ResumeReader.extract(
                    new MockMultipartFile("file", "cv.pdf", "application/pdf", bytes.toByteArray())));
        }
    }

    @Test void publishesOnlyReviewedText() {
        when(service.publishResume("Public skills", settings)).thenReturn(
                new DocumentIngestionService.IngestionResult(UUID.randomUUID(), "profile.md", 1, "UPDATED"));
        assertEquals(200, api.publish(TOKEN, new ResumeController.Draft(" Public skills ")).getStatusCode().value());
        verify(service).publishResume("Public skills", settings);
        verifyNoMoreInteractions(service);
    }

    @Test void sanitizesFailures() {
        when(service.publishResume("Java", settings)).thenThrow(new IllegalStateException("private details"));
        var response = api.publish(TOKEN,new ResumeController.Draft("Java"));
        assertEquals(503, response.getStatusCode().value());
        assertFalse(String.valueOf(response.getBody()).contains("private details"));
    }

    @Test void rejectsInvalidSettingsBeforeIndexing() {
        for (var draft : new ResumeController.Draft[]{
                new ResumeController.Draft("Java", "  ", null, null, null),
                new ResumeController.Draft("Java", "A".repeat(61), null, null, null),
                new ResumeController.Draft("Java", "A\nB", null, null, null),
                new ResumeController.Draft("Java", null, "invalid", null, null),
                new ResumeController.Draft("Java", null, null, "red;url(x)", null),
                new ResumeController.Draft("Java", null, null, null, "x".repeat(301)),
                new ResumeController.Draft("Java", null, null, null, "x\0y")}) {
            assertEquals(400, api.publish(TOKEN, draft).getStatusCode().value());
        }
        verifyNoInteractions(service);
    }
}
