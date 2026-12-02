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
    void defaultOutputIsSameNameWithPdfExtension() {
        assertEquals(Path.of("docs", "report.pdf"), App.defaultOutputFor(Path.of("docs", "report.html")));
        assertEquals(Path.of("page.pdf"), App.defaultOutputFor(Path.of("page.htm")));
        assertEquals(Path.of("README.pdf"), App.defaultOutputFor(Path.of("README")));
    }

    @Test
    void writesPdfNextToInputWhenOutputIsOmitted() throws IOException {
        Path html = tempDir.resolve("note.html");
        Files.writeString(html, "<p>note</p>");

        assertEquals(0, App.run(new String[] {html.toString()}));
        assertTrue(Files.size(tempDir.resolve("note.pdf")) > 0);
    }

    @Test
    void returnsErrorCodesForBadInput() {
        assertEquals(2, App.run(new String[0]));
        assertEquals(1, App.run(new String[] {tempDir.resolve("missing.html").toString()}));
    }
}
