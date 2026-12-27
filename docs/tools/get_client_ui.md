# get_client_ui

Read a running 1C client as a user sees it: open windows, messages, the active form's elements with their names and values, or a table's rows. The client must be started by launch with automatedTestingMode 'TESTCLIENT'. Operate it with client_ui_action.

Skills: `edt-work-through-tools`, `edt-test-client`: load one by name, or resources/read `skill://<name>/SKILL.md`.

## Parameters
| Parameter | Required | Type | Description |
| --- | --- | --- | --- |
| applicationId | — | string | Application of the running client, from debug_status. Optional while one client is running. |
| launchConfigurationName | — | string | Launch configuration of the running client; tells apart two clients of one application. |
| window | — | string | Title of the window to read. Default: the active window. |
| table | — | string | Name of a form table: read its rows instead of the form's elements. |
| columns | — | array | With table: names of the column elements to read. Default: all visible. |
| includeHidden | — | boolean | List hidden elements too (default false). |
| limit | — | integer | Most elements (default 200) or table rows (default 50) to return. |

## Guide
Reads a **running 1C client the way a user sees it**: which windows are open, what the application told the user, the elements of a form with their names and values, or the rows of a table. The response type is JSON.

## When to use
- Check the result of a change on the real form with real data: values, availability, messages, table contents.
- Find the element names that `client_ui_action` needs.
- See what question or warning the client is waiting on.
- For the look of the form (layout, colours) use `get_client_screenshot`; for the form as designed, without a client, `get_form_screenshot`.

## Before the first call
Start the client with `launch` and `automatedTestingMode: "TESTCLIENT"`. A client started without it does not let its forms be read, and the mode cannot be turned on later. Two test clients at the same time need different `automatedTestingPort` values.

The first call starts a **test manager**: a second 1C client of the same platform version that works out of sight and takes one more licence. It runs in a service infobase of its own in the EDT workspace, which is created once for each platform version. **Nothing is installed or changed in the infobase under test**: no extension, no data processor. The manager ends together with the client, after ten minutes without calls, or with EDT.

## Parameter details
- `applicationId` (optional) - the application of the running client, as `debug_status` reports it. Omit it while exactly one client is running.
- `launchConfigurationName` (optional) - the launch configuration of the running client. Needed when two clients of one application run together.
- `window` (optional) - the exact title of the window to read. The default is the active window. A title that no window or more than one window has is refused with the open titles.
- `table` (optional) - the name of a table element of the form. The answer then has its `rows` instead of the form's `items`.
- `columns` (optional, with `table`) - names of the column elements to read, as the form's `items` list them under the table. The default is every visible column; fewer columns are faster on a long list.
- `includeHidden` (optional, default `false`) - list hidden elements too, marked `visible: false`.
- `limit` (optional, 1 to 1000) - the most elements (default 200) or rows (default 50) to return. `truncated: true` says that there are more.

## What comes back
- `activeWindow`, `windows` - titles; `main` marks the application's main window.
- `messages` - messages to the user in the active window, oldest first. They stay until the application or the user clears them, so an old message may still be there.
- `dialog` - present when a platform question or warning is active: its `texts` and `buttons`. Answer it with `client_ui_action`, action `click` and the button's `title`.
- `items` - the element tree. `type` is the element (`field`, `button`, `table`, `group`, ...), `kind` the sort of field, `value` its displayed text. `enabled: false` and `visible: false` appear only when they apply.
- For the main window `items` also has the sections (`commandGroup`) and commands (`commandButton`) of the application. Press them by `title`.
- `columns`, `rows` - displayed cell texts by column element name.

## Examples
- `{}` - the active window of the only running client.
- `{table: "List", limit: 10}` - the first ten rows of a list.
- `{table: "Goods", columns: ["GoodsItem", "GoodsQuantity"]}`
- `{window: "Sales order (create)", includeHidden: true}`

## Notes & gotchas
- Values are the texts on the screen, formatted by the client's locale, not typed data.
- Reading rows moves the table's current row, as scrolling by hand would; the form's row activation handler may run.
- A dynamic list shows what its filter and period allow, not the whole table of the database.
- A client that computes or is stopped at a breakpoint does not answer. The call then ends with an error after less than a minute; use `resume` and retry.
- The thick client of the same platform version must be installed: it creates the service infobase.
- Web clients and Attach launches are not supported: they have no client process of their own. On Linux the manager needs the same virtual display programs as `launch` with `windowMode: "isolated"`.
- **The answer contains live infobase data.** It is not masked: treat it as sensitive.

---
*Generated from the live MCP server (`get_tool_guide`) by `docs/generate_tool_docs.py`. Do not edit this file. Edit the tool's description/schema in its Java source and its guide body in `mcp/bundles/com.ditrix.edt.mcp.server/guides/<tool>.md`.*
