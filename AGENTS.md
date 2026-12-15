# Agent guide: pdf-generator

Java 21 / Maven CLI that converts single-file HTML statement templates (CSS in `<style>`) to PDF with
iText pdfHTML. Cross-platform: Windows (PowerShell), macOS and Linux (`sh`). No web framework.

Read in this order and stop as soon as you have what you need:

1. [`.agents/rules/development-rules.md`](.agents/rules/development-rules.md). Always read it, it is short.
2. The one skill that matches the task:
   - Add or edit an HTML template or its assets: [`html-template-development`](.agents/skills/html-template-development/SKILL.md)
   - A PDF looks wrong (overlap, cut-off, page breaks, fonts, images): [`pdf-layout-fix`](.agents/skills/pdf-layout-fix/SKILL.md)
   - Change Java code, the CLI, `scripts/pdf.ps1` or `pdf`: [`java-converter-change`](.agents/skills/java-converter-change/SKILL.md)
   - Check a generated PDF: [`pdf-verification`](.agents/skills/pdf-verification/SKILL.md)
3. No skill fits: use the routing table in [`.agents/docs/index.md`](.agents/docs/index.md#routing-table).

You keep these docs current yourself. Finish every task with
[`docs-maintenance`](.agents/skills/docs-maintenance/SKILL.md), in the same change, without asking.
