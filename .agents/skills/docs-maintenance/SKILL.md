---
name: docs-maintenance
description: Keep .agents docs, AGENTS.md and README in sync after any change; add a new skill or doc. Last step of every task. Run it without asking.
---

# Docs maintenance

Last step of every task. Do it yourself, in the same change, without asking the user.

## Rules

- Code and real conversions are the truth. If a doc disagrees with them, fix the doc.
- Edit only the sections the change affects. Don't rewrite or reformat anything else.
- Each fact lives in one place. Elsewhere, link to it (`file.md#anchor`); don't copy it.
- Keep budgets: `AGENTS.md` ≤ 20 lines, rules ≤ 60, each `SKILL.md` ≤ 90, `docs/index.md` ≤ 80.
- Write plain, complete sentences. State only what you verified; label untested CSS "documented".

## Steps

1. List what the change touched (files, behaviour, new findings).
2. Find every matching row in the impact map below. No row matches: stop, nothing to update.
3. Open only the listed sections and update them.
4. Check every link you added or changed points to an existing file and heading. Anchors are the
   heading in lower case, spaces → `-`, punctuation removed (`## scripts/pdf.ps1` → `#scriptspdfps1`).
5. Count lines of each file you edited against its budget (`(Get-Content <file>).Count`).
6. In the final report, list the doc sections you updated.

## Doc impact map

| Change | Update |
|--------|--------|
| New template | [html-templates.md](../../docs/html-templates.md): catalogue row, Anatomy family if new, Assets table; [conventions.md#naming](../../docs/conventions.md#naming) existing names |
| Edited template: pages, images, assets, positioning offsets or warnings changed | catalogue row in [html-templates.md#template-catalogue](../../docs/html-templates.md#template-catalogue) |
| Renamed or deleted template | catalogue, Assets "used by", conventions Naming; grep `.agents` and README for the old name |
| New image or font file, or a used/unused change | [html-templates.md#assets](../../docs/html-templates.md#assets); fonts also [styling.md#fonts](../../docs/styling.md#fonts) |
| New layout pitfall or fix found | new row in [styling.md#known-pitfalls](../../docs/styling.md#known-pitfalls) (next `P` number, status verified/documented); symptom row in [pdf-layout-fix](../pdf-layout-fix/SKILL.md) if it is common |
| CSS behaviour learned (works / doesn't) | [styling.md](../../docs/styling.md) matching section |
| New or changed CLI flag, output format, exit code | [cli-and-scripts.md](../../docs/cli-and-scripts.md), [data-flow.md](../../docs/data-flow.md) (sequence, failure paths), `README.md`, [java-converter.md#app](../../docs/java-converter.md#app) |
| `pdf.ps1`, `pdf.cmd` or `pdf` change | [cli-and-scripts.md](../../docs/cli-and-scripts.md) function table, steps and the `pdf` section, data-flow.md, `README.md` |
| CI workflow change (`.github/workflows/build.yml`) | [testing.md#ci](../../docs/testing.md#ci) |
| New class or public method, changed contract | [java-converter.md](../../docs/java-converter.md), components table in [architecture.md](../../docs/architecture.md#components), `README.md` project layout |
| Design decision added or changed | [architecture.md#design-decisions](../../docs/architecture.md#design-decisions) |
| Dependency or plugin version bump | versions table in [index.md](../../docs/index.md#versions), [architecture.md#dependency-pinning](../../docs/architecture.md#dependency-pinning) if iText, `README.md` version table |
| Logging change | [java-converter.md#logging](../../docs/java-converter.md#logging) |
| New test class or pattern | [testing.md](../../docs/testing.md) test classes table or patterns |
| New convention agreed with the user | [conventions.md](../../docs/conventions.md); a rule in [development-rules.md](../../rules/development-rules.md) only if it is binding for every task |
| Environment or agent-shell finding | [cli-and-scripts.md#running-from-an-agent-shell](../../docs/cli-and-scripts.md#running-from-an-agent-shell) |
| New doc or skill | see below |

## Add a new skill or doc

Create a skill only for a task that will recur and isn't covered by an existing skill.

1. Copy [`_template/SKILL.md`](../_template/SKILL.md) to `.agents/skills/<name>/SKILL.md` and fill it.
2. Add a line to the skill list in `AGENTS.md` and a row to
   [index.md#routing-table](../../docs/index.md#routing-table).
3. A new doc also gets a row in [index.md#doc-map](../../docs/index.md#doc-map) and, if it covers a
   kind of change, a row in the impact map above.
4. Check budgets and links as in the steps.

## Done when

- Every matching impact-map row is updated, or no row matched.
- All edited links resolve and every edited file is within its budget.
- The report names the sections you updated.
