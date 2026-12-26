// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.protocol.ToolResult;

/** Tests the parts of {@link ProfilingTool} in front of the start and the stop. */
public class ProfilingToolTest
{
    private static String refused(Map<String, String> params)
    {
        String answer = new ProfilingTool().execute(params);
        assertTrue(answer, ToolResult.isErrorPayload(answer));
        return answer;
    }

    @Test
    public void theNameAndTheRequiredParameters()
    {
        assertEquals("profiling", new ProfilingTool().getName());
        String schema = new ProfilingTool().getInputSchema();
        assertTrue(schema, schema.contains("\"required\":[\"action\",\"applicationId\"]"));
    }

    @Test
    public void anActionIsRequiredAndKnown()
    {
        assertTrue(refused(Map.of("applicationId", "app")).contains("action is required"));
        String unknown = refused(Map.of("applicationId", "app", "action", "toggle"));
        assertTrue(unknown, unknown.contains("toggle") && unknown.contains("start") && unknown.contains("stop"));
    }

    @Test
    public void aNameBelongsToTheStop()
    {
        String answer = refused(Map.of("applicationId", "app", "action", "start", "name", "Run 1"));
        assertTrue(answer, answer.contains("action=stop"));
    }

    @Test
    public void bothActionsAskForTheApplication()
    {
        assertTrue(refused(Map.of("action", "start")).contains("applicationId is required"));
        assertTrue(refused(Map.of("action", "stop")).contains("applicationId is required"));
    }
}
