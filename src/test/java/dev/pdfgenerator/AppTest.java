package dev.pdfgenerator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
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

    @Test
    void inspectPrintsOneLinePerPage() throws IOException {
        Path html = tempDir.resolve("note.html");
        Files.writeString(html, "<p>inspect me</p>");
        Path pdf = tempDir.resolve("note.pdf");
        assertEquals(0, App.run(new String[] {html.toString(), pdf.toString()}, tempDir));

        String report = runAndCapture(App.INSPECT, pdf.toString());

        assertTrue(report.contains("Page 1/1  fonts="), report);
        assertTrue(report.contains("images=0"), report);
        assertFalse(report.contains("inspect me"), "Text is only printed with --text: " + report);
    }

    @Test
    void inspectWithTextAlsoPrintsThePageText() throws IOException {
        Path html = tempDir.resolve("note.html");
        Files.writeString(html, "<p>inspect me</p>");
        Path pdf = tempDir.resolve("note.pdf");
        assertEquals(0, App.run(new String[] {html.toString(), pdf.toString()}, tempDir));

        String report = runAndCapture(App.INSPECT, pdf.toString(), App.TEXT);

        assertTrue(report.contains("Page 1/1"), report);
        assertTrue(report.contains("inspect me"), report);
    }

    @Test
    void inspectReturnsErrorCodesForBadInput() {
        PrintStream discard = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        String missing = tempDir.resolve("missing.pdf").toString();

        assertEquals(1, App.run(new String[] {App.INSPECT, missing}, tempDir, discard));
        assertEquals(2, App.run(new String[] {App.INSPECT}, tempDir, discard));
        assertEquals(2, App.run(new String[] {App.INSPECT, missing, "--bogus"}, tempDir, discard));
        assertEquals(2, App.run(new String[] {App.INSPECT, missing, App.TEXT, "extra"}, tempDir, discard));
    }

    @Test
    void parseWatchAcceptsEachValidForm() {
        Path out = Path.of("output");
        Path html = Path.of("a.html");
        Path pdf = Path.of("b.pdf");

        assertEquals(new App.WatchOptions(html, out.resolve("a.pdf"), false, false),
                App.parseWatch(new String[] {App.WATCH, "a.html"}, out));
        assertEquals(new App.WatchOptions(html, pdf, false, false),
                App.parseWatch(new String[] {App.WATCH, "a.html", "b.pdf"}, out));
        assertEquals(new App.WatchOptions(html, out.resolve("a.pdf"), true, false),
                App.parseWatch(new String[] {App.WATCH, "a.html", App.INSPECT}, out));
        assertEquals(new App.WatchOptions(html, out.resolve("a.pdf"), true, true),
                App.parseWatch(new String[] {App.WATCH, "a.html", App.TEXT}, out));
        assertEquals(new App.WatchOptions(html, pdf, true, true),
                App.parseWatch(new String[] {App.WATCH, "a.html", "b.pdf", App.TEXT}, out));
        assertNull(App.parseWatch(new String[] {App.WATCH, App.INSPECT, "a.html"}, out),
                "The flag must come after the paths");
    }

    @Test
    @Timeout(30)
    void watchReturnsErrorCodesForBadInput() throws IOException {
        PrintStream discard = new PrintStream(new ByteArrayOutputStream(), true, StandardCharsets.UTF_8);
        Path html = tempDir.resolve("note.html");
        Files.writeString(html, "<p>note</p>");

        assertEquals(2, App.run(new String[] {App.WATCH}, tempDir, discard));
        assertEquals(2, App.run(new String[] {App.WATCH, App.INSPECT}, tempDir, discard));
        assertEquals(2, App.run(new String[] {App.WATCH, "a.html", "b.pdf", "c.pdf"}, tempDir, discard));
        assertEquals(2, App.run(new String[] {App.WATCH, "a.html", "--bogus"}, tempDir, discard));
        assertEquals(2, App.run(new String[] {App.WATCH, "a.html", App.INSPECT, App.TEXT}, tempDir, discard));
        assertEquals(2, App.run(new String[] {App.WATCH, "a.html", "b.pdf", App.INSPECT, "extra"}, tempDir, discard));
        assertEquals(1, App.run(new String[] {App.WATCH, tempDir.resolve("missing.html").toString()}, tempDir, discard));
        assertEquals(1, App.run(new String[] {App.WATCH, html.toString(), html.toString()}, tempDir, discard));
    }

    @Test
    void watcherConvertsAgainAfterAnEditAndPrintsTheReport() throws IOException {
        Path html = tempDir.resolve("note.html");
        Files.writeString(html, "<p>first version</p>");
        Path pdf = tempDir.resolve("note.pdf");
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        DocumentWatcher watcher = App.watcherFor(new App.WatchOptions(html, pdf, true, false), out);

        Files.writeString(html, "<p>second version</p>");
        // A later time than the first write, whatever the file system's timestamp resolution.
        FileTime later = FileTime.from(Files.getLastModifiedTime(html).toInstant().plusSeconds(60));
        Files.setLastModifiedTime(html, later);
        assertFalse(watcher.poll());
        assertTrue(watcher.poll());

        String text = new PdfInspector().inspect(pdf, true).pages().get(0).text();
        assertTrue(text.contains("second version"), text);
        String output = bytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("PDF created: " + pdf.toAbsolutePath().normalize()), output);
        assertTrue(output.contains("Page 1/1  fonts="), output);
        assertFalse(output.contains("second version"), "--inspect prints no page text: " + output);
    }

    /** Runs the CLI with exit code 0 expected and returns what it printed. */
    private String runAndCapture(String... args) {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(bytes, true, StandardCharsets.UTF_8);
        assertEquals(0, App.run(args, tempDir, out));
        return bytes.toString(StandardCharsets.UTF_8);
    }
}
