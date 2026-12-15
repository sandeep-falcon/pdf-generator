# Development rules

Short and binding. Each rule links to its reason; open the link only when you need the detail.

## Always

1. Re-read a file right before editing it. The user edits `templates/` between requests and may have
   uncommitted changes; never revert them ([conventions](../docs/conventions.md#change-hygiene)).
2. Editing an existing item: read it and its catalogue or doc entry first, change only what was asked,
   then check siblings that share the pattern (corporate individual ↔ consolidated, the six retail end pages) ([templates](../docs/html-templates.md#template-catalogue)).
3. Put templates in `templates/`, assets in `templates/assets/`, and reference them as relative
   `assets/...` paths ([conventions](../docs/conventions.md#file-layout)).
4. Follow the existing classes and inline styles of the same file for new content
   ([house style](../docs/html-templates.md#house-style)).
5. Everything must work on Windows, macOS and Linux. A launcher change goes into both
   `scripts/pdf.ps1` (PowerShell 5.1, ASCII) and `pdf` (POSIX `sh`, ASCII, LF) in the same change
   ([cross-platform](../docs/conventions.md#cross-platform), [cli](../docs/cli-and-scripts.md#scriptspdfps1)).
6. Change `html2pdf.version` and `itext.version` together, to a compatible pair
   ([pinning](../docs/architecture.md#dependency-pinning)).
7. Write or update a test for every Java change, and keep public behaviour unless asked
   ([testing](../docs/testing.md)).
8. Pass `-NoOpen` and close stdin when running commands from an agent shell
   ([agent shell](../docs/cli-and-scripts.md#running-from-an-agent-shell)).

## Never

9. Never fill, edit, move or remove FreeMarker syntax (`${...}`, `<#...>`, `</#...>`). Literal
   placeholders in the local PDF are expected ([FreeMarker](../docs/html-templates.md#freemarker-placeholders)).
10. Never use JavaScript, web fonts, `classpath:` URLs or system fonts in templates
    ([fonts](../docs/styling.md#fonts)). Exception: the KVB retail end pages keep the production CDN
    `@font-face`; don't localise it.
11. Never change `body { width: 794px }` or shared CSS classes to fix one element
    ([units](../docs/styling.md#units-and-widths)).
12. Never write into `templates/` or `output/` from tests; use `@TempDir` ([testing](../docs/testing.md#patterns-to-copy)).
13. No unrequested refactors, renames, reformatting or new features. Suggest them instead.

## Before finishing

14. Java, `pom.xml` or resources changed: `.\mvnw.cmd -B -ntp package` (`./mvnw` on macOS/Linux) shows `BUILD SUCCESS` and
    `Failures: 0, Errors: 0`.
15. A template or asset changed: run [pdf-verification](../skills/pdf-verification/SKILL.md) on it and
    on affected siblings. Any `WARN`/`ERROR` not in the catalogue's "Known warnings" is a failure.
16. Users can see the change: update `README.md` in the same change.
17. Run [docs-maintenance](../skills/docs-maintenance/SKILL.md). Do it yourself, without asking, only
    for what changed. When a doc disagrees with the code, the code is right: fix the doc.
18. Report what you verified and how; say plainly what you could not verify.

## Token discipline

19. Read `AGENTS.md`, these rules, and one skill. Open doc sections only through the links they give.
20. Read [architecture.md](../docs/architecture.md) and [data-flow.md](../docs/data-flow.md) only for
    structural or pipeline changes.
21. Don't re-read whole templates to learn their structure; the
    [catalogue](../docs/html-templates.md#template-catalogue) has it. Read only the part you edit.
22. Use `-Inspect`/`-Text` output instead of opening or rendering PDFs, unless the task is visual.
