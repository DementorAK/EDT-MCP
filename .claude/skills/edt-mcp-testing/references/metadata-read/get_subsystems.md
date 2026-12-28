# get_subsystems — how to test

**Purpose.** List the 1C subsystems of a configuration as a flat markdown table: FQN (e.g. `Subsystem.Sales` or the nested `Subsystem.Sales.Subsystem.Orders`), Synonym, Comment, IncludeInCommandInterface flag, content count (objects placed in the subsystem) and children count (nested subsystems). Read-only. Walks the whole subsystem tree by default (`recursive=true`); pass `subsystemFqn` to inspect the objects inside one subsystem.

**Preconditions.** The project must be open in the workspace and `State=ready` (check with `list_projects` first — right after a `-clean` redeploy the index rebuilds and the configuration model is empty/partial until ready). The tool reads the in-memory `Configuration` model via `IConfigurationProvider` (it does NOT scan `src/`). It runs on the SWT UI thread (`display.syncExec`). It does NOT mutate anything, so no revert is needed. `TestConfiguration` is a valid target; it is small, so expect a tiny tree.

**Call (real).**
```
get_subsystems(projectName="TestConfiguration")
```
Top-level-only variant:
```
get_subsystems(projectName="TestConfiguration", recursive=false)
```
Other args (all optional): `nameFilter` (case-insensitive substring, matches the programmatic **Name** only — not the Synonym), `recursive` (default `true`), `limit` (default 100 from preferences, clamped to 1..1000), `language` (synonym language code, e.g. `"en"`/`"ru"`; defaults to the configuration's first/default language).

**Result.** Markdown resource (`ResponseType.MARKDOWN`, filename `subsystems-<projectname>.md`), NOT JSON. A `## Subsystems: <project>` heading, an optional `**Mode:** top-level only` line (only when `recursive=false`), a `**Total:** N subsystems` line (with `(showing M)` appended when truncated by `limit`), then a 6-column table: FQN | Synonym | Comment | InCommandInterface | Content | Children.

Real output from the live workspace (`TestConfiguration` has exactly one subsystem):
```
## Subsystems: TestConfiguration

**Total:** 1 subsystems

| FQN | Synonym | Comment | InCommandInterface | Content | Children |
|-----|---------|---------|--------------------|---------|----------|
| Subsystem.Subsystem | Subsystem |  | Yes | 0 | 0 |
```

Representative shape for a configuration with a nested tree (e.g. the big `IRP` config — illustrative, not a captured run): a recursive walk emits a parent row followed by each descendant, the FQN growing one `Subsystem.<Name>` segment per nesting level:
```
## Subsystems: IRP

**Total:** 12 subsystems

| FQN | Synonym | Comment | InCommandInterface | Content | Children |
|-----|---------|---------|--------------------|---------|----------|
| Subsystem.Sales | Продажи |  | Yes | 14 | 2 |
| Subsystem.Sales.Subsystem.Orders | Заказы |  | Yes | 8 | 0 |
| Subsystem.Sales.Subsystem.Invoices | Счета |  | No | 5 | 0 |
| Subsystem.Warehouse | Склад |  | Yes | 9 | 0 |
```

Informational empty result (a project that has no subsystems) — success, not an error:
```
## Subsystems: SomeProject

**Total:** 0 subsystems

No subsystems found.
```

**Gotchas.**
- **Object NAME is programmatic; only the Synonym is bilingual.** The FQN segments use the subsystem's programmatic `Name` (`Subsystem.<Name>`, never translated). The Synonym column comes from the synonym EMap keyed by **language CODE** (`ru`/`en`), not by the language name — `language="ru"` selects the Russian synonym, `language="en"` the English one. With no `language` arg the tool resolves the configuration's default/first language code (`SubsystemUtils.resolveLanguage` → `MetadataLanguageUtils.resolveLanguageCode`); if that code has no entry it falls back to any non-empty synonym, and to empty string when none is set. `nameFilter` matches the Name only — searching by synonym text will not match.
- **The FQN is what `subsystemFqn` takes.** The FQN column (`Subsystem.Sales.Subsystem.Orders`) is exactly the form it accepts. That resolver (`SubsystemUtils.resolveByFqn`) also accepts the Russian type token `Подсистема` and mixed/case-insensitive tokens, but `get_subsystems` always **emits** the English `Subsystem.` token.
- **`recursive` changes both the rows and the header.** `recursive=true` (default) flattens the entire tree into one table; `recursive=false` lists only top-level subsystems AND adds a `**Mode:** top-level only` line under the heading. The `Children` column is the direct nested-subsystem count regardless of mode, so a top-level row can show `Children > 0` even when `recursive=false` hides those children.
- **`Content` vs `Children`.** `Content` = number of metadata objects assigned to the subsystem (`subsystem.getContent().size()`); `Children` = number of directly nested subsystems (`subsystem.getSubsystems().size()`). Both are plain integers, not links. `TestConfiguration`'s lone subsystem has `Content 0 / Children 0`.
- **`limit` is clamped to 1..1000** (default 100 from preferences). When truncated, the header shows `**Total:** N subsystems (showing M)` and the table holds only the first `M` rows — there is no offset/pagination, so narrow with `nameFilter` or `recursive=false` instead of paging.
- **Empty result is success, not error.** A project with no subsystems returns the heading, `**Total:** 0 subsystems`, and `No subsystems found.` as Markdown — not a JSON error. (Note the literal grammar `1 subsystems` / `0 subsystems` — the count word is never singularized.)
- **Structured error contract.** Genuine failures come back as `ToolResult.error(...)` JSON — `{"success":false,"error":"…"}` with `isError:true` — even though the success path is Markdown. Triggers: missing/empty `projectName` (`"projectName is required"`), project not in the workspace (`"Project not found: <name>"`), no configuration provider (`"Configuration provider not available"`), or no configuration model for the project. The success-path Markdown has no `success` field — assert on the `## Subsystems:` heading / table, not on a JSON flag.
- **UI-thread tool — don't hammer it concurrently** with other `display.syncExec` tools. If the output channel garbles (you see a bare `Error`/`Done` instead of the table), do NOT retry-spam: re-verify against the EDT log at `D:\WS\EDT\.metadata\.log` (it records the full request/response) and trust that over the dropped echo.

## One subsystem: `subsystemFqn`

**Purpose.** Inspect one specific 1C subsystem (identified by its FQN) and emit a Markdown report with three parts: a `## Properties` table (FQN, then model feature names: `name`, `synonym`, optional `comment`, the three flags, optional `explanation`, optional `parentSubsystem`), a `## Content` table of the metadata objects placed in the subsystem (Type / Name / Synonym / FQN), and a `## Child Subsystems` table (one row per directly nested subsystem). Read-only. Use `list_subsystems` first to discover the FQNs, then drill into one with this tool. By default it lists only the requested subsystem's own content (`recursive=false`); `recursive=true` also folds in objects from nested subsystems (deduplicated).

**Preconditions.** The project must be open in the workspace and `State=ready` (check with `list_projects` first — right after a `-clean` redeploy the index rebuilds and the configuration model is empty/partial until ready). The tool reads the in-memory `Configuration` model via `IConfigurationProvider` (it does NOT scan `src/`) and resolves the subsystem by FQN through `SubsystemUtils.resolveByFqn`. It runs on the SWT UI thread (`display.syncExec`). It does NOT mutate anything, so no revert is needed. `TestConfiguration` is a valid target but has a single, empty subsystem — good for the empty-content case; use a larger config (e.g. `IRP`) for a populated Content/Children example.

**Call (real).**
```
get_subsystems(projectName="TestConfiguration", subsystemFqn="Subsystem.Subsystem")
```
Populated example against a nested subsystem (real run, `IRP`):
```
get_subsystems(projectName="IRP", subsystemFqn="Subsystem.Salary")
```
Required: `projectName`; `subsystemFqn` selects this form, and `nameFilter`, `limit` and `offset` are refused with it. Optional: `recursive` (default `false`; `true` merges objects from nested subsystems into the Content section, deduplicated), `language` (synonym language code, e.g. `"en"`/`"ru"`; defaults to the configuration's first/default language). The FQN is the same `Subsystem.<Name>` / `Subsystem.<Parent>.Subsystem.<Child>` form that `get_subsystems` emits.

**Result.** Markdown resource (`ResponseType.MARKDOWN`, filename `subsystem-<dash-lowercased-fqn>.md`), NOT JSON. Heading `# Subsystem: <Name> (<Synonym>)` (the `(Synonym)` suffix is dropped when the synonym is empty), then `## Properties`, then `## Content — N objects`, then (only when present) `## Child Subsystems — N`.

Real output — `TestConfiguration`'s lone subsystem has no objects and no children, so Content is the informational empty form and the Child Subsystems section is omitted entirely:
```markdown
# Subsystem: Subsystem (Subsystem)

## Properties

| Property | Value |
|----------|-------|
| FQN | Subsystem.Subsystem |
| name | Subsystem |
| synonym | Subsystem |
| includeInCommandInterface | Yes |
| includeHelpInContents | Yes |
| useOneCommand | No |

## Content — 0 objects

*No objects in this subsystem.*
```

Real output for a populated, nested subsystem (`IRP` → `Subsystem.Salary`) showing the Content table (sorted by Type then Name) and the Child Subsystems table:
```markdown
# Subsystem: Salary (Salary)

## Properties

| Property | Value |
|----------|-------|
| FQN | Subsystem.Salary |
| name | Salary |
| synonym | Salary |
| includeInCommandInterface | Yes |
| includeHelpInContents | Yes |
| useOneCommand | No |

## Content — 9 objects

| Type | Name | Synonym | FQN |
|------|------|---------|-----|
| AccumulationRegister | R9541T_VacationUsage | R9541T Vacation usage | AccumulationRegister.R9541T_VacationUsage |
| CommonCommand | OpenPartnersEmployee | Employee | CommonCommand.OpenPartnersEmployee |
| Document | AdditionalAccrual | Additional accrual | Document.AdditionalAccrual |
| Document | AdditionalDeduction | Additional deduction | Document.AdditionalDeduction |
| Document | CalculationDeservedVacations | Calculation deserved vacations | Document.CalculationDeservedVacations |
| Document | Payroll | Payroll | Document.Payroll |
| Document | TimeSheet | Time sheet | Document.TimeSheet |
| Report | R3027A_CashAdvance | R3027A Cash advance | Report.R3027A_CashAdvance |
| Report | R9510A_Salary | R9510A Salary | Report.R9510A_Salary |

## Child Subsystems — 4

| FQN | Synonym | Content | Children |
|-----|---------|---------|----------|
| Subsystem.Salary.Subsystem.Settings | Settings | 4 | 0 |
| Subsystem.Salary.Subsystem.Catalogs | Catalogs | 4 | 0 |
| Subsystem.Salary.Subsystem.PersonnelRecords | Personnel records | 5 | 0 |
| Subsystem.Salary.Subsystem.Other | Other | 4 | 0 |
```

**Gotchas.**
- **FQN is the addressing contract — it must resolve segment-by-segment.** `subsystemFqn` is parsed as alternating `Type.Name` pairs (`Subsystem.Salary.Subsystem.Settings`); odd arity, a bad/unknown type token, or an empty name segment make `parseSubsystemPath` return `null` and yield `"Subsystem not found: <fqn>"`. The type token is bilingual and case-insensitive (English `Subsystem`/`Subsystems`, Russian `Подсистема`/`Подсистемы`, even mixed across segments via `MetadataTypeUtils.toEnglishSingular`), and the subsystem **Name** match is case-insensitive — but the Name itself is the programmatic identifier (never the synonym). Note a non-subsystem token like `Catalog.Products` resolves to `null` → not-found.
- **Object NAME is programmatic; only the Synonym is bilingual.** In the Content table the `Name`/`FQN` columns use each object's programmatic `Name` and EClass type (`obj.eClass().getName()`, e.g. `AccumulationRegister`, `CommonCommand`), never a translation. The `Synonym` column (and the heading's `(Synonym)`, the Properties `synonym`/`explanation` rows, the child `Synonym` column) come from the synonym EMap keyed by **language CODE** (`ru`/`en`) via `SubsystemUtils.getSynonymForLanguage` — `language="ru"` selects the Russian synonym, `language="en"` the English one. With no `language` arg the tool resolves the configuration's default/first language code (`SubsystemUtils.resolveLanguage` → `MetadataLanguageUtils.resolveLanguageCode`); a missing entry falls back to any non-empty synonym, then to empty string.
- **`recursive` only changes the Content section, not Children.** `recursive=false` (default) lists only the subsystem's own `getContent()`. `recursive=true` walks nested subsystems and merges their objects into Content, deduplicated by object identity (`seen` set), and the header becomes `## Content (recursive) — N objects`. The `## Child Subsystems` table is unaffected by `recursive` — its `Content`/`Children` columns are always the child's own direct counts.
- **Empty content is success, not error.** `## Content — 0 objects` followed by `*No objects in this subsystem.*` is a valid Markdown result (as with `TestConfiguration`). The `## Child Subsystems` section is **omitted entirely** when the subsystem has no nested subsystems — do not assert it is always present.
- **Properties rows are conditional.** `comment`, `explanation`, and `parentSubsystem` rows appear only when set/non-empty; `FQN`/`name`/`synonym` and the three flag rows (`includeInCommandInterface`, `includeHelpInContents`, `useOneCommand`) are always present. Every label except `FQN` is a model feature name. Flags render as `Yes`/`No`.
- **Structured error contract.** Genuine failures come back as `ToolResult.error(...)` JSON — `{"success":false,"error":"…"}` with `isError:true` — even though the success path is Markdown. Triggers: missing/empty `projectName` (`"projectName is required"`), missing/empty `subsystemFqn` (`"subsystemFqn is required (e.g. 'Subsystem.Sales')"`), project not in the workspace (`"Project not found: <name>"`), no configuration provider (`"Configuration provider not available"`), no configuration model (`"Could not get configuration for project: <name>"`), or an unresolvable FQN (`"Subsystem not found: <fqn>"`). The success-path Markdown has no `success` field — assert on the `# Subsystem:` heading / tables, not on a JSON flag.
- **UI-thread tool — don't hammer it concurrently** with other `display.syncExec` tools. The output channel can garble: a not-found probe in this session returned a bare `Error` with the body dropped (the source guarantees the real text is `Subsystem not found: <fqn>`). Do NOT retry-spam — re-verify against the EDT log at `D:\WS\EDT\.metadata\.log` (it records the full request/response) and trust that over the dropped echo.
- **Markdown table safety.** All cell values (types, names, synonyms, FQNs, property values) go through `MarkdownUtils.escapeForTable`, so a `|` or newline inside a synonym/comment will not break the table — assert on a delimiter-free substring of the value if you compare exact text.
