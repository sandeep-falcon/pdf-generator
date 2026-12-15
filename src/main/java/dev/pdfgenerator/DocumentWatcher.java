package dev.pdfgenerator;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * Converts an HTML document again whenever the HTML file or any file under the {@code assets} folder
 * next to it changes, so a template can be edited with the PDF open beside it.
 *
 * <p>The whole {@code assets} folder is watched, not only the files the HTML links to, because fonts
 * in {@code assets/fonts} are used without being linked. An edit to an asset that only another
 * template uses rebuilds this one too, which costs a second and does no harm.
 *
 * <p>It polls modification times and sizes every {@link #POLL_INTERVAL} instead of using
 * {@link java.nio.file.WatchService}: that service doesn't watch subfolders, and on macOS it falls back
 * to slow polling anyway. A rebuild only starts once a poll sees the same files as the poll before it,
 * because many editors save in several steps (write a temporary file, delete, rename) and converting
 * in the middle of that would read a half-saved file.
 *
 * <p>Failures are printed and watching goes on: a typo in the HTML, or a PDF viewer that locks the
 * file, must not end the session.
 */
final class DocumentWatcher {

    /** How often the files are checked. A rebuild starts 1 to 2 intervals after a save. */
    static final Duration POLL_INTERVAL = Duration.ofMillis(500);

    /** Folder next to the HTML file whose files, in any subfolder, trigger a rebuild. */
    static final String ASSETS_DIR = "assets";

    private static final int MAX_LISTED_CHANGES = 3;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    /** One step of a rebuild, such as converting the HTML or printing a report of the PDF. */
    @FunctionalInterface
    interface Step {
        void run(Path html, Path pdf) throws IOException;
    }

    /** What a poll remembers about one file. Size catches edits within one timestamp tick. */
    record FileState(FileTime modified, long size) {
    }

    private final Path html;
    private final Path pdf;
    private final Path htmlFolder;
    private final Path assetsDir;
    private final Step convert;
    private final Step report;
    private final PrintStream out;
    private final PrintStream err;

    /** The files as they were when the last rebuild started; null if that snapshot failed. */
    private Map<Path, FileState> lastBuilt;
    /** The files as the previous poll saw them; null if that poll caught a file mid-save. */
    private Map<Path, FileState> previous;

    /**
     * @param convert writes {@code pdfFile} from {@code htmlFile}
     * @param report  runs after each successful conversion, or {@code null} for none
     * @param out     receives the start, change and success lines and anything {@code report} prints
     * @param err     receives conversion and report failures
     */
    DocumentWatcher(Path htmlFile, Path pdfFile, Step convert, Step report, PrintStream out, PrintStream err) {
        this.html = htmlFile.toAbsolutePath().normalize();
        this.pdf = pdfFile.toAbsolutePath().normalize();
        this.htmlFolder = html.getParent();
        this.assetsDir = htmlFolder.resolve(ASSETS_DIR);
        this.convert = Objects.requireNonNull(convert, "convert");
        this.report = report;
        this.out = Objects.requireNonNull(out, "out");
        this.err = Objects.requireNonNull(err, "err");
        this.lastBuilt = snapshot();
        this.previous = lastBuilt;
    }

    /** Prints what is watched, then checks the files every {@link #POLL_INTERVAL} until interrupted. */
    void run() {
        start();
        try {
            while (!Thread.currentThread().isInterrupted()) {
                Thread.sleep(POLL_INTERVAL.toMillis());
                poll();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Prints what is watched, and converts once if the PDF is missing or older than a watched file.
     * The launchers convert before they start watching, so normally nothing is converted twice.
     */
    void start() {
        if (Files.isDirectory(assetsDir)) {
            out.println("Watching " + html + " and " + assetsDir + " for changes. Press Ctrl+C to stop.");
        } else {
            out.println("Watching " + html + " for changes. Press Ctrl+C to stop.");
        }
        Map<Path, FileState> current = snapshot();
        if (pdfIsOutdated(current)) {
            build();
        }
        lastBuilt = current;
        previous = current;
    }

    /**
     * Checks the files once. Rebuilds when they differ from the last rebuild and haven't changed
     * since the previous poll.
     *
     * @return true if a rebuild ran, whether or not it succeeded
     */
    boolean poll() {
        Map<Path, FileState> current = snapshot();
        if (current == null || !current.equals(previous)) {
            previous = current;
            return false;
        }
        if (current.equals(lastBuilt)) {
            return false;
        }
        out.println(timestamp() + " Changed: " + describeChanges(lastBuilt == null ? Map.of() : lastBuilt, current));
        // Taken before converting, so an edit made while the conversion runs triggers one more rebuild.
        lastBuilt = current;
        build();
        return true;
    }

    /**
     * Modification time and size of the HTML file and every regular file under the assets folder,
     * without the PDF itself, so a PDF written into assets can't trigger a rebuild of its own. Returns
     * null when a file disappears during the walk, which editors cause while saving.
     */
    Map<Path, FileState> snapshot() {
        Map<Path, FileState> files = new TreeMap<>();
        try {
            addFile(files, html);
            if (Files.isDirectory(assetsDir)) {
                try (Stream<Path> paths = Files.walk(assetsDir)) {
                    paths.filter(path -> !path.equals(pdf)).forEach(path -> addFile(files, path));
                }
            }
        } catch (IOException | UncheckedIOException e) {
            return null;
        }
        return files;
    }

    private static void addFile(Map<Path, FileState> files, Path file) {
        try {
            BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
            if (attributes.isRegularFile()) {
                files.put(file, new FileState(attributes.lastModifiedTime(), attributes.size()));
            }
        } catch (NoSuchFileException e) {
            // Deleted: leaving it out is how a snapshot records a deletion.
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private boolean pdfIsOutdated(Map<Path, FileState> current) {
        if (current == null || !Files.isRegularFile(pdf)) {
            return true;
        }
        try {
            FileTime pdfTime = Files.getLastModifiedTime(pdf);
            return current.values().stream().anyMatch(file -> file.modified().compareTo(pdfTime) > 0);
        } catch (IOException e) {
            return true;
        }
    }

    /** Converts, then runs the report step. Failures are printed, never thrown, so watching goes on. */
    private void build() {
        try {
            convert.run(html, pdf);
        } catch (IOException | RuntimeException e) {
            err.println(timestamp() + " Conversion failed: " + e.getMessage());
            return;
        }
        out.println(timestamp() + " PDF created: " + pdf);
        if (report == null) {
            return;
        }
        try {
            report.run(html, pdf);
        } catch (IOException | RuntimeException e) {
            err.println(timestamp() + " Inspection failed: " + e.getMessage());
        }
    }

    /** Added, removed and modified files relative to the HTML folder, at most three by name. */
    private String describeChanges(Map<Path, FileState> before, Map<Path, FileState> after) {
        Set<Path> changed = new TreeSet<>();
        after.forEach((path, state) -> {
            if (!state.equals(before.get(path))) {
                changed.add(path);
            }
        });
        before.keySet().stream().filter(path -> !after.containsKey(path)).forEach(changed::add);

        List<String> names = changed.stream().map(path -> htmlFolder.relativize(path).toString()).toList();
        String listed = String.join(", ", names.subList(0, Math.min(MAX_LISTED_CHANGES, names.size())));
        if (names.size() > MAX_LISTED_CHANGES) {
            listed += " and " + (names.size() - MAX_LISTED_CHANGES) + " more";
        }
        return listed;
    }

    private static String timestamp() {
        return LocalTime.now().format(TIME);
    }
}
