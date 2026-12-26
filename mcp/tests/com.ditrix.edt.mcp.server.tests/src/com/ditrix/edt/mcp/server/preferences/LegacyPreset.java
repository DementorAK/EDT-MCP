// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.preferences;

import java.util.HashSet;
import java.util.Set;

/** The tool presets of the versions before 1.2.0, for the tests of the migration steps that were written for them. */
enum LegacyPreset
{
    ALL_TOOLS("all-tools"), //$NON-NLS-1$
    ANALYSIS_ONLY(LegacyToolSettings.ANALYSIS_ONLY),
    CODE_REVIEW(LegacyToolSettings.CODE_REVIEW),
    DEVELOPMENT(LegacyToolSettings.DEVELOPMENT),
    CUSTOM("custom"); //$NON-NLS-1$

    private final String id;

    LegacyPreset(String id)
    {
        this.id = id;
    }

    String getId()
    {
        return id;
    }

    boolean isReadOnly()
    {
        return this == ANALYSIS_ONLY || this == CODE_REVIEW;
    }

    /** The frozen set of the last version that had the preset; {@code null} for custom, as in the live enum. */
    Set<String> getDisabledTools()
    {
        return this == CUSTOM ? null : LegacyToolSettings.PRESET_DISABLED.getOrDefault(id, Set.of());
    }

    static LegacyPreset fromId(String id)
    {
        for (LegacyPreset preset : values())
        {
            if (preset.id.equals(id))
            {
                return preset;
            }
        }
        return CUSTOM;
    }

    /** The preset with exactly this set, ignoring names that no preset ever had. */
    static LegacyPreset matchPreset(Set<String> disabled)
    {
        Set<String> known = new HashSet<>(disabled);
        known.retainAll(ANALYSIS_ONLY.getDisabledTools());
        for (LegacyPreset preset : values())
        {
            if (preset != CUSTOM && preset.getDisabledTools().equals(known))
            {
                return preset;
            }
        }
        return CUSTOM;
    }
}
