# pdf-generator developer guide

## Summary

pdf-generator turns single-file HTML documents (HTML plus CSS in one `<style>` block) into PDFs. The
documents are bank statement templates (KVB corporate and retail) and one demo invoice, stored in
`templates/` with their images and fonts in `templates/assets/`. The converter is iText pdfHTML wrapped in
a small Java CLI. `.\pdf <name>` builds the CLI when needed, converts, and opens the PDF. Production
renders the same templates with the same engine and settings, so a PDF that is correct here is correct
in production. The KVB templates contain FreeMarker placeholders (`${...}`, `<#list>`); production fills
them in, and locally they print as literal text.

## Commands

Run from the repo root `d:\LEARNING\pdf-generator`. On macOS and Linux use `./pdf` and `./mvnw`
with the same flags.

| Goal | Command |
|------|---------|
| Convert, inspect, don't open | `.\pdf <name> -NoOpen -Inspect` |
| Convert and inspect every template | `.\pdf -All -Inspect` |
| Same, plus page text | `.\pdf <name> -NoOpen -Text` |
| Convert again on every save until Ctrl+C (blocks; agents run it in the background) | `.\pdf <name> -Watch` |
| Build and run all tests | `.\mvnw.cmd -B -ntp package` (CI runs it on every OS: [testing.md#ci](testing.md#ci)) |
| List documents in `templates\` | `.\pdf` |

Agent shells hang on these commands unless stdin is closed. See
[cli-and-scripts.md#running-from-an-agent-shell](cli-and-scripts.md#running-from-an-agent-shell).

## Versions

| Component | Version | Defined in |
|-----------|---------|------------|
| Java (compile target) | 21 (machine has Temurin 25) | `pom.xml` `maven.compiler.release` |
| iText pdfHTML (`com.itextpdf:html2pdf`) | 6.3.4 | `pom.xml` `html2pdf.version` |
| iText Core (all modules, pinned) | 9.8.1 | `pom.xml` `itext.version` + `dependencyManagement` |
| SLF4J (`slf4j-simple`, runtime) | 2.0.20 | `pom.xml` `slf4j.version` |
| JUnit (BOM) | 6.1.3 | `pom.xml` `junit.version` |
| Maven (wrapper) | 3.10.2 | `.mvn/wrapper/maven-wrapper.properties` |

## Doc map

| Doc | Contains |
|-----|----------|
| [architecture.md](architecture.md) | Components, design decisions and why, licence |
| [data-flow.md](data-flow.md) | Step-by-step path from `.\pdf` to the PDF, every failure and its message |
| [java-converter.md](java-converter.md) | Java classes, their contracts, where to add features |
| [cli-and-scripts.md](cli-and-scripts.md) | CLI arguments, exit codes, `pdf.ps1` and `pdf` internals, agent-shell tips |
| [html-templates.md](html-templates.md) | Template anatomy, template and asset catalogue, FreeMarker rule |
| [styling.md](styling.md) | CSS that works in pdfHTML, page setup, fonts, known pitfalls |
| [testing.md](testing.md) | Test classes, patterns, helpers |
| [conventions.md](conventions.md) | Naming, file layout, code and comment style |

## Routing table

Use a skill when one matches; it links to the doc sections it needs. Open other docs only for these
cases.

| Task | Start with |
|------|------------|
| New or changed template, image or font | [html-template-development](../skills/html-template-development/SKILL.md) |
| Layout looks wrong in the PDF | [pdf-layout-fix](../skills/pdf-layout-fix/SKILL.md) |
| Java, CLI, `pdf.ps1` or `pdf` change | [java-converter-change](../skills/java-converter-change/SKILL.md) |
| Check a PDF | [pdf-verification](../skills/pdf-verification/SKILL.md) |
| Upgrade iText or other dependencies | [architecture.md#dependency-pinning](architecture.md#dependency-pinning), then java-converter-change |
| Change logging | [java-converter.md#logging](java-converter.md#logging) |
| Question about what happens when `.\pdf` runs | [data-flow.md](data-flow.md) |
| Update these docs, or add a skill | [docs-maintenance](../skills/docs-maintenance/SKILL.md) |
