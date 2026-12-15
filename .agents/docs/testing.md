# Testing

JUnit Jupiter 6 (via the `junit-bom`), in `src/test/java/dev/pdfgenerator/`.

Run: `.\mvnw.cmd -B -ntp package` from the repo root (see
[cli-and-scripts.md#running-from-an-agent-shell](cli-and-scripts.md#running-from-an-agent-shell)).
Look for `Tests run: N, Failures: 0, Errors: 0` and `BUILD SUCCESS`. The `pdf.ps1` build skips tests,
so it is not a substitute.

## CI

`.github/workflows/build.yml` runs on every pull request and every push to `main`, on Windows, macOS
and Linux with Java 21 and 25 (six jobs). Each job runs `mvnw package` (all tests), then the launcher
for that OS with `-All -Inspect` (`pdf.cmd` on Windows, `./pdf` elsewhere), and uploads `output/*.pdf`
as an artifact. A launcher change that breaks one OS fails its job. Console `WARN` lines don't fail
the job; [pdf-verification](../skills/pdf-verification/SKILL.md) still decides whether a PDF is right.

## Test classes

| Class | Covers |
|-------|--------|
| `HtmlToPdfConverterTest` | Simple HTML + nested output folders; `templates/invoice.html` (text, `Page 1 of 1` footer, logo XObject, Arial); fonts from an `assets/fonts` folder next to the HTML; missing HTML; refusing to overwrite the input. |
| `PdfInspectorTest` | Invoice report (1 page, Arial, ≥ 1 image, no text unless asked); subset prefix removed; per-page text on a 2-page document; missing PDF. |
| `AppTest` | `defaultOutputFor`; writing to the default output folder; exit codes; `--inspect` output, `--text`, and its error exit codes; `parseWatch` forms, `--watch` exit codes 1/2, and `watcherFor` converting a real edit and printing the report. |
| `DocumentWatcherTest` | Rebuild on the second poll after an HTML, image, new-font or deleted-asset change; other `.html` and files outside `assets` ignored; `Changed:` lists at most 3; conversion and report failures print once and watching goes on; the report runs after every conversion; a deleted HTML fails once and rebuilds when restored; edit during a conversion rebuilds again; a PDF inside `assets` doesn't retrigger; `start()` converts only for a missing or older PDF and names only the HTML when there is no `assets` folder; `run()` returns when interrupted. |

## Patterns to copy

- `@TempDir Path tempDir` for every file a test writes. Never write into `templates/` or `output/`.
- `TEMPLATES = Path.of("templates")`: Maven runs tests from the repo root, so template paths are relative.
- Inline HTML: `Files.writeString(tempDir.resolve("x.html"), "<p>...</p>")`, then convert.
- Fonts in a temp document: create `tempDir.resolve(HtmlToPdfConverter.FONTS_DIR)` and copy a font
  from `templates/assets/fonts`.
- Read the PDF back to assert, never assert on bytes:
  - `new PdfInspector().inspect(pdf, true)` for page count, fonts, image count, text.
  - Or `PdfDocument` + `PdfTextExtractor.getTextFromPage` inside try-with-resources.
  - `PdfInspector.fontNames(page)` / `imageCount(page)` for a single `PdfPage`.
- CLI output: call `App.run(args, tempDir, printStream)` with a `PrintStream` over a
  `ByteArrayOutputStream` (see `AppTest.runAndCapture`).
- Failure cases: `assertThrows(FileNotFoundException.class, ...)` and check the message names the path.
- Watch behaviour: call `DocumentWatcher.poll()` and `start()` directly, never `run()` with sleeps. After
  each write, set a later time with `Files.setLastModifiedTime`, so a change never depends on the file
  system's timestamp resolution (`DocumentWatcherTest.write`). A change needs two polls: `assertFalse`,
  then `assertTrue`. Pass a lambda `Step` that counts calls or throws, and a capturing `PrintStream`.
- A test that could block (anything reaching `App.run` with `--watch`) gets `@Timeout`.
- Put the failure detail in the assertion message, e.g. `assertTrue(text.contains("X"), text)`.

## Expected noise

- `Conversion failed: ...` and `Inspection failed: ...` lines on stderr come from the error-code tests.
- On Java 24+, tests that read PDFs print a `WARNING: ... sun.misc.Unsafe::invokeCleaner` block.
  It comes from iText and is harmless.

## Template changes

Templates have no unit tests of their own. Verify them with
[pdf-verification](../skills/pdf-verification/SKILL.md). `templates/invoice.html` is used by tests: if
you change its text, total, footer, logo or fonts, update `HtmlToPdfConverterTest` and
`PdfInspectorTest`.
