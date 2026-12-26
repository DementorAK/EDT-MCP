# get_project_errors — how to test

**Purpose.** Return the configuration problems EDT's validation engine has recorded for a project (the same set as the *Configuration Problems* view), read from `IMarkerManager`. Each row carries the problem message, the resolved object location, the BSL module path and line when there is one, the check code, and which kind of EDT fix is registered for that check type. Optional filters narrow by severity, check, object and module; results are paged. Read-only — never mutates the model.

**Preconditions.** Live EDT + the project is open and **indexed**. After a `-clean` redeploy the marker index is rebuilt asynchronously, so first confirm `list_projects` shows `State=ready` before trusting the count — a half-built index reports fewer problems. TestConfiguration is the canonical target: `CommonModule.Error` holds a **deliberate syntax error** (its module body is the bare word `Error`), so the result is never empty. Marker presentations are resolved inside a BM read transaction per project. Does not mutate; no revert needed.

**Call (real):**
```
get_project_errors(projectName="TestConfiguration")
```
Parameters (all optional; filters are AND-combined — see `docs/tools/get_project_errors.md`):
- `projectName` — omit to scan every workspace project.
- `severity` — one of `ERRORS, BLOCKER, CRITICAL, MAJOR, MINOR, TRIVIAL, NONE` (case-insensitive). An out-of-set value is **rejected** with an error listing the allowed values. It matches that exact level, not a threshold; `NONE` is the level of a marker stored without a severity, not "all levels".
- `checkId` — case-insensitive substring of **either** the symbolic check id (e.g. `common-module-type`) **or** the short UID (e.g. `SU23`).
- `objects` — LOOSE filter: array of FQN fragments matched as a case-insensitive substring of the reported location, e.g. `["Catalog.Catalog"]`. Mutually exclusive with `objectFqns`.
- `objectFqns` — EXACT filter: array of full model addresses, each resolved against the model before the scan, e.g. `["Catalog.Catalog", "Catalog.Typo"]`. Mutually exclusive with `objects`. A member address scopes to its owning object's problems. Switches the response to JSON (see Result).
- `modules` — array of `{fqn, moduleType}` items, the pair the `fqn`/`moduleType` columns show, e.g. `[{"fqn": "CommonModule.Error"}]` (omit `moduleType` when the owner has one module); every item must resolve.
- `limit` — rows per page, default 100, max 1000. `offset` — matching problems to skip, default 0.
- `responseFormat` — `concise` (default) or `detailed`.

**Result.** Without `objectFqns`: Markdown. Header `# Configuration Problems`, then `**Found:** <total>` — when the page is not the whole result it is suffixed with the window and the next offset, e.g. `**Found:** 245 (showing 101-200 of 245; next page: offset=200)` — then a table.
- `concise` columns: `Description | Location | fqn | moduleType | Line | Check code | Fix registered`.
- `detailed` columns: `Description | Location | fqn | moduleType | Line | Offset | Length | Check code | Fix registered | Has docs`. The `Has docs` column appears **only** with `responseFormat="detailed"`.

`fqn` + `moduleType` + `Line` are filled for problems in a BSL module; a resource outside the metadata tree shows its project-relative file name with `outsideMetadata`. `Check code` shows the symbolic id when known, else the short UID. `Fix registered=interactive` means every registered fix requires EDT's UI. Only try `apply_quick_fix` for `yes`, using `Check code` and the module position if present. Applicability depends on the marker. A verified saved edit returns `success: true, verified: true`. For an object-level execution with `success: true, verified: false`, confirm the marker disappears after revalidation and inspect `get_metadata_details` before retrying. `Has docs=true` means `get_check_description` can describe that check.

With `objectFqns`: JSON. The Markdown report moves into the `report` field of `structuredContent`, next to `problemsFound`, `problemsTotal`, `hasMore`, `nextOffset`, `problems`, `objectsResolved`, `objectsNotFound` and `objectsUnsupported` (an XDTO member address — scope to the package instead).

