// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry

package com.ditrix.edt.mcp.server.preferences;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Carries tool settings saved before version 1.2.0 of the fork over to its merged and renamed tools and to its
 * presets. Everything here is frozen history: it describes what earlier versions stored, never the live catalogue.
 */
final class LegacyToolSettings
{
    static final String ANALYSIS_ONLY = "analysis-only"; //$NON-NLS-1$
    static final String CODE_REVIEW = "code-review"; //$NON-NLS-1$
    static final String DEVELOPMENT = "development"; //$NON-NLS-1$

    /** A tool that replaces others, and whether one disabled predecessor is enough to disable it. */
    record Replacement(String tool, boolean anyDisabled, List<String> predecessors) { }

    /**
     * A tool that changes something stays disabled when any predecessor was: the user refused that action. A tool
     * that only reads is disabled when all its predecessors were, so a reading function never gets lost.
     */
    static final List<Replacement> REPLACEMENTS = List.of(
        new Replacement("import_project", true, List.of("import_configuration_from_xml",
            "import_project_from_file", "import_existing_project")),
        new Replacement("clone_metadata", true, List.of("clone_metadata_object", "clone_metadata_set")),
        new Replacement("profiling", true, List.of("start_profiling", "stop_profiling")),
        new Replacement("toolsets", false, List.of("list_toolsets", "enable_toolset")),
        new Replacement("get_project_errors", false, List.of("get_problem_summary", "get_project_errors")),
        new Replacement("read_module_source", false, List.of("read_method_source", "read_module_source")),
        new Replacement("search_in_code", false, List.of("search_in_dcs", "search_in_code")),
        new Replacement("get_subsystems", false, List.of("list_subsystems", "get_subsystem_content")),
        new Replacement("get_common_pictures", false, List.of("list_common_pictures", "export_common_picture")),
        new Replacement("list_launch_configs", false, List.of("list_configurations")));

    /** What each removed preset disabled in the last version that had it. */
    static final Map<String, Set<String>> PRESET_DISABLED = Map.of(
        ANALYSIS_ONLY, Set.of(
            "adopt_metadata_object", "apply_metadata_changes", "apply_quick_fix", "ask_workmate",
            "build_external_objects", "business_process_route_map", "cancel_job", "clean_project",
            "client_ui_action", "clone_metadata_object", "clone_metadata_set", "create_git_branch",
            "create_infobase", "create_launch_config", "create_metadata", "create_project", "dcs",
            "debug_pause", "debug_status", "delete_infobase", "delete_launch_config", "delete_metadata",
            "delete_project", "edt_dialog", "evaluate_expression", "export_configuration_to_file",
            "export_configuration_to_xml", "generate_translation_strings", "get_applications",
            "get_client_screenshot", "get_client_ui", "get_form_layout_snapshot", "get_form_screenshot",
            "get_job_status", "get_method_call_hierarchy", "get_module_structure", "get_outgoing_structures",
            "get_profiling_results", "get_symbol_info", "get_template_screenshot",
            "get_translation_project_info", "get_variables", "git", "go_to_definition",
            "import_configuration_from_xml", "import_existing_project", "import_project_from_file",
            "infobase_extensions", "infobase_sessions", "launch", "list_breakpoints", "list_configurations",
            "list_modules", "manage_profiling_results", "manage_tech_log", "merge_rules", "modify_metadata",
            "move_methods", "open_editor", "project_checks", "read_method_source", "read_module_source",
            "remove_breakpoint", "rename_metadata_object", "resume", "resync_to_disk", "run_yaxunit_tests",
            "search_in_code", "semantic_index", "semantic_search", "set_branch_infobase", "set_breakpoint",
            "set_error_breakpoint", "set_extension_base_project", "set_extension_object_mapping",
            "set_infobase_credentials", "set_variable", "sort_metadata", "standalone_server",
            "start_profiling", "step", "stop_profiling", "switch_git_branch", "template_content",
            "terminate_launch", "translate_configuration", "update_database", "validate_form_model",
            "validate_query", "wait_for_break", "write_module_source"),
        CODE_REVIEW, Set.of(
            "adopt_metadata_object", "apply_metadata_changes", "apply_quick_fix", "ask_workmate",
            "build_external_objects", "business_process_route_map", "cancel_job", "clean_project",
            "client_ui_action", "clone_metadata_object", "clone_metadata_set", "create_git_branch",
            "create_infobase", "create_launch_config", "create_metadata", "create_project", "dcs",
            "debug_pause", "debug_status", "delete_infobase", "delete_launch_config", "delete_metadata",
            "delete_project", "edt_dialog", "evaluate_expression", "export_configuration_to_file",
            "export_configuration_to_xml", "generate_translation_strings", "get_applications",
            "get_client_screenshot", "get_client_ui", "get_form_screenshot", "get_job_status",
            "get_profiling_results", "get_translation_project_info", "get_variables", "git",
            "import_configuration_from_xml", "import_existing_project", "import_project_from_file",
            "infobase_extensions", "infobase_sessions", "launch", "list_breakpoints", "list_configurations",
            "manage_profiling_results", "manage_tech_log", "merge_rules", "modify_metadata", "move_methods",
            "project_checks", "remove_breakpoint", "rename_metadata_object", "resume", "resync_to_disk",
            "run_yaxunit_tests", "semantic_index", "set_branch_infobase", "set_breakpoint",
            "set_error_breakpoint", "set_extension_base_project", "set_extension_object_mapping",
            "set_infobase_credentials", "set_variable", "sort_metadata", "standalone_server",
            "start_profiling", "step", "stop_profiling", "switch_git_branch", "template_content",
            "terminate_launch", "translate_configuration", "update_database", "wait_for_break",
            "write_module_source"),
        DEVELOPMENT, Set.of(
            "ask_workmate", "debug_pause", "debug_status", "evaluate_expression", "get_form_screenshot",
            "get_profiling_results", "get_variables", "git", "list_breakpoints", "manage_profiling_results",
            "remove_breakpoint", "resume", "set_breakpoint", "set_error_breakpoint", "set_variable",
            "start_profiling", "step", "stop_profiling", "wait_for_break"));

