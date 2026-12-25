# client_ui_action

Do one user action in a running 1C client (launched with automatedTestingMode 'TESTCLIENT'): open a navigation link, click, fill a field, work with table rows, answer a dialog. It runs the application's code and can change infobase data; the user confirms it. Take element names from get_client_ui. Actions and examples: get_tool_guide('client_ui_action').

Skill: `edt-test-client`: load it by name, or resources/read `skill://edt-test-client/SKILL.md`.

## Parameters
| Parameter | Required | Type | Description |
| --- | --- | --- | --- |
| applicationId | — | string | Application of the running client, from debug_status. Optional while one client is running. |
| launchConfigurationName | — | string | Launch configuration of the running client; tells apart two clients of one application. |
| action | yes | string (one of: open, close, click, input, clear, toggle, select, choose, goToRow, openRow, addRow, editRow, endEditRow) | What to do. |
| window | — | string | Title of the window to work in. Default: the active window. |
| element | — | string | Name of the form element: a field, button or table. |
| title | — | string | Visible title instead of element, for dialog and command interface buttons. |
| value | — | string | input: text as a user types it; select: item of the choice list; endEditRow: 'cancel' to discard. |
| row | — | object | Cells that identify the row: {"<column element name>": "<displayed text>"}. |
| link | — | string | open: navigation link, e.g. e1cib/list/Catalog.Goods. |

## Guide
Does **one user action in a running 1C client**: opens a form, presses a button, fills in a field, works with table rows, answers a question. Form handlers run exactly as they do for a user. The response type is JSON and shows the state of the client after the action.

## When to use
- Go through a user scenario after a change and check what the application does.
- Enter or change data in an infobase the way a user would, with all checks of the application.
- Read the form first with `get_client_ui`: it lists the element names this tool needs. The client must be started as described there: `launch` with `automatedTestingMode: "TESTCLIENT"`.

## Confirmation
The user confirms the action in EDT: a button can post, delete or send anything, and the infobase may be a shared one. **Allow for session** covers further actions in the same infobase, not in others. The dialog names the infobase and the action.

## Actions
| `action` | Needs | What it does |
|---|---|---|
| `open` | `link` | Opens a navigation link in the main window |
| `close` | | Closes the window; unsaved changes raise a question. The main window is not closed: use `terminate_launch` |
| `click` | `element` or `title` | Presses a button, a command, or a hyperlink |
| `input` | `element`, `value` | Types the text into the field and leaves it, so that the change handlers run |
| `clear` | `element` | Clears the field and leaves it |
| `toggle` | `element` | Switches a check box to its other state; read `value` in the answer |
| `select` | `element`, `value` | Picks an item of the field's drop-down list or radio buttons |
| `choose` | `element` | Opens the field's choice form; pick there with `openRow` |
| `goToRow` | `element`, `row` | Makes the matching row of the table current |
| `openRow` | `element`, optional `row` | Double-click on a row: opens the item, or picks it in a choice form |
| `addRow` | `element` | Adds a row to the table and starts editing it |
| `editRow` | `element`, optional `row` | Starts editing a row |
| `endEditRow` | `element`, optional `value: "cancel"` | Ends the editing of the row, keeping or discarding it |

## Parameter details
- `applicationId` (optional) - the application of the running client, as `debug_status` reports it. Omit it while exactly one client is running.
- `launchConfigurationName` (optional) - the launch configuration of the running client. Needed when two clients of one application run together.
- `window` (optional) - the exact title of the window to work in. The default is the active window. Not for `open`.
- `element` - the element's name in the form, as `get_client_ui` returns it. For row actions it is the table.
- `title` - the visible title instead of `element`. Dialog buttons and the command interface are pressed by title. A title that several elements have is refused with their names.
- `value` - for `input` the text as a user would type it, in the client's locale; for `select` the displayed item; for `endEditRow` only `cancel`.
- `row` - the cells that identify the row: displayed texts by column element name, the same as `get_client_ui` returns them in `rows`. The first match from the top is taken.
- `link` - a link inside the infobase: `e1cib/list/Catalog.Goods`, `e1cib/command/Document.Order.Create`, `e1cib/app/DataProcessor.Import`, `e1cib/data/...`. English metadata type and command names work in a configuration of either script language.

## Examples
- `{action: "open", link: "e1cib/command/Catalog.Goods.Create"}`
- `{action: "input", element: "Description", value: "Table"}`
- `{action: "click", element: "FormWriteAndClose"}`
- `{action: "click", title: "Yes"}` - answer a question.
- `{action: "addRow", element: "Goods"}`, then `{action: "input", element: "GoodsQuantity", value: "3"}`, then `{action: "endEditRow", element: "Goods"}`
- `{action: "openRow", element: "List", row: {"Description": "Table"}}`

## What comes back
`activeWindow`, `windows`, `messages` and `dialog` as in `get_client_ui`, and `value`: the field's text after `input`, `clear`, `toggle` or `select`. **Compare it with what you sent**: the application may have corrected or refused it.

A refused action is an error whose `state` shows the same picture, so that the cause is usually visible without another call. While PII redaction is on, the reason and the state are withheld.

## Notes & gotchas
- `success` means that the action was done, not that the application accepted the data. Look at `messages`, `dialog` and the window title (` *` marks unsaved changes).
- **When the error carries `mutationOutcomeUnknown`, do not repeat the action at once.** Read the form first: the command may still be running or be stopped at a breakpoint (`debug_status`).
- Buttons that open a file dialog, print, or start an outside program are outside the platform's test mode; a system dialog cannot be answered here.
- There is no undo. For destructive scenarios use a copy of the infobase.

---
*Generated from the live MCP server (`get_tool_guide`) by `docs/generate_tool_docs.py`. Do not edit this file. Edit the tool's description/schema in its Java source and its guide body in `mcp/bundles/com.ditrix.edt.mcp.server/guides/<tool>.md`.*
