// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.repository;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.Test;

/** The line that starts the platform on an infobase. */
public class PlatformCommandFileTest
{
    @Test
    public void testModeStandsInTheFileBeforeTheInfobase()
    {
        Map<String, String> switches = new LinkedHashMap<>();
        switches.put("/DisableStartupMessages", null); //$NON-NLS-1$
        switches.put("/C", "a b"); //$NON-NLS-1$ //$NON-NLS-2$
        String line = new String(PlatformCommandFile.content("ENTERPRISE", //$NON-NLS-1$
            DesignerInfobase.server("srv", "base").withLogin("Админ", "p w"), switches), StandardCharsets.UTF_8); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertEquals("\uFEFFENTERPRISE /S \"srv\\base\" /N \"Админ\" /P \"p w\" /DisableStartupMessages /C \"a b\"", line); //$NON-NLS-1$
    }

    @Test
    public void testDateIsWrittenWithoutQuotationMarks()
    {
        String line = new String(PlatformCommandFile.content("DESIGNER", //$NON-NLS-1$
            DesignerInfobase.server("srv", "base"), Map.of("/ReduceEventLogSize", "2026-12-30")), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            StandardCharsets.UTF_8);
        assertEquals("\uFEFFDESIGNER /S \"srv\\base\" /ReduceEventLogSize 2026-12-30", line); //$NON-NLS-1$
    }

    @Test
    public void testValueThatWouldBreakTheLineIsRefused()
    {
        Map<String, String> switches = Map.of("/C", "a\" /N \"b"); //$NON-NLS-1$ //$NON-NLS-2$
        DesignerInfobase infobase = DesignerInfobase.server("srv", "base"); //$NON-NLS-1$ //$NON-NLS-2$
        assertThrows(IllegalArgumentException.class,
            () -> PlatformCommandFile.content("DESIGNER", infobase, switches)); //$NON-NLS-1$
    }
}