    private LegacyToolSettings()
    {
        // Utility class
    }

    /** The preset that replaces a removed one, or {@code null} when {@code id} does not name a removed preset. */
    static ToolPreset successorOf(String id)
    {
        if (ANALYSIS_ONLY.equalsIgnoreCase(id) || CODE_REVIEW.equalsIgnoreCase(id))
        {
            return ToolPreset.READ_ONLY;
        }
        return DEVELOPMENT.equalsIgnoreCase(id) ? ToolPreset.STANDARD : null;
    }

    /**
     * Translates a disabled set saved by an earlier version.
     * <p>
     * A set saved under a removed preset becomes the set of its successor with the user's own edits applied on
     * top: a tool ticked off beyond the preset stays off, a tool the preset disabled and the user enabled stays on.
     *
     * @param presetId the preset ID as it was stored; may be blank
     * @param disabled the stored disabled set, not modified
     * @return the disabled set for the current tools; names unknown to this version are kept, they do no harm
     */
    static Set<String> translate(String presetId, Set<String> disabled)
    {
        ToolPreset successor = successorOf(presetId);
        if (successor == null)
        {
            return renamed(disabled);
        }
        Set<String> frozen = PRESET_DISABLED.get(presetId.toLowerCase(java.util.Locale.ROOT));
        Set<String> added = new HashSet<>(disabled);
        added.removeAll(frozen);
        Set<String> result = new HashSet<>(successor.getDisabledTools());
        // A name the user added is judged alone here: its predecessors may already be off through the preset.
        result.addAll(renamed(union(added, disabled, frozen)));
        for (String name : frozen)
        {
            if (!disabled.contains(name))
            {
                result.remove(name);
                REPLACEMENTS.stream()
                    .filter(entry -> entry.predecessors().contains(name)
                        && entry.predecessors().stream().noneMatch(disabled::contains))
                    .forEach(entry -> result.remove(entry.tool()));
            }
        }
        return result;
    }

    /** The user's additions plus the preset's names that decide a replacement together with one of them. */
    private static Set<String> union(Set<String> added, Set<String> disabled, Set<String> frozen)
    {
        Set<String> names = new HashSet<>(added);
        for (Replacement entry : REPLACEMENTS)
        {
            if (entry.predecessors().stream().anyMatch(added::contains))
            {
                entry.predecessors().stream().filter(name -> disabled.contains(name) && frozen.contains(name))
                    .forEach(names::add);
            }
        }
        return names;
    }

    private static Set<String> renamed(Set<String> disabled)
    {
        Set<String> result = new HashSet<>(disabled);
        for (Replacement entry : REPLACEMENTS)
        {
            boolean off = entry.anyDisabled()
                ? entry.predecessors().stream().anyMatch(disabled::contains)
                : disabled.containsAll(entry.predecessors());
            if (off)
            {
                result.add(entry.tool());
            }
            else
            {
                result.remove(entry.tool());
            }
        }
        return result;
    }

    /** Translates names of tools that may run without a consent prompt: every predecessor must have been allowed. */
    static Set<String> translateAllowed(Set<String> allowed)
    {
        Set<String> result = new HashSet<>(allowed);
        for (Replacement entry : REPLACEMENTS)
        {
            if (allowed.containsAll(entry.predecessors()))
            {
                result.add(entry.tool());
            }
            else
            {
                result.remove(entry.tool());
            }
        }
        return result;
    }

}
