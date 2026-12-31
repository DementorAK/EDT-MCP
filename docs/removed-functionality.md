# Functionality removed from this fork

This page has two uses:

1. It says what the fork removes from the original project, and why.
2. It is the checklist for every merge from the original: which of its changes to take and which to leave out.

Everything listed here was **removed in 1.2**. When the fork decides to remove something else, add it here in the same pull request.

Tools that are merged or renamed, not removed, are listed in [Merged and renamed tools](#merged-and-renamed-tools). The full set
of tools after the change is in the [plan of 1.2](plan-1.2.md).

## The rule

The fork keeps what helps an AI agent change a configuration, open an infobase, work in it and check the result, with only
the 1C:Enterprise platform and 1C:EDT installed ([why](fork.md#why-it-exists)). It removes:

- connectors to other products;
- additions to the EDT interface that serve a person browsing the Navigator, not the agent;
- parts that are neither self-contained nor needed by the MCP server;
- tools whose answer another tool already gives.

## What is removed

| # | Functionality | MCP tools | Status |
|---|---|---|---|
| 1 | 1C:Workmate connector | `ask_workmate`, the forwarded Workmate tools | removed |
| 2 | YAXUnit connector | `run_yaxunit_tests` | removed |
| 3 | Semantic search | `semantic_search`, `semantic_index` | removed |
| 4 | Metadata tags | `get_tags`, `get_objects_by_tags` | removed |
| 5 | Metadata groups in the Navigator | none | removed |
| 6 | Other Navigator additions | none | removed |
| 7 | Privacy (PII redaction) | none; it changes the answers of other tools | removed |
| 8 | Translation (LanguageTool) | `generate_translation_strings`, `translate_configuration`, `get_translation_project_info` | removed |
| 9 | Duplicating tools | `get_edt_version`, `validate_xdto_package`, `get_outgoing_structures` | removed |
| 10 | Guided workflows | none; one prompt and two resource templates, off by default | removed |
| 11 | Agent packs and development aids | none | removed |

In the paths below, `SRC` is `mcp/bundles/com.ditrix.edt.mcp.server/src/com/ditrix/edt/mcp/server`. "Shared code" names the
files that stay and lose only the part that belongs to the removed item.

### 1. 1C:Workmate connector

**What it is.** Questions to the 1C:Workmate assistant (`ask_workmate`), direct calls of its tools, and the OSGi service
through which Workmate calls this server.

**Why it goes.** It needs another product and sends questions to a cloud service.

- **Own code:** `SRC/**/*Workmate*`, `SRC/bridge/`, the `workmate` tool group and toolset, preference `mcpWorkmateTools`.
- **Own documents:** `docs/workmate-bridge.md`, `docs/workmate-tools.md`.
- **Shared code:** `StartupOrchestrator`, `Activator`, `McpToolRegistry`, `Toolsets`, `ToolGroup`, `ToolSettingsService`, `ToolsTab`,
  `McpCatalog`, `ToolInvocation`, `ForwardedToolNames`, `DestructiveConsentGate`, `BackgroundJobs`.

### 2. YAXUnit connector

**What it is.** Running unit tests of the YAXUnit extension and reading their report.

**Why it goes.** It needs an extension in the infobase. The fork checks a configuration through the platform's own test client.

- **Own code:** `SRC/tools/launch/*Yaxunit*`, `SRC/utils/Yaxunit*`, `SRC/utils/JUnit*`, the `run_yaxunit_tests` guide.
- **Own documents:** the developer skill `.claude/skills/edt-mcp-yaxunit/`.
- **Shared code:** `BackgroundJobs`, `ToolGroup`, `ToolPreset`, `Toolsets`, `HostToolCapabilities`, and the texts of other tools that
  name `run_yaxunit_tests` as the next step.
- **Stays:** the launch code that YAXUnit shares with `launch` and `update_database` (`Launch*`, `OwnedLaunches`,
  `InfobaseAuthDialogSuppressor`), and the `tests/tests` extension project without its
  YAXUnit test modules: other e2e tests check the work with extensions on it.

### 3. Semantic search

**What it is.** Finding BSL methods by meaning: a keyword index, an embedding engine downloaded separately, a search view, a status
indicator and a preference page.

**Why it goes.** It is an optional add-on, not a self-contained part of the MCP server, and its engine and models come from
the original project's releases. `search_in_code` and `get_symbol_info` stay.

- **Own code:** the bundles, feature and tests `com.ditrix.edt.mcp.server.semantic*`, `native/embed-sidecar/`,
  `tools/semantic-model/`, `tools/semantic-sidecar/`, `SRC/CoreSemanticHost.java`, `SRC/tools/semantic/`,
  `SRC/tools/impl/Semantic*`, `SRC/utils/SemanticJobs.java`.
- **Own documents and tests:** `docs/semantic-*.md`, `img/semantic-*.png`, `tests/semantic-bench/`,
  `tests/fixtures/semantic-search/`.
- **Build:** `.github/workflows/sidecar.yml`, `source/VerifySemanticRepository.java`, the `semantic` shard in
  `e2e-tests.yml`, the `semantic.coreOnly` switch. With it goes the need for two repositories (core and full): one is enough.
- **Shared code:** `Activator`, `EdtAccess`, `GetJobStatusTool`, `CancelJobTool`, `CodeToolCatalogue`, the main feature and the
  main bundle's `MANIFEST.MF`, which both name the `semantic.api` bundle.

### 4. Metadata tags

**What it is.** User tags on metadata objects: a Navigator menu, labels, a filter view, hot keys Ctrl+Alt+1–0, and two tools.

**Why it goes.** It is a convenience for a person in the Navigator. The agent finds objects through metadata and subsystems.

- **Own code:** `SRC/tags/`, `SRC/tools/impl/GetTagsTool.java`, `SRC/tools/impl/GetObjectsByTagsTool.java`, the `tags` tool group and
  toolset, preferences `tags.*`.
- **Own documents:** `docs/features/metadata-tags.md`, `img/tags-*.png`, `img/TagList.png`.
- **Shared code:** `plugin.xml`, `plugin*.properties`, `StartupOrchestrator`, `GeneralTab`, `PreferenceConstants`,
  the tag and group rules in `tools/arch-check`.
- **User data:** `.settings/metadata-tags.yaml` files already saved in projects are left as they are; the fork will neither read nor
  delete them.

### 5. Metadata groups in the Navigator

**What it is.** The user's own folders inside Navigator collections. They have no MCP tools.

**Why it goes.** For the same reason as tags.

- **Own code:** `SRC/groups/`.
- **Own documents:** `docs/features/metadata-groups.md`, `img/groups-*.png`.
- **Shared code:** `plugin.xml`, `plugin*.properties`, `StartupOrchestrator`, `Activator`.
- **User data:** `.settings/groups.yaml` files already saved in projects are left as they are.

### 6. Other Navigator additions

**What it is.** The Expand All, Expand Below and Collapse All buttons, the hiding of EDT's own Collapse All button, and the common
pictures gallery opened from the Navigator menu. After the removal the Navigator looks as EDT ships it.

**Why it goes.** It serves only a person in the Navigator.

- **Own code:** `SRC/handlers/`, `SRC/pictures/`, `SRC/ui/NavigatorToolbarCustomizer.java`. After items 4 and 5 nothing uses
  `SRC/navigator/`, `SRC/refactoring/`, `SRC/utils/EObjectFqnNavigator.java` and `SRC/utils/yaml/AbstractProjectYamlStore.java` either.
- **Own documents:** `img/navigator-toolbar-buttons.png`.
- **Stays:** the tool `get_common_pictures` (see [Merged and renamed tools](#merged-and-renamed-tools)), the status bar control, the call history view, and
  `SpreadsheetRenameRepair`, which is registered next to the tag and group contributors in `plugin.xml`.

### 7. Privacy (PII redaction)

**What it is.** The Privacy preferences tab and the replacement of personal data in tool answers by rules. It is off by
default.

**Why it goes.** Replacing data on the fly breaks testing: the agent creates counterparty A and reads back a mask it does not
recognize. Rules by hand cannot be kept up for many infobases and catalogs of thousands of items. Version 1.4 solves
the task in another way, by anonymizing a connected infobase once: see [Protection of infobase data](anonymization.md). **Until the user turns that protection on, tools that read an infobase return its data as it is**, and
this must be stated in the release notes, `docs/security.md` and `docs/threat-model.md`.

- **Own code:** `SRC/utils/privacy/`, `SRC/dispatch/PiiRedactor.java`, `SRC/settings/Pii*`, `SRC/preferences/Pii*`,
  `SRC/preferences/PrivacyTab.java`, preferences `mcpPii*`, environment switch `EDT_MCP_PII_REDACTION`.
- **Shared code:** `ToolInvocation`, `IMcpTool` (`returnsInfobaseData`) and the tools that override it, `GetClientScreenshotTool`,
  `ClientUiAnswers`, `PreferenceInitializer`, `McpServerPreferencePage`.
- **Stays:** hiding of passwords and tokens (`GitRedaction`, secure storage, credentials in logs), and `RegexBudget`,
  which the search tools use. These are security, not the Privacy section.

### 8. Translation (LanguageTool)

**What it is.** Collecting translatable strings and regenerating the translated parts of a configuration through LanguageTool.

**Why it goes.** It is a connector to a separate plugin that EDT does not ship. LanguageTool itself stays available to the
developer in EDT, and `modify_metadata` still sets synonyms and titles in every language of the configuration.

- **Own code:** `GenerateTranslationStringsTool`, `TranslateConfigurationTool` and `GetTranslationProjectInfoTool` in
  `SRC/tools/impl/`, `SRC/utils/LanguageToolJobs.java`, the `translation` tool group and toolset.
- **Build:** `.github/workflows/e2e-2027.1-languagetool.yml` and the LanguageTool part of `e2e-tests.yml`.
- **Shared code:** `Activator`, `EdtServices`, `ToolGroup`, `Toolsets`, `HostToolCapabilities`, `MetadataToolCatalogue`, `Refusals`.
- **Stays:** `CliReflectionErrors`, which the XML export and import tools use.

### 9. Duplicating tools

| Tool | What gives the same |
|---|---|
| `get_edt_version` | `get_server_status` |
| `validate_xdto_package` | `get_project_errors` |
| `get_outgoing_structures` | reading the method, `get_method_call_hierarchy` |

- **Own code:** the three classes in `SRC/tools/impl/`, their guides and tests.
- **Shared code:** `ToolGroup`, `Toolsets`, `HostToolCapabilities`, `ToolSettingsService`, the tool catalogues in
  `SRC/tools/registry/`, `ProblemObjectScope`, `ProjectProblems`.
- **Stays:** `EdtVersion`, reading and writing XDTO packages through `get_metadata_details`, `create_metadata`, `modify_metadata` and
  `delete_metadata`, and `SRC/tools/hierarchy/`.

### 10. Guided workflows

**What it is.** One prompt and two resource templates, available only with `EDT_MCP_GUIDED_WORKFLOWS=true`.

**Why it goes.** It is a hidden trial mode that repeats `get_project_errors` and the tool guides.

- **Own code:** `SRC/dispatch/GuidedWorkflows.java`, its unit and e2e tests.
- **Own documents:** `docs/guided-workflows.md`.
- **Shared code:** `McpProtocolHandler`, `McpRequestRouter`, `InitializeResult`, `e2e-tests.yml`.

### 11. Agent packs and development aids

**What it is.** The `agent/` skills and the `rules/` templates to copy into a 1C project; the developer skill
`edt-mcp-autopilot`; the benchmark `tests/tool-choice/`.

**Why it goes.** The server itself serves its skills to every client, and a copy in a project goes out of date. The BSL coding
style and the rules for the Standard Subsystems Library from `rules/` go too: nothing in the fork replaces them. Autopilot spends
millions of tokens on one task. The benchmark measured one past change of tool descriptions.

- **Own files:** `agent/`, `rules/`, `.claude/skills/edt-mcp-autopilot/`, `tests/tool-choice/`, `docs/autopilot.md`,
  `docs/validate_agent_skills.py`.
- **Shared files:** `README.md`, `CLAUDE.md`, `docs/features.md`, `.claude/hooks/edt-skill-router.js`, the skills
  `edt-mcp-ready-to-deploy` and `edt-mcp-tool-descriptions`, `build.yml`.
- **Stays:** the seven skills in the plugin, the other developer skills, `tests/blind-run/`, `proxy/`.

## Merged and renamed tools

These functions stay. A change of the original in the old tool belongs in the new one.

| Tools of the original | Tool of the fork |
|---|---|
| `import_configuration_from_xml`, `import_project_from_file`, `import_existing_project` | `import_project` |
| `list_toolsets`, `enable_toolset` | `toolsets` |
| `get_problem_summary`, `get_project_errors` | `get_project_errors` |
| `read_method_source`, `read_module_source` | `read_module_source` |
| `search_in_dcs`, `search_in_code` | `search_in_code` |
| `list_subsystems`, `get_subsystem_content` | `get_subsystems` |
| `list_common_pictures`, `export_common_picture` | `get_common_pictures` |
| `start_profiling`, `stop_profiling` | `profiling` |
| `clone_metadata_object`, `clone_metadata_set` | `clone_metadata` |
| `list_configurations` | `list_launch_configs` |

## Merging from the original

Decide by what a change is for, not by the file it is in:

| The change in the original | Decision |
|---|---|
| Only in the own code or documents of a removed item | Leave it out |
| In shared code, for a removed item only | Leave out that part |
| In shared code, useful without the removed item | Take it, and drop calls into removed code |
| In a tool that the fork merged or renamed | Take it, and apply it to the fork's tool |
| A fix found in a removed item, in a helper that stays | Take it with its test |
| A new connector or a new Navigator addition | Do not take it silently: apply [the rule](#the-rule), ask the maintainer, record the answer here |
| Everything else | Take it |

After 1.2 the merge itself helps only in part:

- **A removed file that the original changed** is reported as a conflict (`deleted by us`). Resolve it with `git rm`.
- **A new file in a removed area** arrives **without any conflict**. Only the check below finds it.
- **A new call into removed code** from a shared file also merges silently and shows up as a compile error.

Run the check after resolving conflicts and before committing the merge. It must print only the headings:

```bash
SRC=mcp/bundles/com.ditrix.edt.mcp.server/src/com/ditrix/edt/mcp/server
TST=mcp/tests/com.ditrix.edt.mcp.server.tests/src/com/ditrix/edt/mcp/server
left() { echo "== $1"; shift; git ls-files -- "$@"; }

left "1 Workmate"   ':(icase)*workmate*' "$SRC/bridge" "$TST/bridge"
left "2 YAXUnit"    ':(icase)*yaxunit*' "$SRC/utils/JUnit*"
left "3 Semantic"   ':(icase)*semantic*' native/embed-sidecar .github/workflows/sidecar.yml
left "4 Tags"       "$SRC/tags" "$TST/tags" '*GetTags*' '*GetObjectsByTags*' '*get_tags*' '*get_objects_by_tags*' \
                    '*metadata-tags*' 'img/tags-*' img/TagList.png
left "5 Groups"     "$SRC/groups" "$TST/groups" '*metadata-groups*' 'img/groups-*'
left "6 Navigator"  "$SRC/handlers" "$SRC/pictures" "$TST/pictures" "$SRC/navigator" "$TST/navigator" "$SRC/refactoring" \
                    "$SRC/ui/NavigatorToolbarCustomizer.java" img/navigator-toolbar-buttons.png
left "7 Privacy"    "$SRC/utils/privacy" "$TST/utils/privacy" '*/Pii*' '*PrivacyTab*' '*test_pii_*'
left "8 Translation" '*TranslationStrings*' '*TranslateConfiguration*' '*TranslationProjectInfo*' ':(icase)*languagetool*' \
                    '*translation_strings*' '*translate_configuration*' '*translation_project_info*'
left "9 Duplicates" '*GetEdtVersion*' '*get_edt_version*' '*ValidateXdtoPackage*' '*validate_xdto_package*' \
                    '*GetOutgoingStructures*' '*get_outgoing_structures*'
left "10 Guided"    '*GuidedWorkflows*' '*guided-workflows*' '*guided_workflows*'
left "11 Packs"     agent rules .claude/skills/edt-mcp-autopilot tests/tool-choice docs/autopilot.md docs/validate_agent_skills.py
```

Then look for what remains in shared files:

```bash
git grep -niE 'workmate|yaxunit|semantic_(search|index)|get_tags|get_objects_by_tags|\bpii|languagetool|guided.?workflow' -- mcp docs .github
git grep -nwE 'get_edt_version|validate_xdto_package|get_outgoing_structures|import_configuration_from_xml|import_project_from_file|import_existing_project|list_toolsets|enable_toolset|get_problem_summary|read_method_source|search_in_dcs|list_subsystems|get_subsystem_content|list_common_pictures|export_common_picture|start_profiling|stop_profiling|clone_metadata_object|clone_metadata_set|list_configurations' -- mcp docs .github
```

This page, the [plan of 1.2](plan-1.2.md), [About this fork](fork.md) and tests that check the absence of a removed tool may match. Everything else needs a
look.

In the description of the update pull request, list the original's commits that were left out in full or in part, with
the number of the item above.
