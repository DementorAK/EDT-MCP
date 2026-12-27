Measures the execution of BSL lines in a running debug session: with `action=start` every executed line is counted and timed, `action=stop` ends the measurement and stores it. Read the result with `get_profiling_results`. It shows both where the time goes and which code ran (coverage).

## Recipe: measure a slow action
1. `list_launch_configs`, then `launch({"launchConfigurationName":"<name>"})` (debug mode is the default).
2. Poll `debug_status` until the launch's `state` is `running`. `starting`/`synchronizing` can last minutes while EDT loads the configuration into the infobase; do not terminate or relaunch meanwhile.
3. Right before the action, so that client startup is not measured: `{"action":"start","applicationId":"<id>"}`.
4. Reproduce the action in the client (`client_ui_action`, or ask the user), then `{"action":"stop","applicationId":"<id>","name":"After optimization"}`.
5. `get_profiling_results` with the returned `measurementId`.

## Parameter details
- `action` (required) - `start` or `stop`.
- `applicationId` (required) - the running **debug** session: the id that `launch` and `debug_status` report (`launch:<configuration name>` for a configuration not bound to an application). A plain run is not enough: start the session with `launch(mode="debug")`.
- `name` - `action=stop` only: a unique name for the measurement. It must be a valid directory name (up to 120 characters, no separators, reserved device names or trailing dots/spaces), because EDT uses it as a folder. An existing or invalid name is refused before stopping.

## action=start
Returns JSON: `active`, `started` (true if this call switched the measurement on, false if it was already on), `applicationId` and a `message` with the next step. Repeating it never toggles the measurement off. The data is collected while the session runs; you see it only after `action=stop`.

## action=stop
Returns JSON: `active`, `stopped`, `applicationId`, a `message`, and `measurementId` with `name` when the new measurement was observed. Repeating it on an inactive id is a safe no-op.

The tool waits at most five seconds for the new measurement. When exactly one arrives, it gets the requested `name` and the answer reports the name EDT really stored. EDT saves before notifying listeners: a listener failure after an observed rename still returns success, with a note that the profiling view may need a refresh. An unobserved rename is an error even though the measurement stopped. Existing measurements are never renamed. When none or several arrive in time, the answer says no measurement was named: check `get_profiling_results` with `mode=list` later.

If the debug session has already ended, the tracked state is cleared, and no measurement is identified or named.

## Read the measurement
Keep the returned `measurementId` and pass it to `get_profiling_results` for a Markdown summary. Use `mode=lines` with filters and `limit`/`offset` for line details, or `mode=compare` with the UUIDs before and after a change. `applicationId` alone never selects a stored result. No `measurementId` means the collection is not confirmed, not that the latest older result belongs to this run.
