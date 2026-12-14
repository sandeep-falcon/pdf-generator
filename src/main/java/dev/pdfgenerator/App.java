package dev.pdfgenerator;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Command-line entry point.
 *
 * <pre>
 * java -jar target/pdf-generator.jar &lt;input.html&gt; [output.pdf]
 * java -jar target/pdf-generator.jar --inspect &lt;file.pdf&gt; [--text]
 * java -jar target/pdf-generator.jar --watch &lt;input.html&gt; [output.pdf] [--inspect | --text]
 * </pre>
 *
 * When {@code output.pdf} is omitted, the PDF is written to {@code output/<same name>.pdf} in the
 * current folder. {@code --inspect} prints the pages, fonts and images of an existing PDF, and its
 * text with {@code --text}. {@code --watch} keeps running and converts again whenever the HTML or a
 * file under its {@code assets} folder changes (see {@link DocumentWatcher}).
 */
public final class App {

    static final Path DEFAULT_OUTPUT_DIR = Path.of("output");
    static final String INSPECT = "--inspect";
    static final String TEXT = "--text";
    static final String WATCH = "--watch";

    /** Parsed {@code --watch} arguments. {@code text} implies {@code inspect}. */
    record WatchOptions(Path html, Path pdf, boolean inspect, boolean text) {
    }

    private static final int OK = 0;
    private static final int FAILURE = 1;
    private static final int BAD_USAGE = 2;

    private App() {
    }

    public static void main(String[] args) {
        System.exit(run(args, DEFAULT_OUTPUT_DIR));
    }

    static int run(String[] args, Path defaultOutputDir) {
        return run(args, defaultOutputDir, System.out);
    }

    /** Same as {@link #run(String[], Path)}, writing normal output to {@code out} so tests can read it. */
    static int run(String[] args, Path defaultOutputDir, PrintStream out) {
        if (args.length == 1 && (args[0].equals("-h") || args[0].equals("--help"))) {
            printUsage(out);
            return OK;
        }
        if (args.length >= 1 && args[0].equals(INSPECT)) {
            return inspect(args, out);
        }
        if (args.length >= 1 && args[0].equals(WATCH)) {
            return watch(args, defaultOutputDir, out);
        }
        if (args.length < 1 || args.length > 2) {
            printUsage(out);
            return BAD_USAGE;
        }

        Path input = Path.of(args[0]);
        Path output = args.length == 2 ? Path.of(args[1]) : defaultOutputFor(input, defaultOutputDir);

        try {
            new HtmlToPdfConverter().convert(input, output);
        } catch (IOException | RuntimeException e) {
            System.err.println("Conversion failed: " + e.getMessage());
            return FAILURE;
        }
        out.println("PDF created: " + output.toAbsolutePath().normalize());
        return OK;
    }

    /** Handles {@code --inspect <file.pdf> [--text]}. */
    private static int inspect(String[] args, PrintStream out) {
        boolean validCount = args.length == 2 || (args.length == 3 && args[2].equals(TEXT));
        if (!validCount) {
            printUsage(out);
            return BAD_USAGE;
        }
        boolean includeText = args.length == 3;
        try {
            out.print(formatReport(new PdfInspector().inspect(Path.of(args[1]), includeText)));
        } catch (IOException | RuntimeException e) {
            System.err.println("Inspection failed: " + e.getMessage());
            return FAILURE;
        }
        return OK;
    }

    /**
     * Handles {@code --watch <input.html> [output.pdf] [--inspect | --text]}. Runs until the process
     * is stopped (Ctrl+C); it only returns early for bad arguments or a missing HTML file.
     */
    private static int watch(String[] args, Path defaultOutputDir, PrintStream out) {
        WatchOptions options = parseWatch(args, defaultOutputDir);
        if (options == null) {
            printUsage(out);
            return BAD_USAGE;
        }
        // Checked once here, so a wrong name fails at once; later failures only print and keep watching.
        Path html = options.html().toAbsolutePath().normalize();
        Path pdf = options.pdf().toAbsolutePath().normalize();
        if (!Files.isRegularFile(html)) {
            System.err.println("Watch failed: HTML file not found: " + html);
            return FAILURE;
        }
        if (html.equals(pdf)) {
            System.err.println("Watch failed: Output path must differ from the input HTML file: " + pdf);
            return FAILURE;
        }
        watcherFor(options, out).run();
        return OK;
    }

