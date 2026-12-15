# Architecture

Read this only when a change adds a component, moves responsibilities between components, or changes
a design decision below. Template and CSS work never needs it.

## Components

```mermaid
flowchart LR
    U[User or agent] -->|.\pdf name| CMD[pdf.cmd]
    CMD -->|powershell.exe -ExecutionPolicy Bypass| PS[scripts/pdf.ps1]
    PS -->|mvnw.cmd package -DskipTests<br/>only when stale| JAR[(target/pdf-generator.jar)]
    PS -->|java -jar jar html pdf| APP[App]
    PS -->|java -jar jar --inspect pdf| APP
    PS -->|java -jar jar --watch html pdf<br/>only with -Watch| APP
    APP --> CONV[HtmlToPdfConverter]
    APP --> INSP[PdfInspector]
    APP --> WATCH[DocumentWatcher]
    WATCH -->|on every change| CONV
    HTML -.->|polled every 500 ms| WATCH
    ASSETS -.->|polled every 500 ms| WATCH
    CONV -->|HtmlConverter.convertToPdf| ITEXT[iText pdfHTML 6.3.4<br/>Core 9.8.1]
    INSP -->|PdfReader, PdfTextExtractor| ITEXT
    HTML[templates/name.html] --> CONV
    ASSETS[templates/assets/fonts, images] --> CONV
    CONV --> PDF[output/name.pdf]
    PDF --> INSP
```

| Component | File | Responsibility |
|-----------|------|----------------|
| One-step command | `pdf.cmd` | Runs `scripts\pdf.ps1` with `-ExecutionPolicy Bypass` and passes all arguments through. |
| Orchestration script | `scripts/pdf.ps1` | Resolves the document (or every template with `-All`), finds Java, rebuilds the jar when stale, converts, inspects, opens the PDF, and hands over to `--watch` with `-Watch`. |
| macOS/Linux command | `pdf` | POSIX `sh` port of `pdf.ps1` for `./pdf <name>` ([details](cli-and-scripts.md#pdf-macos-and-linux)). |
| CLI entry point | `src/main/java/.../App.java` | Parses arguments, picks convert, `--inspect` or `--watch` mode, maps results to exit codes. |
| Converter | `src/main/java/.../HtmlToPdfConverter.java` | Configures pdfHTML (base URI, fonts) and writes the PDF. |
| Inspector | `src/main/java/.../PdfInspector.java` | Reads a PDF back and reports pages, fonts, images, text. |
| Watcher | `src/main/java/.../DocumentWatcher.java` | `--watch`: polls the HTML and its `assets/` folder and converts again after each change. |
| Logging config | `src/main/resources/simplelogger.properties` | Shows iText warnings on the console (level `warn`). |
| Build | `pom.xml`, `mvnw.cmd`, `.mvn/wrapper/` | Compiles, tests, shades everything into one runnable jar. |
| Documents | `templates/*.html`, `templates/assets/` | The templates and the files they reference. |
| Output | `output/` | Generated PDFs. Ignored by git, like `target/` and `*.pdf`. |

Java package: `dev.pdfgenerator` (same as the Maven groupId). Class details are in [java-converter.md](java-converter.md).

## Design decisions

| Decision | Reason |
|----------|--------|
| Base URI is the HTML file's folder | Templates reference `assets/...` relatively, so any folder with an `assets/` next to the HTML works. |
| Fonts in `assets/fonts` are registered automatically | `font-family: "Arial"` works without `@font-face`. Production does the same. |
| Font files are loaded as bytes, not by path | iText keeps fonts it opened by path locked until the JVM exits. On Windows that blocked editing fonts and broke JUnit `@TempDir` cleanup. |
| `DefaultFontProvider(true, true, false)` | Standard PDF fonts and pdfHTML's bundled fonts, but no system fonts, so output doesn't depend on the machine. |
| Partial PDF is deleted when conversion fails | A half-written file must never look like a result. |
| One shaded jar (`maven-shade-plugin`) | `java -jar target\pdf-generator.jar` runs with no classpath setup. Signature files and `module-info.class` are excluded because they break or don't apply in a merged jar. |
| `pdf.cmd` wraps `pdf.ps1` | Windows PowerShell 5.1 execution policy is `Restricted` on this machine; `-ExecutionPolicy Bypass` applies to this one script only. |
| `pdf.ps1` is Windows PowerShell 5.1 compatible and ASCII only | `pdf.cmd` starts `powershell.exe` (5.1), not `pwsh`. 5.1 reads a script without a BOM in the ANSI code page, so non-ASCII characters are misread. |
| `pdf.ps1` finds Java itself | Terminals started before Java was installed have a stale `PATH`. |
| `pdf` is plain `sh`, not a `pwsh` wrapper | macOS doesn't ship PowerShell, and zsh reads `.\pdf` as `.pdf`, so Mac users need `./pdf` with no extra install. |
| Rebuild only when `pom.xml` or `src/main/**` is newer than the jar | Editing HTML, CSS, images or fonts never needs a build. |
| `--inspect` in the same jar | Agents and the user can check a PDF without a viewer or extra tools. |
| Watch loop in Java (`--watch`); the launchers only pass `-Watch` on | One implementation with JUnit tests for all three OSes, and the JVM stays warm, so only the first conversion pays start-up. Java code changes need a restart. |
| Polling mtime + size every 500 ms, not `WatchService` | `WatchService` doesn't watch subfolders and falls back to slow polling on macOS. A rebuild waits for one unchanged poll, because editors save in several steps. |
| Watch the whole `assets/` folder, not only files the HTML links | Fonts in `assets/fonts` are used without a link. An unrelated asset edit costs one harmless rebuild; parsing the HTML for paths would be more code and edge cases (user's choice). |
| Watch mode never exits on a conversion error and doesn't reopen the PDF | A typo or a locking viewer (Adobe) must not end the session; reopening piles up viewer windows. Reloading viewers (SumatraPDF, Skim, Evince) show each rebuild. |

## Dependency pinning

`html2pdf` 6.3.4 declares iText Core 9.8.0. `pom.xml` pins every Core module (`kernel`, `io`,
`commons`, `layout`, `forms`, `svg`, `styled-xml-parser`, `pdfa`, `pdfua`, `bouncy-castle-connector`)
to `itext.version` 9.8.1 in `dependencyManagement`, a security patch that iText's compatibility matrix
lists as compatible with 6.3.4. When upgrading, change `html2pdf.version` and `itext.version` together,
to a pair listed in the iText compatibility matrix, and keep every Core module in the pinned list.

## Production parity

Production renders the same templates with pdfHTML 6.3.4, a base URI at the folder that contains
`assets/`, and fonts from `assets/fonts`. Layout seen locally is layout in production. The only
expected difference is that production fills the FreeMarker placeholders first, so pages with
transaction lists can grow.

## Licence

iText is AGPL-3.0 or commercial. AGPL is fine for learning and open source; closed-source software or
a hosted service needs a commercial licence.
