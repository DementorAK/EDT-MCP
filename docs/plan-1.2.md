# Plan of version 1.2.0

What 1.2.0 changes, agreed before the work starts. The sources do not follow it yet. What goes away and why is described in
[Functionality removed from this fork](removed-functionality.md).

The server has 123 tools after the merge of the original project and gets **102**: 12 are deleted, 19 are merged into 9, one is renamed and one is new.

## Rules

- **Merge only the outer part** (name, parameters, description, guide) and leave the internal code alone where possible, so that
  merges from the original stay simple.
- **Do not mix reading and destructive actions** in one tool.
- **One division into sections** for the preferences and for `toolsets`. Today there are two different ones.
- **Old names are not kept as aliases.** Deprecated parameter aliases go only from the tools that are merged anyway.
- **Behaviour stays covered:** a merged tool keeps the tests of every tool it replaces.

## Tools by section

**Bold** marks a tool that is new, merged or renamed.

| Section | Count | Tools |
|---|---|---|
| Projects & Server | 18 | `list_projects`, `create_project`, `delete_project`, `set_extension_base_project`, **`import_project`**, `export_configuration_to_xml`, `build_external_objects`, `clean_project`, `revalidate_objects`, `resync_to_disk`, `get_job_status`, `cancel_job`, `get_server_status`, `get_tool_guide`, **`toolsets`**, `edt_dialog`, `get_mcp_history`, `get_bm_activity` |
| Errors & Checks | 4 | **`get_project_errors`**, `get_check_description`, `project_checks`, `apply_quick_fix` |
| Code | 15 | `list_modules`, `get_module_structure`, **`read_module_source`**, `write_module_source`, `move_methods`, `validate_query`, **`search_in_code`**, `go_to_definition`, `get_symbol_info`, `get_method_call_hierarchy`, `open_editor`, `get_content_assist`, `get_platform_documentation`, `get_markers`, **`set_markers`** |
| Metadata | 16 | `get_metadata_objects`, `get_metadata_details`, `get_configuration_properties`, **`get_subsystems`**, **`get_common_pictures`**, `find_references`, `create_metadata`, `modify_metadata`, `delete_metadata`, `rename_metadata_object`, **`clone_metadata`**, `sort_metadata`, `apply_metadata_changes`, `adopt_metadata_object`, `set_extension_object_mapping`, `business_process_route_map` |
| Forms, Templates & DCS | 6 | `get_form_layout_snapshot`, `get_form_screenshot`, `validate_form_model`, `get_template_screenshot`, `template_content`, `dcs` |
| Applications & Infobases | 14 | **`list_launch_configs`**, `create_launch_config`, `delete_launch_config`, `launch`, `terminate_launch`, `get_applications`, `standalone_server`, `create_infobase`, `delete_infobase`, `update_database`, `infobase_sessions`, `infobase_extensions`, `set_infobase_credentials`, `export_configuration_to_file` |
| Testing & Debugging | 15 | `get_client_ui`, `client_ui_action`, `get_client_screenshot`, `set_breakpoint`, `set_error_breakpoint`, `remove_breakpoint`, `list_breakpoints`, `debug_status`, `wait_for_break`, `debug_pause`, `step`, `resume`, `get_variables`, `set_variable`, `evaluate_expression` |
| Performance & Logs | 6 | **`profiling`**, `get_profiling_results`, `manage_profiling_results`, `get_event_log`, `get_tech_log`, `manage_tech_log` |
| Comparison | 3 | `compare_configurations`, `get_comparison_node`, `merge_rules` |
| Git | 5 | `git`, `list_git_branches`, `switch_git_branch`, `create_git_branch`, `set_branch_infobase` |

`git` and `get_form_screenshot` stay disabled by default.

`move_methods` came with that merge: it moves exported methods between common modules and updates their callers.

## Merged, renamed and new tools

| Tool | Replaces | What to keep in mind |
|---|---|---|
| `import_project` | `import_configuration_from_xml`, `import_project_from_file`, `import_existing_project` | The kind of import follows from the path. The version of a new project and the platform that converts a file stay two separate parameters |
| `toolsets` | `list_toolsets`, `enable_toolset` | |
| `get_project_errors` | `get_problem_summary` | Gets grouping with counts |
| `read_module_source` | `read_method_source` | Reads a module, a range of lines or named methods |
| `search_in_code` | `search_in_dcs` | Gets a choice of where to search: modules or data composition schemas |
| `get_subsystems` | `list_subsystems`, `get_subsystem_content` | |
| `get_common_pictures` | `list_common_pictures`, `export_common_picture` | |
| `clone_metadata` | `clone_metadata_object`, `clone_metadata_set` | Takes a list of objects. One object: a new name, and carrying over its subsystems and roles. A set: only into another project, with a change of prefix |
| `profiling` | `start_profiling`, `stop_profiling` | |
| `list_launch_configs` | `list_configurations` | Renamed only: the old name reads as a list of 1C configurations |
| `set_markers` | nothing, it is new | Sets and removes a bookmark with a text on a line of a module |

The guides of `create_metadata` and `modify_metadata` get a hint to call `validate_form_model` after changing a form. Mentions
of YAXUnit leave all guides.

## EDT interface

- The Navigator returns to its standard look: no tags, groups, extra buttons or pictures gallery.
- The status bar control with its menu, the MCP request history view and the confirmation dialog of destructive operations stay.

## Preferences

| Tab | Change |
|---|---|
| General | Navigator settings are removed. The rest is grouped: **Connection** (HTTP, port, autostart, remote access, token, stdio, copying the configuration), **Safety** (destructive operations, confirmation wait, Allowed roots, UI navigation), **Updates**, **Advanced** (plain text mode, folder of check descriptions) |
| Tools | Shows the ten sections above. Workmate controls are removed. Presets: see below |
| History, Skills | No change |
| Privacy | Removed |

| Preset | Content |
|---|---|
| All Tools | Everything, including what is disabled by default |
| Standard | Everything except what is disabled by default. Replaces **Development**, which turned the debugger and profiling off |
| Read Only | Reading metadata and code without changes. Replaces **Analysis Only** and **Code Review** |
| Custom | The user's own choice |

Settings saved by earlier versions must survive the update: a disabled tool stays disabled under its new name, and a saved
preset becomes the one that replaces it.

## Skills

The seven skills of the plugin stay. They get the new tool names, without YAXUnit and semantic search. `edt-work-through-tools`
describes the whole loop: change, check for errors, update the infobase, check in the client, read the logs.

## Documents

`README.md`, `docs/tool-management.md`, `docs/tool-overviews.md` and `docs/tools/` change **together with the code**, not in
advance: the tool pages are generated from a running server, and the build checks them against the sources.

## Tests

- **Remove** the tests of the removed functionality, `tests/semantic-bench/`, `tests/tool-choice/`, the LanguageTool run and the
  build of the semantic search components.
- **Combine** the tests of merged tools, keeping every check of behaviour.
- **Keep** the rest: unit and e2e tests of the other tools, architecture checks, protocol conformance and both EDT versions. They
  protect the fork when it merges the original.
- `tests/tests` stays as the test extension, without its YAXUnit test modules.

## Order of work

1. This documentation.
2. Merge of the latest changes of the original project.
3. Removal, merging of tools, preferences, skills, documents and tests.
4. Testing and fixes.
5. Pull request, release, and a check of the update from EDT itself.
