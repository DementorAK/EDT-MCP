/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.preferences;

import static org.junit.Assert.*;

import org.junit.Test;

import com.ditrix.edt.mcp.server.settings.PreferenceConstants;
import com.ditrix.edt.mcp.server.utils.ToolPreferences;

/**
 * Tests for {@link PreferenceConstants}, {@link GroupConstants}, and {@link TagConstants}.
 * Verifies that constant values are properly defined and internally consistent.
 */
public class ConstantsTest
{
    // ========== PreferenceConstants ==========

    @Test
    public void testPreferenceKeysNotNull()
    {
        assertNotNull(PreferenceConstants.PREF_PORT);
        assertNotNull(PreferenceConstants.PREF_AUTO_START);
        assertNotNull(ToolPreferences.PREF_CHECKS_FOLDER);
        assertNotNull(PreferenceConstants.PREF_PLAIN_TEXT_MODE);
        assertNotNull(PreferenceConstants.PREF_DISABLED_TOOLS);
    }

    @Test
    public void testPreferenceKeysNotEmpty()
    {
        assertFalse(PreferenceConstants.PREF_PORT.isEmpty());
        assertFalse(PreferenceConstants.PREF_AUTO_START.isEmpty());
        assertFalse(PreferenceConstants.PREF_PLAIN_TEXT_MODE.isEmpty());
        assertFalse(PreferenceConstants.PREF_DISABLED_TOOLS.isEmpty());
    }

    @Test
    public void testDefaultPort()
    {
        assertTrue("Port should be positive", PreferenceConstants.DEFAULT_PORT > 0);
        assertTrue("Port should be valid", PreferenceConstants.DEFAULT_PORT <= 65535);
    }

    @Test
    public void testDisabledToolsDefault()
    {
        // Two tools ship DISABLED by default (opt-in): the powerful raw 'git' command tool and
        // screenshots, which require a launch flag that affects the designer for the whole session.
        assertNotNull(PreferenceConstants.DEFAULT_DISABLED_TOOLS);
        assertEquals("git,get_form_screenshot", PreferenceConstants.DEFAULT_DISABLED_TOOLS);
    }

    // ========== GroupConstants ==========

    // ========== TagConstants ==========

}
