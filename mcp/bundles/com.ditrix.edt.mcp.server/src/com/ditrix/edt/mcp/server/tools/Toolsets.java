/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


/**
 * Static catalogue that groups every built-in tool into a named <em>toolset</em>,
 * the unit of progressive tool disclosure (dynamic toolsets).
 * <p>
 * When progressive disclosure is on,
 * {@code tools/list} exposes only the {@link #ALWAYS_VISIBLE} toolset plus whatever toolsets
 * were enabled at runtime ({@link ToolsetState}); when off (the default), the full
 * tool list is exposed exactly as before. The {@code toolsets}
 * tool lives in {@link #ALWAYS_VISIBLE}, so it is always
 * reachable to drive disclosure.
 * <p>
 * This is the single source of truth for tool grouping. {@code ToolsetsTest}
 * ratchets it: every registered tool must be EXPLICITLY assigned here (a new or
 * renamed tool fails the build until categorized), and every assigned name must be
 * a real registered tool.
 */
public final class Toolsets
{
    /** Projects in the workspace, import and export, background jobs, server state, guides, toolsets and EDT dialogs. */
    public static final String PROJECTS = "projects"; //$NON-NLS-1$
    /** Configuration problems, the checks that report them and their quick fixes. */
    public static final String ERRORS = "errors"; //$NON-NLS-1$
    /** BSL modules: structure, reading, writing, search, navigation, call hierarchy, queries, documentation and markers. */
    public static final String CODE = "code"; //$NON-NLS-1$
    /** Metadata objects: discovery, properties, subsystems, pictures, references, creating, changing, deleting, renaming, cloning and adopting. */
    public static final String METADATA = "metadata"; //$NON-NLS-1$
    /** Form layout and pictures, form validation, templates and data composition schemas. */
    public static final String FORMS = "forms"; //$NON-NLS-1$
    /** Launch configurations, running applications, infobases, their update, sessions and extensions. */
    public static final String APPLICATIONS = "applications"; //$NON-NLS-1$
    /** Working in a running test client, screenshots, breakpoints, stepping, variables and expression evaluation. */
    public static final String DEBUG = "debug"; //$NON-NLS-1$
    /** Performance measurements, the event log and the 1C technological log. */
    public static final String PERFORMANCE = "performance"; //$NON-NLS-1$
    /** Three-way configuration comparison: start one against two git revisions, expand a node, and read or author the merge-rules file. Nothing is ever merged. */
    public static final String COMPARISON = "comparison"; //$NON-NLS-1$
    /** Raw git commands ('git', disabled by default), branches and the branch-to-infobase binding. */
    public static final String GIT = "git"; //$NON-NLS-1$

    /** The section that progressive disclosure never hides: it holds {@code toolsets}, which reveals the others. */
    public static final String ALWAYS_VISIBLE = PROJECTS;

    /** A toolset: a stable id plus a human-readable title and description. */
    public static final class Toolset
    {
        private final String id;
        private final String title;
        private final String description;

        Toolset(String id, String title, String description)
        {
            this.id = id;
            this.title = title;
            this.description = description;
        }

        public String getId()
        {
            return id;
        }

        public String getTitle()
        {
            return title;
        }

        public String getDescription()
        {
            return description;
        }
    }

    /** Toolset id -> metadata, in display order (the always visible one first). */
    private static final Map<String, Toolset> TOOLSETS = new LinkedHashMap<>();

    /** Tool name -> toolset id (explicit; no implicit defaulting for the ratchet). */
    private static final Map<String, String> TOOL_TO_TOOLSET = new LinkedHashMap<>();

    static
    {
        define(PROJECTS, "Projects & Server",
            "Projects in the workspace, import and export, background jobs, server state, guides, "
                + "toolsets and EDT dialogs.");
        define(ERRORS, "Errors & Checks",
            "Configuration problems, the checks that report them and their quick fixes.");
        define(CODE, "Code",
            "BSL modules: structure, reading, writing, search, navigation, call hierarchy, queries, "
                + "documentation and markers.");
        define(METADATA, "Metadata",
            "Metadata objects: discovery, properties, subsystems, pictures, references, creating, "
                + "changing, deleting, renaming, cloning and adopting.");
        define(FORMS, "Forms, Templates & DCS",
            "Form layout and pictures, form validation, templates and data composition schemas.");
        define(APPLICATIONS, "Applications & Infobases",
            "Launch configurations, running applications, infobases, their update, sessions and "
                + "extensions.");
        define(DEBUG, "Testing & Debugging",
            "Working in a running test client, screenshots, breakpoints, stepping, variables and "
                + "expression evaluation.");
        define(PERFORMANCE, "Performance & Logs",
            "Performance measurements, the event log and the 1C technological log.");
        define(COMPARISON, "Comparison",
            "Three-way configuration comparison: start one against two git revisions, expand a node, "
                + "and read or author the merge-rules file. Nothing is ever merged.");
        define(GIT, "Git",
            "Raw git commands ('git', disabled by default), branches and the branch-to-infobase "
                + "binding.");

        assign(PROJECTS,
            "list_projects", "create_project", "delete_project", "set_extension_base_project",
            "import_project", "export_configuration_to_xml", "build_external_objects", "clean_project",
            "revalidate_objects", "resync_to_disk", "get_job_status", "cancel_job", "get_server_status",
            "get_tool_guide", "toolsets", "edt_dialog", "get_mcp_history", "get_bm_activity");
        assign(ERRORS,
            "get_project_errors", "get_check_description", "project_checks", "apply_quick_fix");
        assign(CODE,
            "list_modules", "get_module_structure", "read_module_source", "write_module_source",
            "move_methods", "validate_query", "search_in_code", "go_to_definition", "get_symbol_info",
            "get_method_call_hierarchy", "open_editor", "get_content_assist", "get_platform_documentation",
            "get_markers", "set_markers");
        assign(METADATA,
            "get_metadata_objects", "get_metadata_details", "get_configuration_properties",
            "get_subsystems", "get_common_pictures", "find_references", "create_metadata",
            "modify_metadata", "delete_metadata", "rename_metadata_object", "clone_metadata",
            "sort_metadata", "apply_metadata_changes", "adopt_metadata_object",
            "set_extension_object_mapping", "business_process_route_map");
        assign(FORMS,
            "get_form_layout_snapshot", "get_form_screenshot", "validate_form_model",
            "get_template_screenshot", "template_content", "dcs");
        assign(APPLICATIONS,
            "list_launch_configs", "create_launch_config", "delete_launch_config", "launch",
            "terminate_launch", "get_applications", "standalone_server", "create_infobase",
            "delete_infobase", "update_database", "infobase_sessions", "infobase_extensions",
            "set_infobase_credentials", "export_configuration_to_file");
        assign(DEBUG,
            "get_client_ui", "client_ui_action", "get_client_screenshot", "set_breakpoint",
            "set_error_breakpoint", "remove_breakpoint", "list_breakpoints", "debug_status",
            "wait_for_break", "debug_pause", "step", "resume", "get_variables", "set_variable",
            "evaluate_expression");
        assign(PERFORMANCE,
            "profiling", "get_profiling_results", "manage_profiling_results", "get_event_log",
            "get_tech_log", "manage_tech_log");
        assign(COMPARISON,
            "compare_configurations", "get_comparison_node", "merge_rules");
        assign(GIT,
            "git", "list_git_branches", "switch_git_branch", "create_git_branch", "set_branch_infobase");
    }

