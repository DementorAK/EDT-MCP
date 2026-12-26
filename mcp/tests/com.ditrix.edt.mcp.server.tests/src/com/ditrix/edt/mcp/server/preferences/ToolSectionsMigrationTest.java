// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Set;

import org.eclipse.jface.preference.PreferenceStore;
import org.junit.Test;

import com.ditrix.edt.mcp.server.settings.PreferenceConstants;
import com.ditrix.edt.mcp.server.utils.ToolPreferences;

/** Tests what a saved selection, preset and tool parameter become in the tools and presets of 1.2.0. */
public class ToolSectionsMigrationTest
{
    private static PreferenceStore store(String preset, Set<String> disabled)
    {
        PreferenceStore store = new PreferenceStore();
        store.setDefault(PreferenceConstants.PREF_DISABLED_TOOLS, PreferenceConstants.DEFAULT_DISABLED_TOOLS);
        store.setValue(PreferenceConstants.PREF_DISABLED_TOOLS, ToolSettingsService.serializeDisabledTools(disabled));
        if (preset != null)
        {
            store.setValue(PreferenceConstants.PREF_TOOL_PRESET_ID, preset);
        }
        return store;
    }

    private static Set<String> disabled(PreferenceStore store)
    {
        return ToolSettingsService.parseDisabledTools(store.getString(PreferenceConstants.PREF_DISABLED_TOOLS));
    }

    @Test
    public void aWriterStaysOffWhenOnePredecessorWasAndAReaderWhenAllWere()
    {
        Set<String> one = LegacyToolSettings.translate("custom",
            Set.of("import_existing_project", "clone_metadata_set", "read_method_source", "list_subsystems"));
        assertTrue(one.containsAll(Set.of("import_project", "clone_metadata")));
        assertFalse(one.contains("read_module_source"));
        assertFalse(one.contains("get_subsystems"));

        Set<String> all = LegacyToolSettings.translate("custom", Set.of("read_method_source", "read_module_source",
            "list_subsystems", "get_subsystem_content", "list_configurations"));
        assertTrue(all.containsAll(Set.of("read_module_source", "get_subsystems", "list_launch_configs")));
    }

    @Test
    public void aRemovedPresetBecomesItsSuccessorWithTheUsersEdits()
    {
        for (String preset : LegacyToolSettings.PRESET_DISABLED.keySet())
        {
            Set<String> frozen = LegacyToolSettings.PRESET_DISABLED.get(preset);
            assertEquals(preset, LegacyToolSettings.successorOf(preset).getDisabledTools(),
                current(LegacyToolSettings.translate(preset, frozen)));
        }
        Set<String> edited = new java.util.HashSet<>(LegacyToolSettings.PRESET_DISABLED.get("code-review"));
        edited.add("get_event_log");
        edited.remove("validate_query");
        edited.remove("debug_status");
        Set<String> translated = LegacyToolSettings.translate("code-review", edited);
        assertTrue("a tool the user turned off stays off", translated.contains("get_event_log"));
        assertFalse("a tool the user turned on stays on", translated.contains("debug_status"));
    }

    /** The names this version knows; the others are kept in the store and do no harm. */
    private static Set<String> current(Set<String> names)
    {
        Set<String> known = new java.util.HashSet<>(names);
        known.removeIf(name -> ToolGroup.getGroupForTool(name) == null);
        return known;
    }

    @Test
    public void theStoreIsCarriedOverOnce()
    {
        PreferenceStore store = store("analysis-only", LegacyToolSettings.PRESET_DISABLED.get("analysis-only"));
        ToolSettingsService.migrateToSections(store);
        assertEquals(ToolPreset.READ_ONLY.getId(), store.getString(PreferenceConstants.PREF_TOOL_PRESET_ID));
        assertEquals(ToolPreset.READ_ONLY.getDisabledTools(), current(disabled(store)));

        store.setValue(PreferenceConstants.PREF_DISABLED_TOOLS, "list_configurations");
        ToolSettingsService.migrateToSections(store);
        assertEquals("a second run changes nothing", Set.of("list_configurations"), disabled(store));
    }

    @Test
    public void aStoreWithDefaultsKeepsThem()
    {
        PreferenceStore store = new PreferenceStore();
        store.setDefault(PreferenceConstants.PREF_DISABLED_TOOLS, PreferenceConstants.DEFAULT_DISABLED_TOOLS);
        ToolSettingsService.migrateToSections(store);
        assertTrue(store.isDefault(PreferenceConstants.PREF_DISABLED_TOOLS));
    }

    @Test
    public void allowedToolsNeedEveryPredecessorAllowed()
    {
        assertTrue(LegacyToolSettings.translateAllowed(Set.of("clone_metadata_object", "clone_metadata_set"))
            .contains("clone_metadata"));
        assertFalse(LegacyToolSettings.translateAllowed(Set.of("clone_metadata_object")).contains("clone_metadata"));

        PreferenceStore store = store("custom", Set.of("git"));
        store.setValue(ToolPreferences.PREF_DESTRUCTIVE_ALLOWED_TOOLS, "clone_metadata_object,clone_metadata_set,git");
        ToolSettingsService.migrateToSections(store);
        assertTrue(ToolPreferences.parseToolNames(store.getString(ToolPreferences.PREF_DESTRUCTIVE_ALLOWED_TOOLS))
            .containsAll(Set.of("clone_metadata", "git")));
    }

    @Test
    public void savedParametersMoveToTheirNewNames()
    {
        PreferenceStore store = store("custom", Set.of("git"));
        store.setValue("tool.list_subsystems.limit", 250);
        store.setValue("tool.search_in_code.maxResults", 42);
        ToolSettingsService.migrateToSections(store);
        assertEquals(250, store.getInt("tool.get_subsystems.limit"));
        assertEquals(42, store.getInt("tool.search_in_code.limit"));
    }
}
