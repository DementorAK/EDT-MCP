---
name: edt-test-client
description: Load before working in a running 1C client as a user does - opening forms, filling fields, pressing buttons, reading tables and messages, taking screenshots - to test a change or enter data without Vanessa Automation or testpilot.
metadata:
  edt-mcp-tools: get_client_ui client_ui_action get_client_screenshot launch terminate_launch
---
# Test in a running 1C client

1. Start: `launch` (projectName and applicationId, or launchConfigurationName) with `automatedTestingMode="TESTCLIENT"`. The mode cannot be added to a running client; `restartIfRunning=true` restarts it. The launch is asynchronous: repeat `get_client_ui` until it answers.
2. Open: `client_ui_action` `open` with a link such as `e1cib/list/Catalog.Goods` or `e1cib/command/Document.Order.Create`.
3. Read: `get_client_ui` gives element names, values, `messages` and `dialog`; with `table` it gives rows. Never guess names.
4. Act, one step per call: `input`, `select`, `toggle`, `click`; for rows `addRow`, `input`, `endEditRow`, `openRow`. Compare the returned `value` with what you sent.
5. Check after each write: `success` only means the action was done. Look at `messages`, `dialog` (answer with `click` and the button's `title`) and ` *` in the window title (unsaved). Prove the result by opening the list and reading its rows.
6. `get_client_screenshot` is for looks only; read values with `get_client_ui`.
7. End with `terminate_launch`.

Actions change real data and have no undo: use a copy of a production infobase. The user confirms them in EDT; after a refusal, stop and ask. On `mutationOutcomeUnknown` read the form before repeating. A silent client may be stopped at a breakpoint: see `edt-run-and-debug`.