    private Toolsets()
    {
        // Utility class
    }

    private static void define(String id, String title, String description)
    {
        TOOLSETS.put(id, new Toolset(id, title, description));
    }

    private static void assign(String toolsetId, String... toolNames)
    {
        for (String name : toolNames)
        {
            TOOL_TO_TOOLSET.put(name, toolsetId);
        }
    }

    /**
     * The toolset id a tool belongs to, or {@link #ALWAYS_VISIBLE} when the tool is not
     * explicitly mapped (so an as-yet-uncategorized tool is never hidden at
     * runtime — the build-time ratchet is what forces explicit categorization).
     *
     * @param toolName the tool name
     * @return the toolset id (never {@code null})
     */
    public static String toolsetOf(String toolName)
    {
        return TOOL_TO_TOOLSET.getOrDefault(toolName, ALWAYS_VISIBLE);
    }

    /**
     * Whether the tool is EXPLICITLY assigned to a toolset (used by the ratchet to
     * forbid silent defaulting of a new/renamed tool).
     *
     * @param toolName the tool name
     * @return {@code true} if explicitly mapped
     */
    public static boolean isExplicitlyMapped(String toolName)
    {
        return TOOL_TO_TOOLSET.containsKey(toolName);
    }

    /**
     * All defined toolsets in display order (the always visible one first).
     *
     * @return the toolsets, unmodifiable
     */
    public static Collection<Toolset> all()
    {
        return Collections.unmodifiableCollection(TOOLSETS.values());
    }

    /**
     * Looks up a toolset by id.
     *
     * @param id the toolset id
     * @return the toolset, or {@code null} if no such id
     */
    public static Toolset get(String id)
    {
        return id == null ? null : TOOLSETS.get(id);
    }

    /**
     * Whether a toolset id is defined.
     *
     * @param id the toolset id
     * @return {@code true} if defined
     */
    public static boolean exists(String id)
    {
        return id != null && TOOLSETS.containsKey(id);
    }

    /**
     * The tool names assigned to a toolset, in catalogue order.
     *
     * @param toolsetId the toolset id
     * @return the tool names (possibly empty), unmodifiable
     */
    public static List<String> toolNamesOf(String toolsetId)
    {
        List<String> names = new ArrayList<>();
        for (Map.Entry<String, String> entry : TOOL_TO_TOOLSET.entrySet())
        {
            if (entry.getValue().equals(toolsetId))
            {
                names.add(entry.getKey());
            }
        }
        return Collections.unmodifiableList(names);
    }

    /**
     * Env override for {@link #isProgressiveDisclosureEnabled()}: when set (non-blank)
     * it wins over the preference, so a headless/CI run can turn disclosure on/off
     * without touching the workspace preferences (mirrors {@code EDT_MCP_AUTO_START}).
     */
    static final String ENV_PROGRESSIVE_DISCLOSURE = "EDT_MCP_PROGRESSIVE_DISCLOSURE"; //$NON-NLS-1$

    /**
     * Whether {@link #ENV_PROGRESSIVE_DISCLOSURE} is set, so it wins over the stored preference.
     *
     * @return {@code true} if the environment variable decides disclosure for this session
     */
    public static boolean hasProgressiveDisclosureOverride()
    {
        String env = System.getenv(ENV_PROGRESSIVE_DISCLOSURE);
        return env != null && !env.isBlank();
    }

    /**
     * Whether progressive tool disclosure is enabled. The {@link #ENV_PROGRESSIVE_DISCLOSURE}
     * environment variable wins when set. Otherwise consult the live registry policy.
     *
     * @return {@code true} if progressive disclosure is on
     */
    public static boolean isProgressiveDisclosureEnabled()
    {
        if (hasProgressiveDisclosureOverride())
        {
            String v = System.getenv(ENV_PROGRESSIVE_DISCLOSURE).trim();
            return "true".equalsIgnoreCase(v) || "1".equals(v) || "yes".equalsIgnoreCase(v); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
        return McpToolRegistry.getInstance().policy().storedProgressiveDisclosure();
    }
}
