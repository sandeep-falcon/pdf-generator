package dev.pdfgenerator;

import org.junit.jupiter.api.BeforeEach;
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
import java.time.Instant;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Drives {@link DocumentWatcher#poll()} and {@link DocumentWatcher#start()} directly, so no test
 * sleeps. Every write gets an explicit, later modification time, so detection never depends on the
 * file system's timestamp resolution.
 */
class DocumentWatcherTest {

    private static final Pattern PDF_CREATED = Pattern.compile("\\d\\d:\\d\\d:\\d\\d PDF created: ");

    @TempDir
    Path tempDir;

    private final ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
    private final ByteArrayOutputStream errBytes = new ByteArrayOutputStream();
    private final PrintStream out = new PrintStream(outBytes, true, StandardCharsets.UTF_8);
    private final PrintStream err = new PrintStream(errBytes, true, StandardCharsets.UTF_8);

    private Instant clock = Instant.parse("2026-01-01T00:00:00Z");
    private int builds;
    private Path html;
    private Path assets;
    private Path logo;
    private Path pdf;

    @BeforeEach
    void createDocument() throws IOException {
        html = tempDir.resolve("doc.html");
        assets = tempDir.resolve(DocumentWatcher.ASSETS_DIR);
        logo = assets.resolve("images").resolve("logo.png");
        pdf = tempDir.resolve("out").resolve("doc.pdf");
        write(html, "<p>one</p>");
        write(logo, "png");
        Files.createDirectories(assets.resolve("fonts"));
    }

    @Test
    void htmlChangeRebuildsAfterOneQuietPoll() throws IOException {
        DocumentWatcher watcher = watcher(this::countBuild);

        write(html, "<p>two</p>");

        assertFalse(watcher.poll(), "The first poll after a save only notices the change");
        assertTrue(watcher.poll(), "The second poll sees no further change and rebuilds");
        assertFalse(watcher.poll(), "Nothing changed since the rebuild");
        assertEquals(1, builds);
        String output = out();
        assertTrue(output.contains(" Changed: doc.html" + System.lineSeparator()), output);
        assertTrue(PDF_CREATED.matcher(output).find(), output);
        assertTrue(output.contains("PDF created: " + pdf.toAbsolutePath().normalize()), output);
    }

    @Test
    void noChangeNeverRebuilds() {
        DocumentWatcher watcher = watcher(this::countBuild);

        assertFalse(watcher.poll());
        assertFalse(watcher.poll());
        assertFalse(watcher.poll());
        assertEquals(0, builds);
        assertEquals("", out());
    }

    @Test
    void changedImageUnderAssetsRebuilds() throws IOException {
        DocumentWatcher watcher = watcher(this::countBuild);

        write(logo, "new png");

        assertRebuildsOnce(watcher);
        String expected = Path.of("assets", "images", "logo.png").toString();
        assertTrue(out().contains(" Changed: " + expected), out());
    }

    @Test
    void newFontRebuildsAlthoughTheHtmlDoesNotLinkIt() throws IOException {
        DocumentWatcher watcher = watcher(this::countBuild);

        write(assets.resolve("fonts").resolve("ARIALI.TTF"), "font");

        assertRebuildsOnce(watcher);
        assertTrue(out().contains(Path.of("assets", "fonts", "ARIALI.TTF").toString()), out());
    }

    @Test
    void deletedAssetRebuilds() throws IOException {
        DocumentWatcher watcher = watcher(this::countBuild);

        Files.delete(logo);

        assertRebuildsOnce(watcher);
        assertTrue(out().contains(Path.of("assets", "images", "logo.png").toString()), out());
    }

    @Test
    void otherHtmlFilesAndFilesOutsideAssetsAreIgnored() throws IOException {
        DocumentWatcher watcher = watcher(this::countBuild);

        write(tempDir.resolve("other.html"), "<p>other</p>");
        write(tempDir.resolve("notes.txt"), "notes");
        write(tempDir.resolve("images").resolve("stray.png"), "png");

        assertFalse(watcher.poll());
        assertFalse(watcher.poll());
        assertFalse(watcher.poll());
        assertEquals(0, builds);
    }

    @Test
    void listsAtMostThreeChangedFiles() throws IOException {
        DocumentWatcher watcher = watcher(this::countBuild);

        for (int i = 1; i <= 5; i++) {
            write(assets.resolve("images").resolve("img" + i + ".png"), "png");
        }

        assertRebuildsOnce(watcher);
        Matcher line = Pattern.compile(" Changed: ([^\\r\\n]*)").matcher(out());
        assertTrue(line.find(), out());
        assertEquals(3, line.group(1).split(", ").length, line.group(1));
        assertTrue(line.group(1).endsWith(" and 2 more"), line.group(1));
    }

    @Test
    void failedConversionIsReportedOnceAndWatchingContinues() throws IOException {
        DocumentWatcher watcher = watcher((h, p) -> {
            builds++;
            if (builds == 1) {
                throw new IOException("PDF is locked");
            }
        });

        write(html, "<p>two</p>");
        assertRebuildsOnce(watcher);
        assertFalse(watcher.poll(), "A failure must not be retried on every poll");
        assertEquals(1, count(err(), "Conversion failed: PDF is locked"), err());
        assertFalse(out().contains("PDF created"), out());

        write(html, "<p>three</p>");
        assertFalse(watcher.poll());
        assertTrue(watcher.poll());
        assertEquals(2, builds);
        assertTrue(PDF_CREATED.matcher(out()).find(), out());
        assertEquals(1, count(err(), "Conversion failed"), err());
    }

    @Test
    void failedReportIsPrintedAfterTheSuccessLine() throws IOException {
        DocumentWatcher watcher = new DocumentWatcher(html, pdf, this::countBuild, (h, p) -> {
            throw new IOException("unreadable");
        }, out, err);

        write(html, "<p>two</p>");
        assertRebuildsOnce(watcher);

        assertTrue(PDF_CREATED.matcher(out()).find(), out());
        assertTrue(err().contains(" Inspection failed: unreadable"), err());
    }

    @Test
    void reportRunsAfterEveryConversion() throws IOException {
        int[] reports = {0};
        DocumentWatcher watcher = new DocumentWatcher(html, pdf, this::countBuild, (h, p) -> reports[0]++, out, err);

        write(html, "<p>two</p>");
        assertRebuildsOnce(watcher);
        write(logo, "new png");
        assertRebuildsOnce(watcher);

        assertEquals(2, reports[0]);
    }

    @Test
    void editDuringConversionTriggersOneMoreRebuild() throws IOException {
        DocumentWatcher watcher = watcher((h, p) -> {
            builds++;
            if (builds == 1) {
                write(html, "<p>saved again while converting</p>");
            }
        });

        write(html, "<p>two</p>");
        assertFalse(watcher.poll());
        assertTrue(watcher.poll());
        assertFalse(watcher.poll(), "Notices the edit made during the conversion");
        assertTrue(watcher.poll(), "Rebuilds for it");
        assertFalse(watcher.poll());
        assertEquals(2, builds);
    }

    @Test
    void pdfWrittenIntoAssetsDoesNotRetrigger() throws IOException {
        Path pdfInAssets = assets.resolve("doc.pdf");
        DocumentWatcher watcher = new DocumentWatcher(html, pdfInAssets, (h, p) -> {
            builds++;
            write(p, "pdf " + builds);
        }, null, out, err);

        write(html, "<p>two</p>");
        assertRebuildsOnce(watcher);
        assertFalse(watcher.poll());
        assertFalse(watcher.poll());
        assertEquals(1, builds);
    }

    @Test
    void deletedHtmlFailsOnceAndRebuildsWhenRestored() throws IOException {
        DocumentWatcher watcher = watcher(new HtmlToPdfConverter()::convert);

        Files.delete(html);
        assertRebuildsOnce(watcher);
        assertTrue(err().contains("Conversion failed: HTML file not found: "), err());
        assertFalse(watcher.poll());

        write(html, "<p>back again</p>");
        assertRebuildsOnce(watcher);
        assertTrue(Files.size(pdf) > 0);
        assertTrue(PDF_CREATED.matcher(out()).find(), out());
        assertEquals(1, count(err(), "Conversion failed"), err());
    }

    @Test
    void startConvertsWhenThePdfIsMissing() {
        DocumentWatcher watcher = watcher(this::countBuild);

        watcher.start();

        assertEquals(1, builds);
        assertTrue(out().startsWith("Watching " + html.toAbsolutePath().normalize() + " and "
                + assets.toAbsolutePath().normalize() + " for changes. Press Ctrl+C to stop."), out());
        assertFalse(watcher.poll());
        assertFalse(watcher.poll());
        assertEquals(1, builds, "Start already converted the current files");
    }

    @Test
    void startConvertsWhenThePdfIsOlderThanAnAsset() throws IOException {
        write(pdf, "old pdf");
        write(logo, "newer png");
        DocumentWatcher watcher = watcher(this::countBuild);

        watcher.start();

        assertEquals(1, builds);
    }

    @Test
    void startSkipsConversionWhenThePdfIsUpToDate() throws IOException {
        write(pdf, "pdf newer than every input");
        DocumentWatcher watcher = watcher(this::countBuild);

        watcher.start();
        assertFalse(watcher.poll());
        assertFalse(watcher.poll());

        assertEquals(0, builds);
        assertFalse(out().contains("PDF created"), out());
    }

    @Test
    void startNamesOnlyTheHtmlWhenThereIsNoAssetsFolder() throws IOException {
        Path plainHtml = tempDir.resolve("plain").resolve("doc.html");
        write(plainHtml, "<p>no assets</p>");
        DocumentWatcher watcher = new DocumentWatcher(plainHtml, pdf, this::countBuild, null, out, err);

        watcher.start();

        assertTrue(out().startsWith("Watching " + plainHtml.toAbsolutePath().normalize()
                + " for changes. Press Ctrl+C to stop."), out());
    }

    @Test
    @Timeout(10)
    void runReturnsWhenInterrupted() throws InterruptedException {
        DocumentWatcher watcher = watcher(this::countBuild);
        Thread thread = new Thread(watcher::run);

        thread.start();
        thread.interrupt();
        thread.join(5_000);

        assertFalse(thread.isAlive());
    }

    private DocumentWatcher watcher(DocumentWatcher.Step convert) {
        return new DocumentWatcher(html, pdf, convert, null, out, err);
    }

    private void countBuild(Path htmlFile, Path pdfFile) {
        builds++;
    }

    /** A change is noticed by one poll and rebuilt by the next. */
    private static void assertRebuildsOnce(DocumentWatcher watcher) {
        assertFalse(watcher.poll(), "The first poll after a change only notices it");
        assertTrue(watcher.poll(), "The second poll rebuilds");
    }

    /** Writes the file with a later modification time than every earlier write in this test. */
    private void write(Path file, String content) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, content, StandardCharsets.UTF_8);
        clock = clock.plusSeconds(10);
        Files.setLastModifiedTime(file, FileTime.from(clock));
    }

    private String out() {
        return outBytes.toString(StandardCharsets.UTF_8);
    }

    private String err() {
        return errBytes.toString(StandardCharsets.UTF_8);
    }

    private static int count(String text, String part) {
        return text.split(Pattern.quote(part), -1).length - 1;
    }
}
