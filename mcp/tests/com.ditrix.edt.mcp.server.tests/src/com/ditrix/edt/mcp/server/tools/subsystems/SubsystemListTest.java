/**
 * MCP Server for EDT - Tests
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.subsystems;

import com.ditrix.edt.mcp.server.tools.impl.GetSubsystemsTool;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.tools.IMcpTool.ResponseType;

/**
 * Tests for {@link SubsystemList}.
 * <p>
 * Covers tool metadata, the input schema, and the projectName required-argument
 * validation that returns before the first {@code PlatformUI.getWorkbench()}
 * call. Walking the subsystem tree needs a live workbench and is covered by the
 * E2E suite.
 */
public class SubsystemListTest
{
    // ==================== getResultFileName (pure, no live workbench) ====================

    @Test
    public void testGuideHasMigratedDetail()
    {
        String guide = new GetSubsystemsTool().getGuide();
        assertNotNull(guide);
        assertTrue(guide.length() > 0);
        // Detail moved out of the slimmed description/schema must live in the guide.
        assertTrue(guide.contains("recursive")); //$NON-NLS-1$
        assertTrue(guide.contains("subsystemFqn")); //$NON-NLS-1$
        assertTrue(guide.contains("FQN")); //$NON-NLS-1$
    }

    // ==================== Argument validation (no live workbench needed) ====================

    @Test
    public void testMissingProjectName()
    {
        Map<String, String> params = new HashMap<>();
        String result = new SubsystemList().execute(params);
        assertTrue(result.contains("projectName is required")); //$NON-NLS-1$
        // Structured error envelope, returned before the first PlatformUI access.
        assertTrue("must be a structured error", result.contains("\"success\":false")); //$NON-NLS-1$ //$NON-NLS-2$
        // The required-arg guard appends the canonical discovery hint for projectName.
        assertTrue("must steer to list_projects", result.contains("list_projects")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testBlankProjectName()
    {
        // A blank value is treated as missing by the required-arg guard, still
        // returning before the live workbench is touched.
        Map<String, String> params = new HashMap<>();
        params.put("projectName", ""); //$NON-NLS-1$ //$NON-NLS-2$
        String result = new SubsystemList().execute(params);
        assertTrue(result.contains("projectName is required")); //$NON-NLS-1$
    }

    @Test
    public void testWindowedReadRunsOnTheCallingThreadInsideABmRead() throws Exception
    {
        try (var fixture = new com.ditrix.edt.mcp.server.utils.HeadlessReadFixture())
        {
            String result = fixture.callWindowed(new GetSubsystemsTool(), Map.of());
            assertNotNull(result);
            fixture.assertWindowedReadsStayedOnCaller(false);
        }
    }

    @Test
    public void sizeBoundariesAdvanceOnlyPastCompleteSubsystemRows()
    {
        var first = new SubsystemList.SubsystemRow();
        first.fqn = "Subsystem.First";
        first.comment = "x".repeat(60_000);
        var second = new SubsystemList.SubsystemRow();
        second.fqn = "Subsystem.Второй";
        second.comment = first.comment;
        var rows = java.util.List.of(first, second);
        String page = SubsystemList.formatOutput("P", rows, 2, 0, "en", true, "");
        assertTrue(page.contains("2 subsystems (showing 1-1 of 2; next page: offset=1)"));
        assertTrue(page.contains("| Subsystem.First |"));
        assertFalse(page.contains(second.fqn));
        String last = SubsystemList.formatOutput("P", rows, 2, 1, "en", true, "");
        assertTrue(last.contains("2 subsystems (showing 2-2 of 2)"));
        assertTrue(last.contains("| Subsystem.Второй |"));
        assertFalse(last.contains(first.fqn));
        String past = SubsystemList.formatOutput("P", rows, 2, Integer.MAX_VALUE, "en", true, "");
        assertTrue(past.contains("offset past the last of 2 rows; start at offset=0"));
    }
}
