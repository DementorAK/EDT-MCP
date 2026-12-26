Lists the groups of tools (toolsets) and, when progressive disclosure is on, reveals or hides them in `tools/list`.

## When to use
- A tool you expect is not listed: call it without parameters, find the group the tool belongs to and reveal that group.
- To hide groups you are done with.

## Parameter details
- `action` - `list` (default), `enable` (reveal) or `disable` (hide).
- `toolsets` - the ids to reveal or hide, e.g. `["code","debug"]`; required for `enable` and `disable`, refused for `list`.

## What you get
- `action=list`: `progressiveDisclosure` (on/off), `count` and `toolsets`, each with `id`, `title`, `description`, `tools` (member names), `toolCount`, `visible` and `alwaysVisible`. `note` names the next step.
- `action=enable` / `disable`: `applied` (ids changed), `invalid` (unknown ids), `ignored` (ids that cannot be toggled), `visibleToolsets` (after the change), `progressiveDisclosure` and `note`.

## Notes & gotchas
- When progressive disclosure is **off** (the default), every tool is already listed. A change is recorded but has no effect until the user turns disclosure on (Window → Preferences → MCP Server → Tools → Progressive disclosure).
- **Re-request `tools/list` after revealing** to see the new tools. If your client holds an open SSE stream, the server also pushes `notifications/tools/list_changed` to it; other sessions are not notified.
- The change belongs to **your MCP session** (over stdio, your connection): other sessions do not see it, a new session starts with only the always visible group, and the change goes away when the session ends - after a new `initialize`, reveal your groups again. Callers without a session of their own share one set until EDT restarts: stateless requests (MCP 2026-07-28) and clients behind the Multi-EDT proxy.
- The `projects` group is always visible: asking to toggle it is ignored, not an error. When all ids are unknown, the error lists the valid ones.
