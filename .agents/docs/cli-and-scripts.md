# CLI and scripts

## Java CLI

```
java -jar target\pdf-generator.jar <input.html> [output.pdf]
java -jar target\pdf-generator.jar --inspect <file.pdf> [--text]
java -jar target\pdf-generator.jar --help
```

- Without `output.pdf`, the PDF goes to `output\<name>.pdf` relative to the current folder.
- Exit codes: `0` success, `1` conversion or inspection failed, `2` wrong arguments.
- Success prints `PDF created: <absolute path>`. Failures print `Conversion failed: ...` or
  `Inspection failed: ...` on stderr.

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

Parameters: `-Document` (position 0), switches `-NoOpen`, `-Inspect`, `-Text` (implies inspect),
`-Help` (also `--help`, `/?`).

| Function | Purpose |
|----------|---------|
| `Show-Usage` | Usage text and the base names of `templates\*.html`. |
| `Stop-WithError` | Prints `ERROR: <message>` in red, exits 1. |
| `Get-JavaMajorVersion` | Reads `JAVA_VERSION` from a JDK's `release` file; `1.8.0` style maps to 8. |
| `Find-JavaHome` | First JDK ≥ 21 among `JAVA_HOME` (process, User, Machine), `java.exe` on `PATH`, `C:\Program Files\{Eclipse Adoptium,Java,Microsoft}\jdk*`. Sets `JAVA_HOME` and `PATH` for the run. |
| `Test-BuildNeeded` | True if the jar is missing or older than `pom.xml` or any file under `src\main`. |
| `Test-FileLocked` | Opens the PDF with `FileShare None` to detect a viewer lock. |

Steps in order: resolve the document → locked-PDF check → find Java → build if needed
(`mvnw.cmd -q -B -ntp package -DskipTests`) → convert → inspect when `-Inspect`/`-Text` → open
unless `-NoOpen`. On Java 24+ the inspect call adds `--sun-misc-unsafe-memory-access=allow` to hide
iText's `sun.misc.Unsafe::invokeCleaner` warning; older Java would reject the flag.

Constraints when editing the script:
- Windows PowerShell 5.1 syntax only (no `??`, `?.`, ternary, `&&`/`||` pipeline chains, `-Parallel`).
- ASCII characters only.
- Use `-LiteralPath` for file paths, because paths can contain `[` `]`.
- The build skips tests on purpose, for speed. Tests run with `.\mvnw.cmd package`.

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
- Read exit codes from `$LASTEXITCODE` in PowerShell after the `cmd /c "..."` call. An
  `& echo %ERRORLEVEL%` inside the `cmd /c` string always prints 0, because cmd expands it before
  the line runs.
