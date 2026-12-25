Returns a **PNG of one window of a running 1C client** that EDT launched. The response type is IMAGE. The window is neither brought to the front nor clicked, and the picture is not written to disk.

## When to use
- See the real form with real data after a change: conditional appearance, layout, a report result.
- See the dialog that keeps a client waiting.
- To see a form as designed, without starting a client, use `get_form_screenshot`.

## Parameter details
- `applicationId` (optional) - the application of the running client, as `debug_status` reports it. Omit it while exactly one client is running.
- `launchConfigurationName` (optional) - the launch configuration of the running client. Needed when two clients of one application run together, for example a test client and a test manager.
- `windowId` (optional) - the window to take. By default it is the topmost window with a title, so a modal dialog is taken rather than the form it blocks. A `windowId` that is not open is refused with the list of open titled windows; copy the value from there. For an isolated client `debug_status` with `windowDiagnostics: "text"` lists them too.

## Examples
- `{}` - the only running client.
- `{applicationId: "<id from debug_status>"}`
- `{launchConfigurationName: "My test client"}`

## Notes & gotchas
- Windows only.
- The client must be started by `launch`, on the normal desktop or with `windowMode: "isolated"`. An Attach launch has no client process of its own.
- A minimized window paints nothing, so it is refused; this includes a client started with `windowMode: "minimized"`.
- A client stopped at a breakpoint may not repaint. The call then ends with an error after a few seconds; `resume` and retry.
- **The picture shows live infobase data.** Redaction cannot mask text inside a picture, so with PII redaction on the tool refuses.
- A window over 9 megapixels, or a PNG over 2 MiB, is refused: make the client window smaller.
