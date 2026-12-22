package com.swapnil.portfolioai.owner;

import java.io.IOException;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.web.multipart.MultipartFile;

final class ResumeReader {
    private ResumeReader() {}

    static String extract(MultipartFile file) throws IOException {
        if (file.isEmpty() || file.getSize() > 1_048_576) {
            throw new IllegalArgumentException("Choose a nonempty file up to 1 MiB.");
        }
        String name = String.valueOf(file.getOriginalFilename()).toLowerCase(Locale.ROOT);
        byte[] bytes = file.getBytes();
        String text;
        if (name.endsWith(".pdf")) {
            if (!new String(bytes, 0, Math.min(5, bytes.length), StandardCharsets.US_ASCII).equals("%PDF-")) {
                throw new IllegalArgumentException("Invalid PDF header");
            }
            try (var pdf = Loader.loadPDF(bytes)) {
                if (pdf.isEncrypted() || pdf.getNumberOfPages() > 12) {
                    throw new IllegalArgumentException("Use an unlocked PDF of up to 12 pages or paste text.");
                }
                var reader = new PDFTextStripper();
                reader.setSortByPosition(true);
                var output = new StringBuilder();
                reader.writeText(pdf, new Writer() {
                    @Override public void write(char[] buffer, int off, int len) {
                        if (output.length() + len > 20_000) {
                            throw new IllegalArgumentException("PDF exceeds text limit");
                        }
                        output.append(buffer, off, len);
                    }
                    @Override public void flush() {}
                    @Override public void close() {}
                });
                text = output.toString();
            }
        } else if (name.endsWith(".txt") || name.endsWith(".md")) {
            text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            if (text.startsWith("%PDF-")) throw new IllegalArgumentException("Use the PDF extension");
        } else {
            throw new IllegalArgumentException("Choose a PDF, TXT or Markdown file.");
        }
        return clean(text);
    }

    static String clean(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("No readable text. Paste text manually for scanned PDFs.");
        }
        String text = value.replace("\uFEFF", "").replace("\r\n", "\n").replace('\r','\n').strip();
        if (text.isBlank() || text.length() > 20000 || !StandardCharsets.UTF_8.newEncoder().canEncode(text)
                || text.chars().anyMatch(c -> Character.isISOControl(c) && c != '\n' && c != '\t')) {
            throw new IllegalArgumentException("Use 1 to 20,000 readable characters. You can paste a shorter version.");
        }
        return text;
    }
}
