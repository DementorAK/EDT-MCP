/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.settings;


/**
 * Plugin preference constants.
 */
public final class PreferenceConstants
{
    /** MCP server port */
    public static final String PREF_PORT = "mcpServerPort"; //$NON-NLS-1$
    
    /** Auto-start on EDT startup */
    public static final String PREF_HTTP_ENABLED = "mcpServerHttpEnabled"; //$NON-NLS-1$
    public static final String PREF_AUTO_START = "mcpServerAutoStart"; //$NON-NLS-1$
    
    /** Plain text mode (Cursor compatibility) - returns text instead of embedded resources */
    public static final String PREF_PLAIN_TEXT_MODE = "mcpPlainTextMode"; //$NON-NLS-1$

    /** Update check interval */
    public static final String PREF_UPDATE_CHECK_INTERVAL = "mcpUpdateCheckInterval"; //$NON-NLS-1$

    /** Update check interval values */
    public static final String UPDATE_CHECK_ON_STARTUP = "on_startup"; //$NON-NLS-1$
    public static final String UPDATE_CHECK_HOURLY    = "hourly"; //$NON-NLS-1$
    public static final String UPDATE_CHECK_DAILY     = "daily"; //$NON-NLS-1$
    public static final String UPDATE_CHECK_NEVER     = "never"; //$NON-NLS-1$

    /** Default update check interval */
    public static final String DEFAULT_UPDATE_CHECK_INTERVAL = UPDATE_CHECK_ON_STARTUP;
    
    /** Default port */
    public static final int DEFAULT_PORT = 8765;
    
    /** Default auto-start */
    public static final boolean DEFAULT_HTTP_ENABLED = true;
    public static final boolean DEFAULT_AUTO_START = false;
    
    /** Default plain text mode (disabled - use embedded resources by default) */
    public static final boolean DEFAULT_PLAIN_TEXT_MODE = false;

    // === Tool enablement preferences ===

    /** Comma-separated list of disabled tool names */
    public static final String PREF_DISABLED_TOOLS = "mcpDisabledTools"; //$NON-NLS-1$

    /** Stable ID of the selected tool preset; custom selections explicitly store "custom". */
    public static final String PREF_TOOL_PRESET_ID = "mcpToolPresetId"; //$NON-NLS-1$

    /**
     * Schema version of the tool-enablement preferences, so a NEW default-disabled tool also lands
     * disabled on an installation whose store already persisted an explicit {@link #PREF_DISABLED_TOOLS}
     * value (a fresh store gets it from the default; an upgraded one needs the migration).
     */
    public static final String PREF_TOOL_PREFS_MIGRATION = "mcpToolPrefsMigration"; //$NON-NLS-1$

    /**
     * Migration version this build applies: 1 = the 'git' tool ships disabled; 2 = a stored
     * Analysis Only / Code Review preset (saved before {@code apply_quick_fix} existed) gains it in
     * its disabled set; 3 = {@code ask_workmate} ships disabled; 4 = stored preset shapes gain the
     * tools newly disabled through group membership; 6 = a stored no-debug
     * preset gains {@code set_error_breakpoint}, a tool that did not exist when it was saved;
     * 7 = a stored Analysis Only / Code Review profile gains the destructive tools it missed -
     * {@code merge_rules} (new in the release after 2.15.1) and {@code delete_project}; 8 = those
     * stored read-only profiles gain the new destructive {@code infobase_sessions} tool; 9 = they
     * gain three older tools whose own descriptions declare them destructive; 10 = a stored
     * no-debug preset gains {@code debug_pause}, a tool that did not exist when it was saved;
     * 11 = stored read-only profiles gain the new {@code import_project_from_file} project importer;
     * 12 = they gain the new {@code export_configuration_to_file} infobase dump;
     * 13 = record preset provenance after the legacy migrations, without adding disabled tools;
     * 14 = a stored read-only profile, identified by its recorded provenance, gains the six
     * workspace/git writers the presets had missed;
     * 15 = every stored list gains the now-default-disabled {@code get_form_screenshot}.
     * 16 = recorded read-only presets gain the destructive {@code business_process_route_map}.
     * 17 = a stored read-only profile gains {@code project_checks}.
     * 18 = recorded read-only profiles gain {@code infobase_extensions}.
     * 19 = a stored Analysis Only profile gains {@code open_editor}.
     * 20 = recorded read-only profiles gain {@code clone_metadata_object}.
     * 21 = recorded read-only profiles gain {@code sort_metadata}.
     * 22 = recorded read-only profiles gain {@code edt_dialog}.
     * 23 = recorded read-only profiles gain {@code standalone_server};
     * 24 = recorded read-only profiles gain {@code manage_profiling_results} and {@code manage_tech_log};
     * 25 = recorded read-only profiles gain {@code template_content}, also disabled when its old
     * writer {@code modify_metadata} was disabled.
     * 26 = recorded read-only profiles gain {@code import_existing_project}.
     * 27 = recorded read-only profiles gain {@code set_extension_base_project}.
     * 28 = recorded read-only profiles and explicit {@code modify_metadata} disables gain
     * {@code set_extension_object_mapping}.
     * 29 = recorded read-only profiles gain {@code clone_metadata_set}.
     * 30 = recorded read-only profiles gain {@code apply_metadata_changes}.
     * 31 = recorded read-only profiles exclude semantic indexing; Analysis Only also excludes semantic search.
     * 32 = recorded read-only profiles disable the client tools ({@code get_client_ui} and others).
     * 33 = recorded read-only profiles disable {@code move_methods}, and the client tools once more: the original
     * project numbers its {@code move_methods} step 32, so its profiles never ran step 32 of this fork.
     */
    public static final int TOOL_PREFS_MIGRATION_VERSION = 33;

    /** Set once the stored tool settings are carried over to the merged tools and presets of fork version 1.2.0. */
    public static final String PREF_TOOL_SECTIONS_MIGRATED = "mcpToolSectionsMigrated"; //$NON-NLS-1$

    /** Explicit opt-ins: raw git commands and buffered form screenshots. */
    public static final String DEFAULT_DISABLED_TOOLS = String.join(",", ToolPolicy.DEFAULT_DISABLED); //$NON-NLS-1$

    // === Progressive tool disclosure (dynamic toolsets) ===

    /**
     * Progressive tool disclosure: when on, {@code tools/list} exposes only the
     * core toolset (plus toolsets enabled at runtime via {@code toolsets}),
     * shrinking the always-loaded surface. When off (default), every enabled tool
     * is listed exactly as before.
     */
    public static final String PREF_PROGRESSIVE_DISCLOSURE = "mcpProgressiveDisclosure"; //$NON-NLS-1$

    /** Default: progressive disclosure off (full tool list, no behavior change). */
    public static final boolean DEFAULT_PROGRESSIVE_DISCLOSURE = false;

    // === Security preferences ===

    /** Allow remote (non-loopback) access: bind to all interfaces instead of 127.0.0.1 */
    public static final String PREF_ALLOW_REMOTE_ACCESS = "mcpAllowRemoteAccess"; //$NON-NLS-1$

    /** Shared auth token; an empty value disables authentication */
    public static final String PREF_AUTH_TOKEN = "mcpAuthToken"; //$NON-NLS-1$

    /** Default: loopback-only bind (secure) */
    public static final boolean DEFAULT_ALLOW_REMOTE_ACCESS = false;

    /** Default auth token (empty = authentication disabled) */
    public static final String DEFAULT_AUTH_TOKEN = ""; //$NON-NLS-1$

    private PreferenceConstants()
    {
        // Utility class
    }
}
