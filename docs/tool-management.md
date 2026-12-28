# Tool Management

Control which MCP tools are exposed to AI assistants. This lets you reduce context window usage and restrict AI to read-only operations when needed.

## Sections

The tools are divided into ten sections. The **Tools** tab and the `toolsets` tool use the same ones. The section ids are what
`toolsets` takes; the [tool reference](tools/README.md) lists the tools of every section.

| Section | Id | Contents |
|---|---|---|
| [Projects & Server](tools/README.md#projects--server) | `projects` | Projects in the workspace, import and export, background jobs, server state and tool discovery |
| [Errors & Checks](tools/README.md#errors--checks) | `errors` | Configuration problems, the checks that report them and their quick fixes |
| [Code](tools/README.md#code) | `code` | Read, search and write BSL modules, navigate symbols, inspect calls, validate queries |
| [Metadata](tools/README.md#metadata) | `metadata` | Discover, create, edit and refactor metadata. Check extension properties with `get_metadata_details(controlledMismatches: true)`. |
| [Forms, Templates & DCS](tools/README.md#forms-templates--dcs) | `forms` | Form layouts and screenshots, form validation, templates and data composition schemas |
| [Applications & Infobases](tools/README.md#applications--infobases) | `applications` | Launch configurations, running applications, infobases, their update, sessions and extensions |
| [Testing & Debugging](tools/README.md#testing--debugging) | `debug` | Work in a running test client; breakpoints, stepping, variables and expressions |
| [Performance & Logs](tools/README.md#performance--logs) | `performance` | Capture and compare performance measurements; the event log and technological logs |
| [Comparison](tools/README.md#comparison) | `comparison` | Three-way configuration comparison and merge rules |
| [Git](tools/README.md#git) | `git` | Git commands and branch/infobase bindings |

`git` and `get_form_screenshot` are **disabled by default**. Enable them in **Window → Preferences → AIDA MCP → Tools**.
`toolsets` only changes what `tools/list` shows and does not enable a disabled tool.

Enable or disable entire sections or individual tools from the **Tools** tab in **Window → Preferences → AIDA MCP**. The search field above the tool tree lists the tools whose name contains the text, without their groups; clearing it brings the groups back. Disabled tools are filtered out of `tools/list` responses. If a client calls a disabled tool directly through `tools/call`, the server returns a message explaining that the tool is disabled.

`open_editor` additionally requires **Allow UI navigation** in **AIDA MCP > General**
(off by default). It opens metadata objects, members and managed forms by `fqn`, or a BSL module
by `fqn` + `moduleType` with an optional `line` or `methodName`. Pass `projectName`.
Calls require an EDT workbench and wait at most 5 seconds for its UI thread; timed-out queued
requests are cancelled. See the [open_editor guide](../mcp/bundles/com.ditrix.edt.mcp.server/guides/open_editor.md).

## Presets

Quickly switch between common tool configurations using presets:

| Preset | Id | Description |
|--------|----|-------------|
| **All Tools** | `all-tools` | Everything, including the tools that are off by default |
| **Standard** | `standard` | Everything except the tools that are off by default. The debugger and the profiler are on |
| **Read Only** | `read-only` | Reading metadata and code without changes. Off: every tool that writes, and the whole sections Applications & Infobases and Testing & Debugging. `revalidate_objects`, `compare_configurations` and `toolsets` stay on |
| **Custom** | `custom` | Your own choice |

Select a preset from the dropdown in the Tools tab. The dropdown shows the preset you last chose and keeps it when you tick or untick individual tools, so a new writing tool of a later version is disabled in an edited Read Only profile too. Choose "Custom", "Disable all" or "Restore Defaults" to opt out.

Settings of earlier versions survive the update. A disabled tool stays disabled under its new name. **Development** becomes
**Standard**, **Analysis Only** and **Code Review** become **Read Only**, and `EDT_MCP_TOOL_PRESET` still takes the old ids.

For scripted launches, set **`EDT_MCP_TOOL_PRESET=<preset id>`** on the EDT process before
startup: `all-tools`, `standard` or `read-only`. These predefined IDs are
case-insensitive; surrounding whitespace is ignored. The value is resolved once, on first use,
including in-process bridge calls and manual server starts when early
startup is disabled. A predefined preset replaces the effective tool selection **for this
session only**; stored Tools preferences are untouched by launch-preset resolution and registry
reads, including their migration state. An unset variable, a blank value or `custom` uses the
stored selection; explicit `custom` logs one INFO line explaining that there is no launch override.
An unknown ID is ignored and logged once at WARNING, listing only the predefined override IDs
and explaining that unset or `custom` uses the stored selection.

The Tools tab always displays and edits the saved selection, and shows a read-only note when
a launch preset is active. Opening the tab still runs normal stored-preference migrations;
unchanged OK/Apply preserves the saved selection and preset ID. Deliberate edits are saved for
a launch without the override, while the active session keeps its launch preset. Progressive
disclosure still narrows the enabled preset's tools; set `EDT_MCP_PROGRESSIVE_DISCLOSURE=false`
when checking its full `tools/list` catalogue. See
[the preset wire checks](../tests/TESTING.md#launch-preset-wire-checks) for the e2e launch recipe.

## Per-Tool Parameter Defaults

Some tools have configurable default values for parameters like result limits. These defaults are used when the AI client doesn't specify the parameter explicitly:

| Tool | Parameter | Default | Range |
|------|-----------|---------|-------|
| `get_project_errors` | `limit` | 100 | 1–1000 |
| `get_markers` | `limit` | 100 | 1–1000 |
| `get_metadata_objects` | `limit` | 100 | 1–1000 |
| `get_content_assist` | `limit` | 100 | 1–1000 |
| `search_in_code` | `limit` | 100 | 1–500 |
| `search_in_code` | `contextLines` | 2 | 0–5 |
| `read_module_source` | `maxLines` (preferences only) | 500 | 100–50000 |
| `terminate_launch` | `timeout` (seconds) | 10 | 1–120 |
| `write_module_source` | Whole-module overwrite (deprecated, preferences only) | off | off, on |

Configure these in the Tools tab by selecting a tool that has configurable parameters — the parameter editors appear in the details panel below the tool tree.

`write_module_source` edits an existing module in blocks. Its deprecated whole-module overwrite
(`mode=replace` over code, with `overwrite` and `expectedSource`) is off by default; turning it on
also puts them back into the tool's schema. The environment variable
`EDT_MCP_WHOLE_MODULE_OVERWRITE=on|off` on the EDT process wins over the preference.

## Progressive Tool Disclosure (dynamic toolsets)

For clients that work better with a small initial tool surface, the server can expose
only the **Projects & Server** section up front and reveal the rest on demand — shrinking the
always-loaded `tools/list`. This is **off by default** (the full list is exposed,
unchanged); turn it on with the **Progressive disclosure** checkbox on the **Tools** tab.
The `EDT_MCP_PROGRESSIVE_DISCLOSURE` environment variable, when set, overrides the checkbox
for that EDT session. A headless EDT always lists every enabled tool.

It pays off only for a client that re-reads `tools/list` on `notifications/tools/list_changed`
and does not already load tools on demand. Codex and Claude Code already load MCP tools on demand,
so it saves them nothing. Codex without its `mcp_tool_list_changed` feature never sees the
revealed tools.

When on, only the `projects` toolset (projects, jobs, server state, guides and `toolsets` itself) appears in
`tools/list`. To use more tools:

1. Call **`toolsets`** without arguments to see the sections and their tools.
2. Call **`toolsets`** with `action=enable` and `toolsets=[ids]` (e.g. `["code","debug"]`); `action=disable` hides them again.
3. **Re-request `tools/list`** — the revealed tools now appear.

The revealed toolsets belong to one MCP session (over stdio, one connection): a new session starts
from `projects`, and other sessions do not see the change. Stateless requests (MCP 2026-07-28), clients
behind the [Multi-EDT proxy](../proxy/README.md) and the in-process bridge have no session of their
own there and share one set until EDT restarts.

The server pushes `notifications/tools/list_changed` whenever that surface changes —
to the session's own streams after `toolsets` reveals a section, and to every client after the
**Tools** tab enables or disables tools — through an open SSE stream or an attached stdio connection. A client without one
must re-list after enabling (the `toolsets` response says so). The server ends an SSE stream
after about ten minutes and expects the client to open it again: a `GET` stream ends with a `retry:`
field, a `subscriptions/listen` one with the answer to its request. A change made in between is told as
the next stream opens; a client that sends `Last-Event-ID` is not told twice. A hidden tool is
only hidden from `tools/list`; it remains callable by name.

