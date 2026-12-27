// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.protocol.ToolResult;

/** Tests how {@link GetSubsystemsTool} chooses between the list and one subsystem. */
public class GetSubsystemsToolTest
{
    private static String refused(Map<String, String> params)
    {
        String answer = new GetSubsystemsTool().execute(params);
        assertTrue(answer, ToolResult.isErrorPayload(answer));
        return answer;
    }

    @Test
    public void theNameAndTheFileNames()
    {
        GetSubsystemsTool tool = new GetSubsystemsTool();
        assertEquals("get_subsystems", tool.getName());
        assertEquals("subsystems.md", tool.getResultFileName(Map.of()));
        assertEquals("subsystems-demo.md", tool.getResultFileName(Map.of("projectName", "Demo")));
        assertEquals("subsystem-subsystem-sales.md",
            tool.getResultFileName(Map.of("projectName", "Demo", "subsystemFqn", "Subsystem.Sales")));
    }

    @Test
    public void aProjectIsRequiredInBothForms()
    {
        assertTrue(refused(Map.of()).contains("projectName is required"));
        assertTrue(refused(Map.of("subsystemFqn", "Subsystem.Sales")).contains("projectName is required"));
    }

    @Test
    public void listParametersAreRefusedForOneSubsystem()
    {
        for (String name : new String[] { "nameFilter", "offset", "limit" })
        {
            String answer = refused(Map.of("projectName", "Demo", "subsystemFqn", "Subsystem.Sales", name, "1"));
            assertTrue(answer, answer.contains("Omit " + name));
        }
    }
}
