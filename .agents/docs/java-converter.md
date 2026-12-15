# Java code

All classes are in `src/main/java/dev/pdfgenerator/`, package `dev.pdfgenerator`.
Every class is `final`. Members that tests need are package-private, not public.

## HtmlToPdfConverter

`public void convert(Path htmlFile, Path pdfFile) throws IOException`

1. Normalises both paths to absolute.
2. Throws `FileNotFoundException("HTML file not found: <path>")` if the HTML file doesn't exist.
3. Throws `IllegalArgumentException` if the output path equals the input path.
4. Creates missing parent folders of the PDF. An existing PDF is overwritten.
5. Builds `ConverterProperties`:
   - `setBaseUri(<HTML folder URI>)`, so relative `src`/`url()` paths resolve next to the HTML.
   - If `<HTML folder>/assets/fonts` exists (`FONTS_DIR`, package-private constant), sets a font
     provider from `fontProviderWith(fontsDir)`.
6. Calls `HtmlConverter.convertToPdf(File, File, ConverterProperties)`. On `IOException` or
   `RuntimeException` it deletes the partial PDF and rethrows.

`fontProviderWith(Path)` creates `new DefaultFontProvider(true, true, false)`: register standard PDF
fonts, register pdfHTML's shipped fonts, don't register system fonts. It then walks `fontsDir`
recursively, keeps files matching `(?i).+\.(ttf|otf)`, sorts them, and adds each with
`addFont(Files.readAllBytes(file))`. A font that returns `false` is logged as
`WARN HtmlToPdfConverter - Skipped font <path> (not a valid font, or already registered)`.

## PdfInspector

`public Report inspect(Path pdfFile, boolean includeText) throws IOException`

- `record Report(int pageCount, List<PageInfo> pages)`
- `record PageInfo(int number, List<String> fonts, int images, String text)`
  - `number` starts at 1.
  - `fonts`: `BaseFont` names in the page's `/Font` resources, subset prefix (`ABCDEF+`) removed,
    sorted, no duplicates. Arial from `assets/fonts` shows as `ArialMT` and `Arial-BoldMT`.
  - `images`: entries in the page's `/XObject` resources with subtype `Image` or `Form`. SVG
    images become `Form` XObjects. It counts image resources, not how often each is drawn.
  - `text`: `PdfTextExtractor.getTextFromPage`, or `null` when `includeText` is false.
- Throws `FileNotFoundException("PDF file not found: <path>")` for a missing file.
- Package-private helpers `fontNames(PdfPage)` and `imageCount(PdfPage)` are reused by tests.
- Content inside running elements and margin boxes (repeating headers, page-number footers) is
  included, because it is drawn on the page.

## App

- `main` calls `System.exit(run(args, DEFAULT_OUTPUT_DIR))`, where `DEFAULT_OUTPUT_DIR` is `output`.
- `run(String[], Path)` delegates to `run(String[], Path, PrintStream out)` with `System.out`. Tests
  pass their own stream to read the output. Error messages always go to `System.err`.
- Mode selection: `-h`/`--help` alone → usage, exit 0. First argument `--inspect` (`INSPECT`) →
  inspect mode, optional third argument must be `--text` (`TEXT`). First argument `--watch`
  (`WATCH`) → watch mode. Otherwise 1 or 2 arguments → convert; anything else → usage, exit 2.
- Watch mode: `parseWatch(String[], Path)` returns a `WatchOptions(html, pdf, inspect, text)` record
  or null (usage, exit 2). It accepts 1 or 2 paths that don't start with `--`, then at most one of
  `--inspect`/`--text` as the last argument; `--text` sets both flags. The PDF defaults to
  `defaultOutputFor`. Before watching, a missing HTML or `pdf == html` prints `Watch failed: ...`
  and returns 1. `watcherFor(WatchOptions, PrintStream)` builds the `DocumentWatcher` (convert with
  `HtmlToPdfConverter`, report with `formatReport` when inspecting, errors to `System.err`), then
  `run()` blocks until the JVM is stopped.
- `defaultOutputFor(Path html, Path outputDir)` → `<outputDir>/<name without last extension>.pdf`.
- `formatReport(Report)` builds the inspect output described in
  [cli-and-scripts.md#inspect-output](cli-and-scripts.md#inspect-output).

## DocumentWatcher

Package-private. `new DocumentWatcher(html, pdf, convert, report, out, err)`; `Step` is
`(Path html, Path pdf) throws IOException`, `report` may be null. Output lines are in
[cli-and-scripts.md#watch-output](cli-and-scripts.md#watch-output).

- `snapshot()`: `FileState(lastModifiedTime, size)` of the HTML file and every regular file under
  `<HTML folder>/assets` (`ASSETS_DIR`, `Files.walk`), without the PDF path, so a PDF written into
  `assets` can't retrigger. A missing file is left out (that's how a deletion shows). Returns null if
  a file vanishes mid-walk.
- State: `lastBuilt` (snapshot taken just before the last rebuild started) and `previous` (last poll).
  The constructor sets both to the current snapshot.
- `poll()`: snapshot differs from `previous` (or is null) → remember it, false. Equals `lastBuilt` →
  false. Otherwise print `Changed:`, set `lastBuilt`, rebuild, return true (even if it failed). So a
  save is rebuilt on the second poll, an edit during a conversion causes one more rebuild, and a
  failure prints once.
- Rebuild: `convert`; on `IOException | RuntimeException` print `Conversion failed` to `err` and skip
  the report. Then `PDF created:`, then `report`, whose failure prints `Inspection failed`. Nothing is
  thrown, so watching never stops.
- `start()`: prints `Watching ...`; converts only when the PDF is missing or older than a file in the
  snapshot.
- `run()`: `start()`, then `sleep(POLL_INTERVAL)` (500 ms) → `poll()` until interrupted.

## Logging

iText logs through SLF4J; `slf4j-simple` (runtime scope) prints to stderr. Settings are in
`src/main/resources/simplelogger.properties`: `defaultLogLevel=warn`, short logger names, no thread
names. Set `info` or `debug` there to see more. The file is packaged into the jar, so a change needs
a rebuild (the staleness check in `pdf.ps1` covers `src/main/**`).

## Where to add features

| Feature | Put it in | Notes |
|---------|-----------|-------|
| Converter option (page size, default CSS, custom resource retriever, media type) | `HtmlToPdfConverter.convert`, on `ConverterProperties` before `convertToPdf` | Add a constructor or overload; keep `convert(Path, Path)` behaviour unchanged. |
| New font rules | `fontProviderWith` | Keep loading from bytes. |
| New CLI flag or mode | `App.run(String[], Path, PrintStream)` + `printUsage` | Reuse exit codes 0/1/2. Then add the switch to `pdf.ps1` and `pdf`. |
| What triggers a watch rebuild, or its timing | `DocumentWatcher.snapshot` / `POLL_INTERVAL` | Test with `poll()`/`start()` directly, no sleeps ([testing.md#patterns-to-copy](testing.md#patterns-to-copy)). |
| More inspection data | `PdfInspector.PageInfo` + `App.formatReport` | Keep one line per page. |
| New dependency | `pom.xml` | Check the shade plugin still builds; iText modules go in the pinned list ([architecture.md#dependency-pinning](architecture.md#dependency-pinning)). |

Every change needs tests in the matching `*Test` class ([testing.md](testing.md)) and a README update
if users see it.
