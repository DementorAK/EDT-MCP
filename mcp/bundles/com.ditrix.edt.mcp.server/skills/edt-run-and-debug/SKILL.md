---
name: edt-run-and-debug
description: Load before launching a 1C application, updating an infobase, debugging with breakpoints or measuring performance through this server.
metadata:
  edt-mcp-tools: get_applications list_launch_configs update_database infobase_sessions launch set_breakpoint remove_breakpoint list_breakpoints set_error_breakpoint wait_for_break debug_pause get_variables set_variable step resume evaluate_expression profiling get_profiling_results debug_status terminate_launch
---
# Run, debug and measure

- `get_applications` (projectName) lists a project's infobases; `list_launch_configs` lists the launch configurations.
- `update_database` applies the configuration to an infobase. Run it only on the user's explicit request: preview without `confirm`, then `confirm=true`. Check `infobase_sessions` first. `launch` usually updates the database first unless `updateBeforeLaunch=false`; the launch guide names the launch kinds that do not.
- `launch` (projectName and applicationId, or launchConfigurationName; mode `debug` or `run`). A running session is not relaunched; `restartIfRunning=true` terminates it first.
- Debug: `set_breakpoint` (projectName, `fqn` and `moduleType` of the module, lineNumber, optional condition), make the code run, then `wait_for_break`. Inspect with `get_variables`, step with `step` (threadId, kind `over`, `into` or `out`), continue with `resume`. `evaluate_expression` and `set_variable` run code in the application and can change its data.
- Working in the forms of a running client: skill `edt-test-client`.
- Performance and coverage: `profiling` `action=start` in a debug session, do the action, `action=stop`, then `get_profiling_results`.
- `debug_status` shows the sessions; `terminate_launch` stops one immediately.
