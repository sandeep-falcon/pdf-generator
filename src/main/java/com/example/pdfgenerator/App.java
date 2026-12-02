package com.example.pdfgenerator;

import java.io.IOException;
import java.nio.file.Path;

/**
 * Command-line entry point.
 *
 * <pre>
 * java -jar target/pdf-generator.jar &lt;input.html&gt; [output.pdf]
 * </pre>
 *
 * When {@code output.pdf} is omitted, the PDF is written next to the HTML file with the same name.
 */
public final class App {

    private static final int OK = 0;
    private static final int CONVERSION_FAILED = 1;
    private static final int BAD_USAGE = 2;

    private App() {
    }

    public static void main(String[] args) {
        System.exit(run(args));
    }

    static int run(String[] args) {
        if (args.length == 1 && (args[0].equals("-h") || args[0].equals("--help"))) {
            printUsage();
            return OK;
        }
        if (args.length < 1 || args.length > 2) {
            printUsage();
            return BAD_USAGE;
        }

        Path input = Path.of(args[0]);
        Path output = args.length == 2 ? Path.of(args[1]) : defaultOutputFor(input);

        try {
            new HtmlToPdfConverter().convert(input, output);
        } catch (IOException | RuntimeException e) {
            System.err.println("Conversion failed: " + e.getMessage());
            return CONVERSION_FAILED;
        }
        System.out.println("PDF created: " + output.toAbsolutePath().normalize());
        return OK;
    }

    /** Returns {@code <same folder>/<same name>.pdf} for the given HTML file. */
    static Path defaultOutputFor(Path htmlFile) {
        String name = htmlFile.getFileName().toString();
        int dot = name.lastIndexOf('.');
        String baseName = dot > 0 ? name.substring(0, dot) : name;
        return htmlFile.resolveSibling(baseName + ".pdf");
    }

    private static void printUsage() {
        System.out.println("""
                Usage: java -jar pdf-generator.jar <input.html> [output.pdf]

                Converts an HTML file (and the CSS/images it links to) into a PDF.
                If output.pdf is omitted, the PDF is written next to the HTML file.""");
    }
}
