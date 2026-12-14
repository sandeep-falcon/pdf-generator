# CLI and scripts

## Java CLI

```
java -jar target\pdf-generator.jar <input.html> [output.pdf]
java -jar target\pdf-generator.jar --inspect <file.pdf> [--text]
java -jar target\pdf-generator.jar --watch <input.html> [output.pdf] [--inspect | --text]
java -jar target\pdf-generator.jar --help
```

- Without `output.pdf`, the PDF goes to `output\<name>.pdf` relative to the current folder.
- Exit codes: `0` success, `1` conversion or inspection failed, `2` wrong arguments.
- Success prints `PDF created: <absolute path>`. Failures print `Conversion failed: ...` or
  `Inspection failed: ...` on stderr.

### Watch output

`--watch` runs until the process is killed (Ctrl+C) and never exits on a conversion error. The flag,
if any, comes last. A missing HTML or output equal to input prints `Watch failed: ...` and exits 1
before watching. Lines, in order:

```
Watching <html> and <html folder>\assets for changes. Press Ctrl+C to stop.   (no "and ..." without assets)
12:02:10 Changed: demo.html, assets\images\logo.svg[ and N more]               (stdout, at most 3 names)
12:02:10 PDF created: <absolute pdf>                                           (stdout, then the report)
12:02:10 Conversion failed: <message>   or   Inspection failed: <message>      (stderr)
```

