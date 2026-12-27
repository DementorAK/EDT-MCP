# EDT MCP Server — Tool Reference

This reference provides generated descriptions, parameters and guides; [tool overviews](../tool-overviews.md) keeps maintained usage summaries.

One page per tool: what it does, every parameter, and how it works. Generated from the live server by `docs/generate_tool_docs.py` (re-run to refresh; the source of truth is each tool's Java).

**102 tools.**

## Projects & Server

> Projects in the workspace, import and export, background jobs, server state, guides, toolsets and EDT dialogs.

| Tool | Description |
|------|-------------|
| [`build_external_objects`](build_external_objects.md) | Compile external 1C data processors and reports into .epf/.erf files. The project needs an associated infobase AND an installed 1C runtime (see create_infoba… |
| [`cancel_job`](cancel_job.md) | Cancel a background job by jobId. DESTRUCTIVE. Two-phase: call once WITHOUT confirm to see the owning tool, state and progress, then again with confirm=true… |
| [`clean_project`](clean_project.md) | Rebuild an EDT project from the on-disk src/ files and revalidate everything. Direction DISK -> MODEL; slow, and it DISCARDS unsaved in-memory model edits -… |
| [`create_project`](create_project.md) | Start a new EDT configuration, extension, or external-objects project. Runs in background: an unfinished call returns a jobId - poll get_job_status, do not c… |
| [`delete_project`](delete_project.md) | Remove an EDT project from the workspace, optionally with its sources on disk. DESTRUCTIVE and IRREVERSIBLE. Two-phase: call once WITHOUT confirm to preview,… |
| [`edt_dialog`](edt_dialog.md) | Inspect open EDT modal dialogs or press an allowlisted dialog's button. List first; press only an exact returned button on an answerable dialog. Full paramet… |
| [`export_configuration_to_xml`](export_configuration_to_xml.md) | Export an EDT configuration into 1C XML files. If a jobId is returned, poll get_job_status until terminal; do not repeat the export while it runs. cancel_job… |
| [`get_bm_activity`](get_bm_activity.md) | Tell whether EDT's BM platform is idle, busy, waiting, likely stuck or deadlocked: gate counters, the threads owning active transactions, and the service ope… |
| [`get_job_status`](get_job_status.md) | Poll any background job by the jobId its owning tool returned: state, progress journal and terminal result. Parameters and examples: get_tool_guide('get_job_… |
| [`get_mcp_history`](get_mcp_history.md) | Diagnose MCP tool calls by reviewing recent requests, failures, timings, and context usage. Parameters and examples: get_tool_guide('get_mcp_history'). |
| [`get_server_status`](get_server_status.md) | Diagnose the EDT MCP server: its configuration, form render settings and the tool calls and background jobs running right now. Parameters and examples: get_t… |
| [`get_tool_guide`](get_tool_guide.md) | Retrieve detailed instructions for an MCP tool. mode=summary lists sections; section=<heading\|#anchor>; query=<text>. |
| [`import_project`](import_project.md) | Bring a project into the workspace; path decides how. A .cf/.cfe/.epf/.erf file is converted by an installed 1C:Enterprise platform, a folder of exported con… |
| [`list_projects`](list_projects.md) | Discover projects available in the EDT workspace. Parameters and examples: get_tool_guide('list_projects'). |
| [`resync_to_disk`](resync_to_disk.md) | Write the in-memory model back to the on-disk src/ files and report model-to-disk desync; fixes 'object file does not exist' failures and dangling Configurat… |
| [`revalidate_objects`](revalidate_objects.md) | Revalidate a project or a named list of objects, picking up .mdo edits made outside EDT. Targeted, lightweight alternative to clean_project - no full rebuild… |
| [`set_extension_base_project`](set_extension_base_project.md) | Change the base configuration project of an existing extension project, as EDT's project editor does: EDT rewrites DT-INF/PROJECT.PMF and restarts the extens… |
| [`toolsets`](toolsets.md) | Discover the groups of MCP tools and make them visible or hide them. Parameters and examples: get_tool_guide('toolsets'). |

## Errors & Checks

> Configuration problems, the checks that report them and their quick fixes.

| Tool | Description |
|------|-------------|
| [`apply_quick_fix`](apply_quick_fix.md) | Apply an EDT quick fix to a validation problem. Parameters and examples: get_tool_guide('apply_quick_fix'). |
| [`get_check_description`](get_check_description.md) | Understand an EDT validation rule and how to fix its diagnostic. Parameters and examples: get_tool_guide('get_check_description'). |
| [`get_project_errors`](get_project_errors.md) | Find validation errors and warnings in an EDT project, or count them with groupBy. Parameters and examples: get_tool_guide('get_project_errors'). |
| [`project_checks`](project_checks.md) | List or change EDT validation checks; switch, create, copy or delete check-settings profiles. Writes ask for consent; profile deletion is destructive. Parame… |

## Code

> BSL modules: structure, reading, writing, search, navigation, call hierarchy, queries, documentation and markers.

| Tool | Description |
|------|-------------|
| [`get_content_assist`](get_content_assist.md) | Find valid BSL completion suggestions at a source-code position. Parameters and examples: get_tool_guide('get_content_assist'). |
| [`get_markers`](get_markers.md) | Find bookmarks and TODO-style task markers in the workspace. Parameters and examples: get_tool_guide('get_markers'). |
| [`get_method_call_hierarchy`](get_method_call_hierarchy.md) | Trace which BSL methods call a method or are called by it; optional depth walks the chain transitively for impact analysis (callers only, max 5). Finds STATI… |
| [`get_module_structure`](get_module_structure.md) | Discover procedures, functions, regions, and execution contexts in a BSL module. Parameters and examples: get_tool_guide('get_module_structure'). |
| [`get_platform_documentation`](get_platform_documentation.md) | Look up a built-in 1C type or global function in the platform documentation. Returns headers and member names by default - pass responseFormat='detailed' for… |
| [`get_symbol_info`](get_symbol_info.md) | Inspect the type and documentation of a BSL symbol at its source location. Parameters and examples: get_tool_guide('get_symbol_info'). |
| [`go_to_definition`](go_to_definition.md) | Locate the source definition of a BSL symbol or metadata object. Parameters and examples: get_tool_guide('go_to_definition'). |
| [`list_modules`](list_modules.md) | Discover BSL modules available in an EDT project. Parameters and examples: get_tool_guide('list_modules'). |
| [`move_methods`](move_methods.md) | Move exported BSL methods between common modules and rewrite calls across the configuration. CASCADES. Preview without confirm, review all pages and manual f… |
| [`open_editor`](open_editor.md) | Open an EDT editor for metadata, a managed form, or BSL source: the object's own editor by fqn, or its BSL module when moduleType, line or methodName is give… |
| [`read_module_source`](read_module_source.md) | Inspect the source of a BSL module: all of it, a range of lines or named procedures and functions. Parameters and examples: get_tool_guide('read_module_sourc… |
| [`search_in_code`](search_in_code.md) | Literal/regex full-text search across BSL modules or data composition schemas. Matching is textual and NOT ru/en dialect-aware, so a query in one BSL languag… |
| [`set_markers`](set_markers.md) | Set or remove a bookmark with a text on a line of a BSL module; the module itself is not changed. Parameters and examples: get_tool_guide('set_markers'). |
| [`validate_query`](validate_query.md) | Check a 1C query or stored BSL query literals for syntax and metadata-reference errors. Parameters and examples: get_tool_guide('validate_query'). |
| [`write_module_source`](write_module_source.md) | Create or edit BSL source, or remove a blank object/manager module. Edit in blocks, not the whole module: searchReplace, line or method modes, several in one… |

## Metadata

> Metadata objects: discovery, properties, subsystems, pictures, references, creating, changing, deleting, renaming, cloning and adopting.

| Tool | Description |
|------|-------------|
| [`adopt_metadata_object`](adopt_metadata_object.md) | Add a base-configuration object or member to an extension for customization (action='adopt'), or bring an adopted copy up to date with its changed source: ca… |
| [`apply_metadata_changes`](apply_metadata_changes.md) | Run a sequence of create_metadata / modify_metadata / delete_metadata calls on one project in one request. Each step is {action, ...that tool's own arguments… |
| [`business_process_route_map`](business_process_route_map.md) | Read, replace or remove a BusinessProcess route map. Call action='get' before replacing; replace discards all existing items, preserving point identity only… |
| [`clone_metadata`](clone_metadata.md) | Clone metadata objects with EDT's native copy: one object inside its project or into another one, or a set into another project, optionally swapping a name p… |
| [`create_metadata`](create_metadata.md) | Add a new metadata object or member to a configuration. Autosort places governed objects; ask the user about manual order. Parameters and examples: get_tool_… |
| [`delete_metadata`](delete_metadata.md) | Delete a metadata object or member (FQN-addressed). DESTRUCTIVE and CASCADING: EDT also removes the REFERENCES to it across forms and metadata; the referring… |
| [`find_references`](find_references.md) | Discover where a metadata object is used throughout the configuration and BSL code. Parameters and examples: get_tool_guide('find_references'). |
| [`get_common_pictures`](get_common_pictures.md) | Inventory the common pictures of a 1C configuration, or inspect one and extract its image. Parameters and examples: get_tool_guide('get_common_pictures'). |
| [`get_configuration_properties`](get_configuration_properties.md) | Inspect the identity and compatibility settings of a 1C configuration. Parameters and examples: get_tool_guide('get_configuration_properties'). |
| [`get_metadata_details`](get_metadata_details.md) | Inspect metadata objects and members, including managed-form root properties and structure, and a section's command interface. Parameters and examples: get_t… |
| [`get_metadata_objects`](get_metadata_objects.md) | Discover metadata objects available in a 1C configuration. Parameters and examples: get_tool_guide('get_metadata_objects'). |
| [`get_subsystems`](get_subsystems.md) | Discover the subsystem hierarchy of a 1C configuration, or the metadata objects of one subsystem. Parameters and examples: get_tool_guide('get_subsystems'). |
| [`modify_metadata`](modify_metadata.md) | Set properties of any metadata node, including managed-form roots, items, attributes, commands, and handlers, and edit a section's command interface. Paramet… |
| [`rename_metadata_object`](rename_metadata_object.md) | Rename a metadata object or member and rewrite the references EDT RESOLVES for it. CASCADES ACROSS THE WHOLE CONFIGURATION - BSL, forms, roles, subsystems -… |
| [`set_extension_object_mapping`](set_extension_object_mapping.md) | Disable UUID checks or relink adopted extension objects and their members to the current base by name in one atomic call (Designer: disable check / keep name… |
| [`sort_metadata`](sort_metadata.md) | Inspect metadata order with mode=list, or reorder by Name, explicit order, or one sibling move. Order can carry meaning - register DIMENSIONS define indexes,… |

## Forms, Templates & DCS

> Form layout and pictures, form validation, templates and data composition schemas.

| Tool | Description |
|------|-------------|
| [`dcs`](dcs.md) | Read, author, and losslessly XML-round-trip 1C DCS schemas, settings variants, form conditional appearance, and form dynamic lists. Call action='get' first;… |
| [`get_form_layout_snapshot`](get_form_layout_snapshot.md) | Inspect the calculated visual layout of an EDT form. Parameters and examples: get_tool_guide('get_form_layout_snapshot'). |
| [`get_form_screenshot`](get_form_screenshot.md) | Visually inspect an EDT form. ATTENTION: disabled by default. EDT 2027.1 needs no flag but works on Windows only. EDT 2026.2 on Windows needs EDT started wit… *(not enabled by default)* |
| [`get_template_screenshot`](get_template_screenshot.md) | Visually inspect how a spreadsheet print template renders. Parameters and examples: get_tool_guide('get_template_screenshot'). |
| [`template_content`](template_content.md) | Read a SpreadsheetDocument template or form attribute's areas, cells, values, merges and drawings, or edit spreadsheet or text template content. Use method='… |
| [`validate_form_model`](validate_form_model.md) | Check ONE managed form for structural defects: duplicate names or ids, a data path that names no attribute, a button with no command, a handler with no proce… |

## Applications & Infobases

> Launch configurations, running applications, infobases, their update, sessions and extensions.

| Tool | Description |
|------|-------------|
| [`create_infobase`](create_infobase.md) | Create a file infobase or register an existing file/cluster infobase and bind it to an EDT project. EDT may open a Designer connection during binding when a… |
| [`create_launch_config`](create_launch_config.md) | Configure an EDT runtime client or attach to an existing 1C debug server. Parameters and examples: get_tool_guide('create_launch_config'). |
| [`delete_infobase`](delete_infobase.md) | Remove a project's infobase or its standalone-server registration, optionally deleting the database files. DESTRUCTIVE and IRREVERSIBLE. Two-phase: call once… |
| [`delete_launch_config`](delete_launch_config.md) | Remove an unused EDT runtime or attach launch configuration. Two-phase: call once WITHOUT confirm to preview, then again with confirm=true to apply. Paramete… |
| [`export_configuration_to_file`](export_configuration_to_file.md) | Export the configuration (.cf) or an extension (.cfe) FROM an application's infobase to a file via the 1C thick client - the infobase's content, not the proj… |
| [`get_applications`](get_applications.md) | Discover infobases connected to an EDT project. Parameters and examples: get_tool_guide('get_applications'). |
| [`infobase_extensions`](infobase_extensions.md) | List installed infobase extensions and install, update or uninstall .cfe files. DESTRUCTIVE: call once WITHOUT confirm to preview a write, then with confirm=… |
| [`infobase_sessions`](infobase_sessions.md) | List or terminate sessions on a running standalone-server infobase. DESTRUCTIVE for terminate: pass confirm=true; bulk termination skips Designer, while its… |
| [`launch`](launch.md) | Start a 1C application in EDT debug (default) or run mode. An already-running session is NOT relaunched - the call short-circuits with alreadyRunning:true; r… |
| [`list_launch_configs`](list_launch_configs.md) | Discover EDT runtime and server-side launch configurations. Parameters and examples: get_tool_guide('list_launch_configs'). |
| [`set_infobase_credentials`](set_infobase_credentials.md) | STORE infobase credentials (user/password) in EDT settings so update_database and launch can authenticate. The secret PERSISTS beyond this call, and addressi… |
| [`standalone_server`](standalone_server.md) | Report, stop or start the EDT standalone server (ibsrv) of a wst-server application. DESTRUCTIVE for stop/restart: it ends every session and client of that s… |
| [`terminate_launch`](terminate_launch.md) | Stop 1C sessions started by EDT. NOT two-phase for a single launch: selecting one (launchConfigurationName, or projectName + applicationId) stops it IMMEDIAT… |
| [`update_database`](update_database.md) | Apply the current EDT configuration to an infobase. Before applying, call infobase_sessions(action='list'); any non-agent session blocks the update, so clear… |

## Testing & Debugging

> Working in a running test client, screenshots, breakpoints, stepping, variables and expression evaluation.

| Tool | Description |
|------|-------------|
| [`client_ui_action`](client_ui_action.md) | Do one user action in a running 1C client (launched with automatedTestingMode 'TESTCLIENT'): open a navigation link, click, fill a field, work with table row… |
| [`debug_pause`](debug_pause.md) | Pause a running 1C debug session now and return where it is executing (thread and stack frames); unlike wait_for_break, it requests the suspend itself. Param… |
| [`debug_status`](debug_status.md) | Check which EDT debug sessions are running or paused. Parameters and examples: get_tool_guide('debug_status'). |
| [`evaluate_expression`](evaluate_expression.md) | Evaluate a BSL expression in a paused debug frame and return the value. WARNING: this executes arbitrary code in the running application - it can change stat… |
| [`get_client_screenshot`](get_client_screenshot.md) | Take a PNG of a running 1C client's window (Windows), without bringing it to the front. Shows live infobase data, unlike get_form_screenshot, which renders t… |
| [`get_client_ui`](get_client_ui.md) | Read a running 1C client as a user sees it: open windows, messages, the active form's elements with their names and values, or a table's rows. The client mus… |
| [`get_variables`](get_variables.md) | Inspect runtime variables in a paused debug frame. Parameters and examples: get_tool_guide('get_variables'). |
| [`list_breakpoints`](list_breakpoints.md) | Review configured BSL line breakpoints and workspace-wide break-on-error state. Full parameters and examples: call get_tool_guide('list_breakpoints'). |
| [`remove_breakpoint`](remove_breakpoint.md) | Stop pausing execution at a BSL source breakpoint. Address it EITHER by breakpointId OR by fqn (with moduleType) together with lineNumber - every field is op… |
| [`resume`](resume.md) | Continue a paused 1C debug session. Parameters and examples: get_tool_guide('resume'). |
| [`set_breakpoint`](set_breakpoint.md) | Pause BSL execution at a selected source line during debugging, optionally only while a condition holds or after a number of hits. Parameters and examples: g… |
| [`set_error_breakpoint`](set_error_breakpoint.md) | Create, update, enable, or disable the workspace-wide BSL break-on-error breakpoint. Full parameters and examples: call get_tool_guide('set_error_breakpoint'). |
| [`set_variable`](set_variable.md) | Change a variable while execution is paused in the debugger. WARNING: the value is EVALUATED as a BSL expression in the running application, so it can invoke… |
| [`step`](step.md) | Advance paused debug execution one step. Parameters and examples: get_tool_guide('step'). |
| [`wait_for_break`](wait_for_break.md) | Wait until a running 1C debug session reaches a breakpoint or other suspend event. Parameters and examples: get_tool_guide('wait_for_break'). |

## Performance & Logs

> Performance measurements, the event log and the 1C technological log.

| Tool | Description |
|------|-------------|
| [`get_event_log`](get_event_log.md) | Investigate infobase activity and errors through its event log. Reads the LEGACY text format only (1Cv8.lgf + *.lgp); a SQLite .lgd log is refused. For a SER… |
| [`get_profiling_results`](get_profiling_results.md) | Inspect BSL performance measurements: summary, list, paged lines, callers of a method and comparison. |
| [`get_tech_log`](get_tech_log.md) | Analyze 1C JSON technological logs: problems first, then details and correlated chains; describe explains events and capture profiles. Absent events do not p… |
| [`manage_profiling_results`](manage_profiling_results.md) | Export BSL performance measurements or import native EDT measurements. Requires consent and a writable preset; name files as '<root>/<path>'. Never overwrite… |
| [`manage_tech_log`](manage_tech_log.md) | Preview and manage 1C JSON technological-log capture, or export CSV. Preview before start; start, stop and export require consent and refuse read-only mode.… |
| [`profiling`](profiling.md) | Measure execution time and coverage of BSL code in a debug session: start the measurement, run the code, then stop it. Parameters and examples: get_tool_guid… |

## Comparison

> Three-way configuration comparison: start one against two git revisions, expand a node, and read or author the merge-rules file. Nothing is ever merged.

| Tool | Description |
|------|-------------|
| [`compare_configurations`](compare_configurations.md) | Compare a project's working tree against two git revisions (three-way) and report which top objects differ. Read-only: never merges, never writes the project… |
| [`get_comparison_node`](get_comparison_node.md) | Expand one node of a comparison started by compare_configurations: three-way property table, form structure, module sections, support state and potential pro… |
| [`merge_rules`](merge_rules.md) | Read or author EDT's merge-rules file: the per-node decisions a configuration comparison saves and applies at its launch. Never merges anything; running the… |

## Git

> Raw git commands ('git', disabled by default), branches and the branch-to-infobase binding.

| Tool | Description |
|------|-------------|
| [`create_git_branch`](create_git_branch.md) | Start isolated work on a new Git branch for an EDT project. With checkout, returns a jobId when not finished within waitSeconds; poll get_job_status, do not… |
| [`git`](git.md) | Run a git command in a project's repository through the real git CLI, sent as a shell-style string. Only a whitelisted set of subcommands runs, and the write… *(not enabled by default)* |
| [`list_git_branches`](list_git_branches.md) | Inspect available Git branches and their EDT infobase bindings. Parameters and examples: get_tool_guide('list_git_branches'). |
| [`set_branch_infobase`](set_branch_infobase.md) | Associate an existing infobase with a Git branch of an EDT project. Parameters and examples: get_tool_guide('set_branch_infobase'). |
| [`switch_git_branch`](switch_git_branch.md) | Change the active version of an EDT project through Git branch checkout. Returns a jobId when not finished within waitSeconds; poll get_job_status, do not re… |