Key checks:
- The **deliberate syntax error** in `CommonModule.Error` appears with check code `org.eclipse.xtext.diagnostics.Diagnostic.Syntax`, `fqn` `CommonModule.Error`, `moduleType` `Module` and a line number — its presence is the smoke test that validation actually ran on BSL.
- Narrowing: `get_project_errors(projectName="TestConfiguration", modules=[{"fqn": "CommonModule.Error"}])` returns only that module's rows; `objects=["Catalog.Catalog"]` returns only rows whose location contains that fragment.
- Exact addressing: `get_project_errors(projectName="TestConfiguration", objectFqns=["Catalog.Catalog", "Catalog.Typo"])` → `objectsResolved` holds `Catalog.Catalog`, `objectsNotFound` holds `Catalog.Typo`, and the report covers the resolved address.
- Paging: `limit=1` on a multi-problem project → `**Found:** N (showing 1-1 of N; next page: offset=1)`; `offset=1` fetches the next row. An offset past the last problem is reported with the total, not as "No Errors Found".

**Empty result (informational, NOT an error).** When nothing matches, the Markdown is `# No Errors Found` with the active filters echoed (`Project:`, `Severity filter:`, `Objects filter:` / `objectFqns filter:`, `modules filter:`). It carries no `isError`. When a `severity` filter empties the result but other levels match, the report says so with a count per level.

**Gotchas.**
- **Project must be `ready`.** A project still building returns a structured not-ready error, not an empty table. After a `-clean` redeploy the count climbs as the index rebuilds — re-poll instead of trusting the first low number.
- **Structured error contract.** Genuine failures arrive via `ToolResult.error(...)` → `{success:false, error:"..."}` with `isError:true`. Cases: an invalid `severity`; both `objects` and `objectFqns`; a `modules` item that does not resolve (unknown owner, a kind it lacks — the refusal names the item); project not ready; an unknown `projectName` (the message names it); `objectFqns` in which no address resolved (`Cannot scan objectFqns because no requested address could be scanned. Not found: ...`) or no project in scope could answer; `IMarkerManager service is not available` (EDT still starting); and `Failed to get project errors: <msg>` on an unexpected exception.
- **Unresolved-marker warnings.** Markers whose location cannot be resolved are **never silently dropped**. With no `objects` filter they appear with a `<unresolved: <project>>` placeholder location and a trailing warning; with an `objects` filter they are excluded (membership cannot be tested) and a separate warning counts them. Both suggest `clean_project` / `revalidate_objects` — a stale index, not a code bug.
- **`objects` cannot tell a typo from a clean object.** A misspelt fragment matches nothing and reads like a clean result. Use `objectFqns` when existence matters: it reports the miss in `objectsNotFound`.
- **Size budget.** A page whose rows exceed the response size limit (~100,000 characters) stops at a row boundary and names the offset the rest start at.
- **Bilingual.** Both object filters normalize the TYPE token and nested KIND tokens to both languages (`Справочник.Catalog` ≡ `Catalog.Catalog`); the object **NAME** segment is programmatic and never translated — pass the real name, not a synonym. `modules` items accept bilingual type and kind tokens; `checkId` is literal.
- **Flaky output channel.** If the result arrives garbled or as a bare `Error`/`Done`, do NOT retry-spam. Check the EDT log (`<workspace>/.metadata/.log`) and confirm the server is up (`get_server_status`).

## Counting: `groupBy`

**Purpose.** Aggregate the configuration's validation problems (EDT markers) into counts, grouped by **severity** and by **project**. Read-only — it reads `IMarkerManager.markers()` and never mutates the model. Output is two markdown tables: an `### Overall Totals` table (one row per `MarkerSeverity`) and a `### By Project` table (one row per project, with a per-severity column breakdown and a per-project Total). It is the "how healthy is this config?" bird's-eye view; for the individual problems with file/line/message use `get_project_errors`.

**Preconditions.**
- Running MCP server (`:8765`), workspace `D:\WS\EDT`. Test project: `TestConfiguration`.
- The project must be **fully indexed** before the counts are trustworthy — call `list_projects` first and require `State=ready`. Markers are produced by EDT validation; right after a `-clean` redeploy the index/validation is still rebuilding, so counts can read low or zero until validation settles.
- `projectName` is **optional**. Omit it to summarize every project in the workspace; pass it to filter to one project (validated to exist before counting).
- No open editor, no cursor, no module address. Does NOT mutate — no revert needed.

**Call (real).** Verified live against `TestConfiguration` (EDT 2026.1.1):
```
get_project_errors(
  projectName="TestConfiguration",
  groupBy="project"
)
```
To summarize the whole workspace instead, omit `projectName`:
```
get_project_errors(groupBy="project")
```
Repeat with `groupBy="check"`. Expect `| Check code | Severity | Count | Fix registered | Modules |`. Compare `Fix registered` with `get_project_errors` for the same check. An `interactive` cell means every registered fix requires the IDE. A `yes` cell means a potentially automated fix is registered.