    /**
     * Parses {@code --watch <input.html> [output.pdf] [--inspect | --text]}; the flag, if any, comes
     * last. Returns null for anything else. Without {@code output.pdf}, the PDF goes to
     * {@link #defaultOutputFor}, as in convert mode.
     */
    static WatchOptions parseWatch(String[] args, Path defaultOutputDir) {
        if (args.length < 2 || !args[0].equals(WATCH)) {
            return null;
        }
        int end = args.length;
        boolean inspect = false;
        boolean text = false;
        if (args[end - 1].equals(INSPECT)) {
            inspect = true;
            end--;
        } else if (args[end - 1].equals(TEXT)) {
            inspect = true;
            text = true;
            end--;
        }
        int positional = end - 1;
        if (positional < 1 || positional > 2) {
            return null;
        }
        for (int i = 1; i < end; i++) {
            if (args[i].startsWith("--")) {
                return null;
            }
        }
        Path html = Path.of(args[1]);
        Path pdf = positional == 2 ? Path.of(args[2]) : defaultOutputFor(html, defaultOutputDir);
        return new WatchOptions(html, pdf, inspect, text);
    }

    /**
     * A watcher that converts with {@link HtmlToPdfConverter} and, with {@code --inspect} or
     * {@code --text}, prints the {@link #formatReport} of the new PDF after every conversion.
     */
    static DocumentWatcher watcherFor(WatchOptions options, PrintStream out) {
        DocumentWatcher.Step report = null;
        if (options.inspect()) {
            boolean includeText = options.text();
            report = (html, pdf) -> out.print(formatReport(new PdfInspector().inspect(pdf, includeText)));
        }
        return new DocumentWatcher(options.html(), options.pdf(), new HtmlToPdfConverter()::convert, report,
                out, System.err);
    }

    /**
     * One line per page, such as {@code Page 1/2  fonts=Arial,Arial-Bold  images=2}, each followed by
     * the page text when the report includes it.
     */
    static String formatReport(PdfInspector.Report report) {
        StringBuilder sb = new StringBuilder();
        for (PdfInspector.PageInfo page : report.pages()) {
            String fonts = page.fonts().isEmpty() ? "(none)" : String.join(",", page.fonts());
            sb.append("Page ").append(page.number()).append('/').append(report.pageCount())
                    .append("  fonts=").append(fonts)
                    .append("  images=").append(page.images())
                    .append(System.lineSeparator());
            if (page.text() != null) {
                sb.append(page.text().strip()).append(System.lineSeparator())
                        .append(System.lineSeparator());
            }
        }
        return sb.toString();
    }

    /** Returns {@code <outputDir>/<same name>.pdf} for the given HTML file. */
    static Path defaultOutputFor(Path htmlFile, Path outputDir) {
        String name = htmlFile.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String baseName = dot > 0 ? name.substring(0, dot) : name;
        return outputDir.resolve(baseName + ".pdf");
    }

    private static void printUsage(PrintStream out) {
        out.println("""
                Usage: java -jar pdf-generator.jar <input.html> [output.pdf]
                       java -jar pdf-generator.jar --inspect <file.pdf> [--text]
                       java -jar pdf-generator.jar --watch <input.html> [output.pdf] [--inspect | --text]

                Converts a single-file HTML document into a PDF. Images and fonts are loaded
                from the assets folder next to the HTML file.
                If output.pdf is omitted, the PDF is written to output\\<name>.pdf.

                --inspect prints one line per page with the fonts and image count of a PDF.
                --text also prints each page's text.
                --watch converts again whenever the HTML or a file under its assets folder
                changes; Ctrl+C stops. With --inspect or --text, the report is printed after
                every conversion.""");
    }
}
