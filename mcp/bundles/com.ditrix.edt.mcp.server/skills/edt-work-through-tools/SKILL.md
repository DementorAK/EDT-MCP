---
name: edt-work-through-tools
description: Load before any task on a 1C:EDT project served by this server. The working order (discover, read, change, check, try it in the application) and what to do when the tools cannot do the task.
metadata:
  edt-mcp-tools: list_projects get_metadata_objects get_project_errors update_database launch get_client_ui get_event_log get_tool_guide
---
# Work on EDT through the tools

Work on the project's metadata and code only through this server's tools. Touch its files on disk only when the user explicitly says so.

1. Discover. `list_projects` names the projects. `get_metadata_objects` (projectName, metadataType, nameFilter) finds objects. `get_metadata_details` (objectFqns) shows their properties and members. `list_modules` lists the BSL modules by `fqn` and `moduleType`.
2. Read before you change: `get_module_structure`, then `read_module_source`.
3. Change only through the write tools: `create_metadata`, `modify_metadata`, `delete_metadata`, `write_module_source` and the like. Most destructive tools preview first and apply with `confirm=true`; the tool's description says so.
4. Check after every change: `get_project_errors` (projectName, objectFqns) or counts with `groupBy`.
5. Try it in the application, when the user asked for a tested result: `update_database` (skill `edt-run-and-debug`), then work in the forms (skill `edt-test-client`). On an error read `get_event_log`, fix, and repeat from step 3.
6. For a tool's parameters and examples call `get_tool_guide("<tool>")`.

If the task cannot be done through the tools, stop and tell the user. Offer to file an issue at https://github.com/DementorAK/EDT-MCP/issues/new/choose (Bug or Feature form) that names the tools, the exact calls with their arguments, the exact answers, the EDT and plugin versions from `get_server_status`, and the configuration language.