**Result.** Markdown resource (`embedded://get_project_errors.md`), not a JSON envelope. Real output captured from the live workspace:
```markdown
## Problem Summary

### Overall Totals

| Severity | Count |
|----------|-------|
| ERRORS | 1 |
| BLOCKER | 2 |
| CRITICAL | 0 |
| MAJOR | 7 |
| MINOR | 4 |
| TRIVIAL | 0 |
| **TOTAL** | **14** |

### By Project

| Project | Errors | Blocker | Critical | Major | Minor | Trivial | Total |
|---------|--------|---------|----------|-------|-------|---------|-------|
| TestConfiguration | 1 | 2 | 0 | 7 | 4 | 0 | 14 |
```
Structure (from `ProblemSummary`):
- **`### Overall Totals`** — one row per `MarkerSeverity` value in enum order (`ERRORS, BLOCKER, CRITICAL, MAJOR, MINOR, TRIVIAL`), then a bold `**TOTAL**` row. `NONE` is shown only if its count is non-zero (skipped when zero — almost always skipped). The `TOTAL` here is the grand sum over **all** severities present (so if `NONE` markers existed they would be included in this grand total even though the column is hidden).
- **`### By Project`** — fixed columns `Project | Errors | Blocker | Critical | Major | Minor | Trivial | Total`. The per-project `Total` is `sumDisplayedSeverities(...)` = the sum of exactly those six displayed columns (it deliberately **excludes** `NONE`, so the per-project Total always equals the visible columns).
- When no markers match (clean project, or filtered to a project with zero problems) the `### By Project` section is replaced by `*No problems found.*` — the `### Overall Totals` table still renders with all-zero counts and `**TOTAL** | **0**`. `TestConfiguration` ships a `CommonModules/Error` module with a deliberate syntax error, so a clean `ready` index should report at least one `ERRORS` there — a `0`/empty result usually means validation has not finished yet.

**Gotchas.**
- **Success is a plain Markdown resource, NOT a `{success:true,…}` JSON envelope.** Assert on Markdown substrings (`## Problem Summary`, `### Overall Totals`, `### By Project`, a severity name, the project name). Do not look for a JSON `success` field on the happy path.
- **Genuine-failure error contract is the structured JSON envelope.** Unlike the happy path, real failures return `ToolResult.error(...).toJson()` → `{"success":false,"error":"…"}` with `isError:true`. Triggers: `IMarkerManager` service unavailable → `"IMarkerManager service is not available"`; a `projectName` that does not exist → `"Project not found: <name>"`; any unexpected exception → the exception message (also logged via `Log.error`). A non-existent project is a genuine error here (structured envelope), not an informational markdown listing.
- **`State=ready` is load-bearing.** Counts are only meaningful after validation/indexing completes. Polling `get_project_errors` while a project shows `State=building` (e.g. right after `-clean` redeploy or opening `IRP`) can return artificially low or zero counts. Re-check `list_projects` for `ready`, then re-call once.
- **Filter is an exact project-name match.** The `projectName` filter compares `marker.getProject().getName().equals(projectName)` — exact, case-sensitive, on the programmatic workspace project name (the `Name` column from `list_projects`). It is NOT bilingual and NOT a synonym; there is no metadata TYPE token here, so the ru/en resolution concerns do not apply to this tool.
- **Markers with no project are skipped.** Any marker whose `getProject()` is null is silently ignored (not counted). Severity `null` is bucketed as `NONE` (which is then hidden from totals unless non-zero).
- **Per-project Total vs grand TOTAL can differ if NONE exists.** The grand `**TOTAL**` in Overall Totals sums every severity (including `NONE`); each per-project `Total` sums only the six displayed columns. In practice `NONE` is 0, so they match — but do not assert that the grand total equals the sum of per-project Totals as an invariant.
- **Flaky output channel.** If the result comes back garbled/empty (a bare `Error`/`Done` instead of the tables), do not retry-spam. Re-verify independently: the EDT log `D:\WS\EDT\.metadata\.log` records the full request/response, and the call without `groupBy` lists the underlying markers. The call is read-only, so `git status` on `TestConfiguration` should stay clean regardless.
- **Big config (`IRP`) is slow/large.** Summarizing the whole workspace (no `projectName`) or filtering to `IRP` walks every marker in a real config and can return large counts — fine, but prefer filtering to `TestConfiguration` for a fast, deterministic representative result.
