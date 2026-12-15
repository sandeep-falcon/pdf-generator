---
name: java-converter-change
description: Add or change Java code (converter, inspector, watcher, CLI flags), the pdf.ps1/pdf.cmd/pdf launchers, CI, pom.xml dependencies or logging, with JUnit tests. Not for HTML/CSS work.
---

# Java, CLI and build changes

## When to use

Changes to `src/main/java/**`, `src/main/resources/**`, `src/test/java/**`, `pom.xml`, `pdf.cmd`,
`scripts/pdf.ps1`, `pdf` or `.github/workflows/build.yml`. Template or CSS work is [html-template-development](../html-template-development/SKILL.md).

## Inputs

- The behaviour wanted, as an example input and expected output (command, PDF content, exit code).
- Which class owns it: [java-converter.md#where-to-add-features](../../docs/java-converter.md#where-to-add-features).

## Add new

1. Write the test first in the owning `*Test` class, copying an existing test's pattern
   ([testing.md#patterns-to-copy](../../docs/testing.md#patterns-to-copy)). Use `@TempDir`.
2. Implement in the owning class. Follow [conventions.md#java-style](../../docs/conventions.md#java-style):
   `final` class, package-private test seams, Javadoc that says why.
3. New CLI flag: handle it in `App.run(String[], Path, PrintStream)`, add it to `printUsage`, reuse
   exit codes 0/1/2. If `.\pdf` should expose it, add a switch to `pdf.ps1` (5.1 syntax, ASCII only,
   `-LiteralPath`) and `Show-Usage`, and the same flag to `pdf` (POSIX `sh`, ASCII, LF) and its
   `show_usage`, in the same change ([cli-and-scripts.md](../../docs/cli-and-scripts.md#pdf-macos-and-linux)).
4. New class: same package, plus a `*Test` class.
5. New dependency: add it to `pom.xml` with a version property; iText modules go in the pinned
   `dependencyManagement` list.

## Edit existing

1. Read the class and its test class. Note which tests cover the behaviour you change.
2. Keep public behaviour (`convert`, `inspect`, CLI arguments, exit codes, output format) unless the
   request changes it. Font loading stays byte-based.
3. Change the code; update only the assertions the requested change affects. Never delete a test to
   make the build pass.
4. Changing `templates/invoice.html` breaks tests that read it; update them in the same change.
5. iText upgrade: change `html2pdf.version` and `itext.version` together to a pair in iText's
   compatibility matrix ([architecture.md#dependency-pinning](../../docs/architecture.md#dependency-pinning)).

## Verify

1. Build and test with stdin closed:
   ```
   $env:JAVA_HOME='C:\Program Files\Eclipse Adoptium\jdk-25.0.5.10002-hotspot'
   cmd /c "mvnw.cmd -B -ntp package < NUL > %TEMP%\build.log 2>&1"
   ```
   `%TEMP%\build.log` must show `Failures: 0, Errors: 0` and `BUILD SUCCESS`.
2. CLI or script change: run the changed command for real and check the output and exit code, e.g.
   `cmd /c "pdf.cmd invoice -NoOpen -Inspect < NUL > %TEMP%\cli.log 2>&1"; "exit=$LASTEXITCODE"`
   ([why](../../docs/cli-and-scripts.md#running-from-an-agent-shell)).
   Also run `pdf.cmd` with no arguments to check the usage text. Run a changed `pdf` through Git Bash:
   `cmd /c '"C:\Program Files\Git\bin\bash.exe" ./pdf invoice -NoOpen -Inspect < NUL > %TEMP%\sh.log 2>&1'`,
   and report that macOS and Linux were not run.
3. Converter change: run [pdf-verification](../pdf-verification/SKILL.md) on every template; results
   must match the catalogue unless the change is meant to alter them.

## Update docs

Run [docs-maintenance](../docs-maintenance/SKILL.md). Usual rows: CLI flag, `pdf.ps1` change, new
class, dependency bump, new test pattern. User-visible changes also update `README.md`.

## Done when

- Tests for the new or changed behaviour exist and the build is green.
- Changed commands were run for real, with output checked.
- README updated if users see the change.
- docs-maintenance step done, or no row in the impact map applies.

## Read more

- Class contracts: [java-converter.md](../../docs/java-converter.md)
- Script internals: [cli-and-scripts.md#scriptspdfps1](../../docs/cli-and-scripts.md#scriptspdfps1)
- Pipeline and failure messages (structural changes only): [data-flow.md](../../docs/data-flow.md)
