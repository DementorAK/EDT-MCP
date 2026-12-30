# AIDA MCP - AI Dev Automation for EDT

> **This is a fork** of [DitriXNew/EDT-MCP](https://github.com/DitriXNew/EDT-MCP), maintained by
> Kinash Dmitry. It has its own version numbers, releases and update site.
> [Why it exists, how it is numbered and what changed](docs/fork.md).
> Report problems of this build [here](https://github.com/DementorAK/EDT-MCP/issues), not to the original project.

MCP (Model Context Protocol) server plugin for 1C:EDT, enabling AI assistants (Claude, GitHub Copilot, Cursor, etc.) to interact with EDT workspace.
It connects an assistant to the projects, diagnostics, code and metadata already available in your EDT workspace.
Use it to inspect a configuration, make edits, validate changes and work with running applications through MCP tools.
The plugin ships both local stdio and HTTP transports; choose the setup your client supports.

- Browse projects, configuration properties, metadata and BSL modules.
- Read diagnostics, validate queries and revalidate objects.
- Search code, inspect types, follow references and call hierarchies.
- Edit BSL in blocks and [move exported methods](docs/tools/move_methods.md) between common modules with a preview of caller changes.
- Edit metadata, forms, text templates and XDTO packages.
- Inspect form layouts and capture screenshots.
- Launch clients normally, minimized, on another screen or isolated (Windows/Linux; hidden on macOS); update databases and manage infobase sessions.
- Work in a running 1C client as a user does: read forms, fill in fields, press buttons, take screenshots.
- Debug and profile.
- Compare configurations against git revisions.
- [Keep personal data of an infobase from the AI](docs/anonymization.md): anonymize the infobase once by your own rules.
- Choose tool presets and reveal toolsets on demand.

## Requirements

- 1C:EDT 2027.1.0 or 2026.2.2 (Ruby); compatibility with earlier versions is not guaranteed
- Runs on the JRE bundled with EDT (the plugin runtime floor is Java 17); no separate Java installation is needed

See [compatibility details](docs/features.md) and [CI details](docs/building.md) for the supported platform and build baseline.

## Installation

In EDT, choose **Help → Install New Software...**, add `https://dementorak.github.io/EDT-MCP/`,
select **AIDA MCP - AI Dev Automation for EDT**, and restart EDT.

Version 1.2.5 and earlier of this fork, listed as "EDT MCP Server", updates to it: [how](docs/installation.md#update-from-125-and-earlier).

For a one-shot Windows install, close EDT and run this with your actual executable path:

```cmd
"<path-to-EDT>\1cedt.exe" -nosplash -application org.eclipse.equinox.p2.director -repository https://dementorak.github.io/EDT-MCP/ -installIU com.dementorak.edt.mcp.server.feature.feature.group -profileProperties org.eclipse.update.reconcile=true
```

**Form screenshots** on EDT 2027.1 work on Windows only and need no JVM flag. On EDT 2026.2, before enabling `get_form_screenshot`, read the [JVM flag requirements and form-designer effects](docs/installation.md#required-jvm-flag-for-form-screenshots).

See [installation and preferences](docs/installation.md) for screenshots, updates and preferences, and [status-bar controls](docs/status-bar.md).

## Connecting a client

Use `/mcp/plaintext` on the same HTTP port for clients that need full results in `content[0].text`.
For stdio, add `"-resultMode", "plaintext"` to the launcher arguments (`"structured"` gives JSON results a short text digest).
Without an override, `/mcp` and stdio use EDT's **Plain text mode** preference. Clients can share one EDT with different modes.

For local stdio, use **Window > Preferences > AIDA MCP > General**: clear **Enable MCP over HTTP**,
then click **Copy stdio .mcp.json** and merge the entry into your client's configuration.
Apply to stop HTTP as well. The bundled bootstrap uses EDT's Java and explicit install/workspace paths.
On Linux, stdio only attaches to an already running EDT; on Windows it starts EDT if needed.

For HTTP clients, click **Start** in the EDT status bar before connecting, or enable **Auto-start** in
**Window > Preferences > AIDA MCP > General** (off by default); see [HTTP startup](docs/installation.md#starting-http).

For HTTP, the default endpoint is `http://localhost:8765/mcp`. The minimal configurations differ as follows:

| Client | Configuration | Setup |
|---|---|---|
| stdio (including Claude Desktop) | Paste the generated entry; no Node.js needed | [Transport and startup limits](docs/stdio.md) |
| VS Code / GitHub Copilot | `.vscode/mcp.json`, top-level `servers` | [VS Code](docs/clients.md#vs-code--github-copilot) |
| Cursor | `.cursor/mcp.json`, top-level `mcpServers`; use `/mcp/plaintext` | [Cursor](docs/clients.md#cursor-ide) |
| Claude Code | `.claude.json`, top-level `mcpServers`, `type: "http"` | [Claude Code](docs/clients.md#claude-code) |
| Claude Desktop over HTTP | Use the `mcp-remote` stdio bridge (requires Node.js) | [Claude Desktop](docs/clients.md#claude-desktop) |
| Cline | Top-level `mcpServers`, `type: "streamableHttp"` | [Cline](docs/clients.md#cline---extension-for-vscode) |
| Antigravity | Top-level `mcpServers`, `serverUrl` instead of `url` | [Antigravity](docs/clients.md#antigravity) |

VS Code / Copilot:

```json
{"servers": {"AIDA MCP": {"type": "sse", "url": "http://localhost:8765/mcp"}}}
```

Cursor:

```json
{"mcpServers": {"AIDA MCP": {"url": "http://localhost:8765/mcp"}}}
```

Claude Code:

```json
{"mcpServers": {"AIDA MCP": {"type": "http", "url": "http://localhost:8765/mcp"}}}
```

Cline:

```json
{"mcpServers": {"EDTMCPServer": {"type": "streamableHttp", "url": "http://localhost:8765/mcp"}}}
```

Antigravity uses:

```json
{"mcpServers": {"EDTMCPServer": {"serverUrl": "http://localhost:8765/mcp"}}}
```

Every transport (`/mcp`, `/mcp/plaintext`, stdio and the Multi-EDT proxy) returns the same short `instructions`
in its `initialize` result: work through the tools rather than the project's files, and when the tools cannot do
a task, stop and offer the user an issue in this repository. Clients that support `instructions` add it to the
model's context; others ignore it. There is no setting for it.

The [client setup guide](docs/clients.md) includes full snippets, `mcp-remote` and the
[Multi-EDT proxy](docs/clients.md#multi-edt-proxy) for routing between workspaces.

## Tools

The generated [full tool reference](docs/tools/README.md) lists every built-in tool, parameter and guide, grouped by toolset.
For enablement, presets and progressive disclosure,
see [tool management](docs/tool-management.md). The **Tools** tab of the preferences and `toolsets` use the same ten sections.

**Progressive disclosure** (the checkbox on the **Tools** tab, off by default) lists only the `projects` toolset
until the client reveals more with `toolsets`. Turn it on only for a client that
re-reads `tools/list` on `notifications/tools/list_changed` and does not load tools on demand itself.
Codex and Claude Code already load MCP tools on demand, so it saves them nothing.

| Toolset | Purpose | Reference |
|---|---|---|
| `projects` | Projects in the workspace, import and export, background jobs, server state and tool discovery | [Projects & Server](docs/tools/README.md#projects--server) |
| `errors` | Configuration problems, the checks that report them and their quick fixes | [Errors & Checks](docs/tools/README.md#errors--checks) |
| `code` | Read, search and write BSL modules, navigate symbols, inspect calls, validate queries | [Code](docs/tools/README.md#code) |
| `metadata` | Discover, create, edit and refactor metadata. Check extension properties with `get_metadata_details(controlledMismatches: true)`. | [Metadata](docs/tools/README.md#metadata) |
| `forms` | Form layouts and screenshots, form validation, templates and data composition schemas | [Forms, Templates & DCS](docs/tools/README.md#forms-templates--dcs) |
| `applications` | Launch configurations, running applications, infobases, their update, sessions and extensions | [Applications & Infobases](docs/tools/README.md#applications--infobases) |
| `debug` | Work in a running test client; breakpoints, stepping, variables and expressions | [Testing & Debugging](docs/tools/README.md#testing--debugging) |
| `performance` | Capture and compare performance measurements; the event log and technological logs | [Performance & Logs](docs/tools/README.md#performance--logs) |
| `comparison` | Three-way configuration comparison and merge rules | [Comparison](docs/tools/README.md#comparison) |
| `git` | Git commands and branch/infobase bindings | [Git](docs/tools/README.md#git) |

## Skills

The server ships short workflow skills in the [Agent Skills](https://agentskills.io/specification) format. Each is an
MCP resource `skill://<name>/SKILL.md`, listed by `resources/list` and read with `resources/read`; the `initialize`
instructions point the model at them. The [Multi-EDT proxy](proxy/README.md#stateless-posts-2026-07-28)
serves them from the selected EDT. The [stdio bridge](docs/stdio.md) also serves bundled skills before
EDT attaches on MCP 2026-07-28.

| Skill | Load it for |
|---|---|
| `edt-work-through-tools` | Any task: discover, read, change through write tools, check errors; what to do when the tools cannot do it |
| `edt-metadata-changes` | Creating, modifying, deleting, renaming, cloning or adopting metadata by FQN |
| `edt-bsl-code` | Reading, searching and writing BSL module code |
| `edt-module-address` | Passing a module as `fqn` + `moduleType`, and a refused module address |
| `edt-long-operations` | Job mode: `jobId`, polling, cancelling, an unknown outcome and safe retries |
| `edt-run-and-debug` | Launching, updating an infobase, breakpoints and stepping |
| `edt-test-client` | Working in a running 1C client as a user does: forms, fields, buttons, tables, screenshots |

A skill lists the tools it covers in its frontmatter (`metadata.edt-mcp-tools`). The guide of each listed tool and
its error text name the skill. The **Skills** tab of the plugin preferences shows every skill with its description,
tools and text.

On MCP 2026-07-28 all three transports declare `io.modelcontextprotocol/skills` in `server/discover`.
Clients can list the skills with `skills/list`, load a manifest with `skills/get` and read each file
with `resources/read`. Earlier clients still use `initialize`. Legacy stdio does not advertise resources.

## Security in brief

HTTP binds to `127.0.0.1` unless remote access is configured; remote access requires an auth token.
Treat connected clients as trusted: tools can edit files, update databases and execute debug expressions.
Windowed EDT asks for human consent before gated destructive operations by default; the dialog waits 45 s,
below common client timeouts ([request timeouts](docs/clients.md#request-timeouts)).
**Explicit stdio `-headless` allows everything:** per-tool disabling, read-only presets and the consent window do not apply.
Preview/confirm steps and tool preconditions still apply.
Tools return the data of an infobase as it is until you turn on [protection of infobase data](docs/anonymization.md). See the [security and trust model](docs/security.md).

**Locations outside a project go through named Allowed roots.** In windowed EDT pass
`<root>/<relative path>`, not an absolute path; `get_server_status` lists the root names. Headless EDT accepts any
path. Upgrading: existing unnamed entries in
**Allowed roots** get names from their last folder on first use (shown on the General tab); a headless or CI EDT
declares `EDT_MCP_ALLOWED_ROOTS=name=folder;name=folder`. See [Allowed roots](docs/security.md).

## Documentation

| Article | Contents |
|---|---|
| [About this fork](docs/fork.md) | Why the fork exists, its versions, changes and relation to the original |
| [Removed functionality](docs/removed-functionality.md) | What the fork removed from the original project, and why |
| [Features](docs/features.md) | Full feature list and compatibility |
| [Installation](docs/installation.md) | Update site, Windows command, JVM flag, HTTP startup and preferences |
| [Status bar](docs/status-bar.md) | Server status, execution controls and user signals |
| [Clients](docs/clients.md) | Every client's full setup, HTTP bridge and Multi-EDT proxy |
| [stdio](docs/stdio.md) | Bundled bootstrap, local transport, startup modes and limits |
| [Tool management](docs/tool-management.md) | Sections, presets, defaults and progressive disclosure |
| [Tool reference](docs/tools/README.md) | Generated index linking to every per-tool page |
| [Tool overviews](docs/tool-overviews.md) | Detailed usage summaries grouped by toolset |
| [Output formats and API](docs/output-formats.md) | Markdown/JSON policies, contracts and HTTP endpoints |
| [Security](docs/security.md) | Trust model, destructive consent, vendor support and infobase authentication |
| [Infobase sessions](docs/features/infobase-sessions.md) | Inspect and clear database-update blockers |
| [Three-way comparison](docs/features/comparison.md) | Compare revisions, inspect nodes and author merge rules |
| [Text templates](docs/features/text-templates.md) | Read and safely update TextDocument template contents |
| [XDTO packages](docs/features/xdto-packages.md) | Author package members and inspect validation results |
| [Technological log](docs/features/tech-log.md) | Capture 1C technological logs and investigate them problems-first |
| [E2E test cases](docs/e2e/mcp-test-cases.md) | Manual and automated tool verification scenarios |
| [Building](docs/building.md) | Maven/Tycho prerequisites, scripts, options and examples |

Contributors should read [CONTRIBUTING.md](CONTRIBUTING.md) and [CLAUDE.md](CLAUDE.md); see also the [Code of Conduct](CODE_OF_CONDUCT.md).

## Building from source

See [docs/building.md](docs/building.md) for prerequisites, script options and examples.
Build from the repository root with `bash source/compile.sh` (JDK 25 and Maven 3.9+).
The output is a p2 update-site archive for installation through EDT.

## License
Copyright (C) 2025-2026 DitriX, Diversus23, Jimmo910 and contributors: the
[original project](https://github.com/DitriXNew/EDT-MCP)

Copyright (C) 2026 Kinash Dmitry: changes of [this fork](docs/fork.md)

Licensed under GNU AGPL v3.0
