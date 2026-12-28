/**
 * MCP Server for EDT
 * Copyright (C) 2026 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;
import org.junit.Test;

import com.ditrix.edt.mcp.server.settings.PreferenceConstants;

/** The Progressive disclosure checkbox on the real Tools tab: shown, pending until OK, reset by defaults. */
public class ToolsTabProgressiveDisclosureTest extends ToolsTabWidgetTestSupport
{
    @Test
    public void theCheckboxIsShownOffAndSavesOnlyOnOk() throws Exception
    {
        Button check = checkbox();
        assertNotNull(check);
        assertEquals(Messages.ToolsTab_ProgressiveDisclosure, check.getText());
        assertFalse("disclosure ships off", check.getSelection()); //$NON-NLS-1$

        check.setSelection(true);
        check.notifyListeners(SWT.Selection, new Event());
        assertFalse("a tick alone must not write preferences", //$NON-NLS-1$
            store.getBoolean(PreferenceConstants.PREF_PROGRESSIVE_DISCLOSURE));
        tab.performOk();
        assertTrue(store.getBoolean(PreferenceConstants.PREF_PROGRESSIVE_DISCLOSURE));

        tab.performDefaults();
        assertFalse("Restore Defaults unticks it", check.getSelection()); //$NON-NLS-1$
        tab.performOk();
        assertFalse(store.getBoolean(PreferenceConstants.PREF_PROGRESSIVE_DISCLOSURE));
    }

    @Test
    public void theCheckboxShowsTheStoredValue() throws Exception
    {
        tab.dispose();
        shell.dispose();
        store.setValue(PreferenceConstants.PREF_PROGRESSIVE_DISCLOSURE, true);
        shell = new Shell(display);
        tab = new ToolsTab(shell);
        assertTrue(checkbox().getSelection());
    }

    private Button checkbox() throws Exception
    {
        return (Button)field("progressiveDisclosureCheck"); //$NON-NLS-1$
    }
}