At start it converts only if the PDF is missing or older than a watched file, so after a launcher run
the first line is `Watching ...`. Behaviour is in [java-converter.md#documentwatcher](java-converter.md#documentwatcher).

### Inspect output

One line per page, two spaces between fields:

```
Page 1/2  fonts=Arial-BoldMT,ArialMT  images=0
Page 2/2  fonts=Arial-BoldMT,ArialMT  images=2
```

`fonts=(none)` means no text on that page. With `--text`, each page line is followed by the page
text and a blank line. The console code page can show non-ASCII characters such as `₹` as `?`; the
PDF itself is correct (`HtmlToPdfConverterTest` checks the text inside the PDF).

## pdf.cmd

Runs `powershell.exe -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\pdf.ps1" %*` and returns
its exit code. Must keep CRLF line endings (`.gitattributes`: `*.cmd text eol=crlf`).

## scripts/pdf.ps1

Parameters: `-Document` (position 0), switches `-All`, `-Watch`, `-NoOpen`, `-Inspect`, `-Text`
(implies inspect), `-Help` (also `--help`, `/?`). `-All` converts every `templates\*.html` and can't be
combined with a document (exit 2). `-Watch` can't be combined with `-All`
(`ERROR: -Watch works with one document, not with -All.`, exit 2).

| Function | Purpose |
|----------|---------|
| `Show-Usage` | Usage text and the base names of `templates\*.html`. |
| `Stop-WithError` | Prints `ERROR: <message>` in red, exits 1. |
| `Get-JavaMajorVersion` | Reads `JAVA_VERSION` from a JDK's `release` file; `1.8.0` style maps to 8. |
| `Find-JavaHome` | First JDK ≥ 21 among `JAVA_HOME` (process, User, Machine), `java.exe` on `PATH`, `C:\Program Files\{Eclipse Adoptium,Java,Microsoft}\jdk*`. Sets `JAVA_HOME` and `PATH` for the run. |
| `Test-BuildNeeded` | True if the jar is missing or older than `pom.xml` or any file under `src\main`. |
| `Test-FileLocked` | Opens the PDF with `FileShare None` to detect a viewer lock. |
| `Get-PdfPath` | `output\<name>.pdf` for an HTML file. |

Steps in order: resolve the document (or, with `-All`, list `templates\*.html` by name) →
locked-PDF check → find Java → build if needed (`mvnw.cmd -q -B -ntp package -DskipTests`) →
convert → inspect when `-Inspect`/`-Text` → open unless `-NoOpen` → with `-Watch`, run
`java -jar <jar> --watch <html> <pdf> [--inspect|--text]` in the foreground and exit with its code.
A failed first conversion exits before watching, as without `-Watch`. With `-All`, convert and inspect
run per document, a locked or failed document is skipped and reported, the run ends with
`Converted <n> of <total> documents into <dir>`, exits 1 if any failed, and opens no PDF. On Java 24+ the inspect call adds `--sun-misc-unsafe-memory-access=allow` to hide
iText's `sun.misc.Unsafe::invokeCleaner` warning; older Java would reject the flag. The `--watch` call
adds it too, when `-Inspect`/`-Text` is given.

Constraints when editing the script:
- Windows PowerShell 5.1 syntax only (no `??`, `?.`, ternary, `&&`/`||` pipeline chains, `-Parallel`).
- ASCII characters only.
- Use `-LiteralPath` for file paths, because paths can contain `[` `]`.
- The build skips tests on purpose, for speed. Tests run with `.\mvnw.cmd package`.

## pdf (macOS and Linux)

POSIX `sh` port of `pdf.ps1`, run as `./pdf <document> [-Watch] [-NoOpen] [-Inspect] [-Text]`. On macOS,
`.\pdf` can't work: zsh drops the backslash and looks for `.pdf`. Same steps and exit codes as
`pdf.ps1`, with these differences:

- Flags are case-insensitive; `--all`, `--watch`, `--no-open`, `--inspect`, `--text`, `--help`/`-h`
  also work. `-All` behaves as in `pdf.ps1`; the per-document work is the `convert_one` function. An
  unknown option or a second document prints usage and exits 2.
- `-Watch` starts Java with `exec`, so Ctrl+C goes straight to Java and the exit code is Java's.
- Java search order: `JAVA_HOME`, `/usr/libexec/java_home -v 21+` (macOS), the `java.home` of `java`
  on `PATH`, then `/Library/Java/JavaVirtualMachines/*`, Homebrew `openjdk*`, `/usr/lib/jvm/*`.
  Version check reads the JDK `release` file, like `Get-JavaMajorVersion`.
- Staleness check: `find pom.xml src/main -newer target/pdf-generator.jar`. Build runs
  `sh ./mvnw -q -B -ntp package -DskipTests`, so it doesn't need `mvnw`'s executable bit.
- No locked-file check (macOS and Linux viewers don't lock files). Opens with `open` (macOS) or
  `xdg-open` (Linux).

Constraints: POSIX `sh` only (macOS `/bin/sh`), ASCII, LF line endings (`.gitattributes`:
`/pdf text eol=lf`), git mode `100755`. Keep it in step with `pdf.ps1` when either changes. Tested on
Windows through Git Bash (usage, errors, convert, `-Inspect`, auto-build, `-Watch -Text` rebuilding
after an edit); the user confirmed `./pdf kvb_retail_honour_end_page` works on their Mac. `-Watch` has
not been run on a real Mac or Linux machine yet.

## Running from an agent shell

These were needed in the Kiro agent shell on this machine:
- Close stdin, or `pdf.cmd` and `mvnw.cmd` wait forever:
  `cmd /c "pdf.cmd <name> -NoOpen -Inspect < NUL > %TEMP%\pdf.log 2>&1"`, then read the log.
- Redirect long output to a log file and read it in a separate call; long direct output was
  sometimes dropped.
- If `java` is "not recognized", the shell has a stale `PATH`. Call Java by full path
  (`C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot\bin\java.exe`) or set
  `$env:JAVA_HOME` before `mvnw.cmd`. `pdf.ps1` finds Java on its own.
- Always pass `-NoOpen`, so no viewer opens and locks the PDF.
- `-Watch` and `--watch` never return. Start them as a background process (`control_pwsh_process`)
  with stdin closed and output in a log, watch a temp copy of a template (never the user's files in
  `templates/`), edit it, read the log, then stop the process. Stopping the terminal ended the
  `java.exe` child for `pdf.cmd` but not for Git Bash `./pdf`, so afterwards find leftovers with
  `Get-CimInstance Win32_Process -Filter "Name = 'java.exe'"` (command line contains `--watch`) and stop them.
  To test a locked PDF, hold it from another process with `[IO.File]::Open($pdf,'Open','Read','None')`.
- Read exit codes from `$LASTEXITCODE` in PowerShell after the `cmd /c "..."` call. An
  `& echo %ERRORLEVEL%` inside the `cmd /c` string always prints 0, because cmd expands it before
  the line runs.
