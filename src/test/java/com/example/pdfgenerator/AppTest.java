package com.example.pdfgenerator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AppTest {

    @TempDir
    Path tempDir;

    @Test
    void defaultOutputIsSameNameWithPdfExtensionInOutputFolder() {
        Path out = Path.of("output");
        assertEquals(out.resolve("report.pdf"), App.defaultOutputFor(Path.of("docs", "report.html"), out));
        assertEquals(out.resolve("page.pdf"), App.defaultOutputFor(Path.of("page.htm"), out));
        assertEquals(out.resolve("README.pdf"), App.defaultOutputFor(Path.of("README"), out));
    }

    @Test
    void writesPdfToOutputFolderWhenOutputIsOmitted() throws IOException {
        Path html = tempDir.resolve("note.html");
        Files.writeString(html, "<p>note</p>");
        Path outputDir = tempDir.resolve("output");

        assertEquals(0, App.run(new String[] {html.toString()}, outputDir));
        assertTrue(Files.size(outputDir.resolve("note.pdf")) > 0);
    }

    @Test
    void returnsErrorCodesForBadInput() {
        assertEquals(2, App.run(new String[0], tempDir));
        assertEquals(1, App.run(new String[] {tempDir.resolve("missing.html").toString()}, tempDir));
    }
}
