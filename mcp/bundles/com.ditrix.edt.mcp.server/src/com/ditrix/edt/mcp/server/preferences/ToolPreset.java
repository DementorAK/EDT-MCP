/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.preferences;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import com.ditrix.edt.mcp.server.settings.PreferenceConstants;
import com.ditrix.edt.mcp.server.tools.Toolsets;

/**
 * Predefined tool presets for quick configuration.
 * Each preset defines a set of tools to disable.
 */
public enum ToolPreset
{
    ALL_TOOLS("all-tools", //$NON-NLS-1$
        "All Tools", "All tools enabled, including the ones off by default", //$NON-NLS-1$ //$NON-NLS-2$
        Collections.emptySet()),

    STANDARD("standard", //$NON-NLS-1$
        "Standard", "Everything except the tools that are off by default", //$NON-NLS-1$ //$NON-NLS-2$
        defaultsOff()),

    READ_ONLY("read-only", //$NON-NLS-1$
        "Read Only", "Reading metadata and code without changes", //$NON-NLS-1$ //$NON-NLS-2$
        buildReadOnlyDisabled()),

    CUSTOM("custom", //$NON-NLS-1$
        "Custom", "Manually configured", null); //$NON-NLS-1$ //$NON-NLS-2$

    /**
     * Explicit exceptions to the write hint: comparison takes EDT's single comparison slot but
     * reads the project; toolset enablement changes session visibility only; revalidation refreshes
     * derived markers without discarding workspace content. The policy ratchet checks each one.
     */
    static final Set<String> READ_ONLY_KEEPS_DESPITE_WRITE_HINT = Set.of(
        "compare_configurations", //$NON-NLS-1$
        "toolsets", //$NON-NLS-1$
        "revalidate_objects"); //$NON-NLS-1$

    /** A holder initializes the shared policy before the enum constructor calls the builder. */
    static final class ReadOnlyPolicy
    {
        /** Sections with nothing left for a reader: they run applications or work inside them. */
        static final Set<String> READ_ONLY_EXCLUDED_SECTIONS = Set.of(Toolsets.APPLICATIONS, Toolsets.DEBUG);

        /** Writers in the sections that Read Only disables only in part. */
        static final Set<String> READ_ONLY_EXCLUDED_BY_NAME = Set.of(
            // Projects & Server
            "build_external_objects", "edt_dialog",
            "get_job_status", // its job owners are disabled too
            "cancel_job", "export_configuration_to_xml", "import_project", "delete_project", "create_project",
            "set_extension_base_project", "resync_to_disk", "clean_project",
            // Errors & Checks
            "apply_quick_fix", "project_checks",
            // Code
            "write_module_source", "move_methods", "set_markers",
            // Metadata. business_process_route_map goes in full, its get action included
            "create_metadata", "modify_metadata", "delete_metadata", "rename_metadata_object", "clone_metadata",
            "sort_metadata", "apply_metadata_changes", "adopt_metadata_object", "set_extension_object_mapping",
            "business_process_route_map",
            // Forms, Templates & DCS
            "template_content", "dcs",
            // Performance & Logs
            "profiling", "get_profiling_results", "manage_profiling_results", "manage_tech_log",
            // Comparison and Git
            "merge_rules", "switch_git_branch", "create_git_branch", "set_branch_infobase");

        private ReadOnlyPolicy()
        {
            // Constants only.
        }
    }

    private final String id;
    private final String displayName;
    private final String description;
    private final Set<String> disabledTools;

    ToolPreset(String id, String displayName, String description, Set<String> disabledTools)
    {
        this.id = id;
        this.displayName = displayName;
        this.description = description;
        this.disabledTools = disabledTools == null ? null : Collections.unmodifiableSet(disabledTools);
    }

    /** Returns the stable preference ID, independent of enum order and display text. */
    public String getId()
    {
        return id;
    }

    /** Resolves a stored ID, also one of a preset that earlier versions had; anything unknown is custom. */
    public static ToolPreset fromId(String id)
    {
        for (ToolPreset preset : values())
        {
            if (preset.id.equals(id))
            {
                return preset;
            }
        }
        ToolPreset successor = LegacyToolSettings.successorOf(id);
        return successor == null ? CUSTOM : successor;
    }

    /** Whether this preset promises read-only operation, even after owner edits. */
    public boolean isReadOnly()
    {
        return this == READ_ONLY;
    }

    /**
     * Returns the human-readable preset name.
     */
    public String getDisplayName()
    {
        return displayName;
    }

    /**
     * Returns the preset description.
     */
    public String getDescription()
    {
        return description;
    }

    /**
     * Returns the set of tool names to disable, or null for CUSTOM preset.
     */
    public Set<String> getDisabledTools()
    {
        return disabledTools;
    }

    /**
     * Finds the preset that matches the given disabled tools set, or CUSTOM if none match.
     * Unknown tool names (e.g. from older plugin versions) are ignored during comparison.
     */
    public static ToolPreset matchPreset(Set<String> disabledTools)
    {
        // Filter out tool names not known to any group (stale after upgrades)
        Set<String> knownDisabled = new HashSet<>();
        for (String tool : disabledTools)
        {
            if (ToolGroup.getGroupForTool(tool) != null)
            {
                knownDisabled.add(tool);
            }
        }

        for (ToolPreset preset : values())
        {
            if (preset == CUSTOM)
            {
                continue;
            }
            if (preset.disabledTools.equals(knownDisabled))
            {
                return preset;
            }
        }
        return CUSTOM;
    }

    /**
     * Starts a preset's disabled set from the tools that are OFF BY DEFAULT
     * ({@link PreferenceConstants#DEFAULT_DISABLED_TOOLS}).
     * <p>
     * A preset must never silently ENABLE a tool that ships disabled: picking "Read Only"
     * expresses "less than the default", so it cannot be the act that switches on the raw
     * {@code git} command tool. The only preset that turns those on is {@link #ALL_TOOLS}, whose
     * name and description say exactly that - otherwise a default-off tool is enabled only by
     * ticking it explicitly.
     *
     * @return a fresh, mutable set holding the default-off tool names
     */
    private static Set<String> defaultsOff()
    {
        return new HashSet<>(
            ToolSettingsService.parseDisabledTools(PreferenceConstants.DEFAULT_DISABLED_TOOLS));
    }

    /**
     * Builds Read Only: whole sections that run applications, plus every writer elsewhere by name.
     * <p>
     * Comparison reads, the in-memory toolset switch and non-discarding revalidation stay enabled
     * under the documented keep-list.
     */
    private static Set<String> buildReadOnlyDisabled()
    {
        Set<String> disabled = defaultsOff();
        ReadOnlyPolicy.READ_ONLY_EXCLUDED_SECTIONS.forEach(id -> disabled.addAll(Toolsets.toolNamesOf(id)));
        disabled.addAll(ReadOnlyPolicy.READ_ONLY_EXCLUDED_BY_NAME);
        return Collections.unmodifiableSet(disabled);
    }
}
