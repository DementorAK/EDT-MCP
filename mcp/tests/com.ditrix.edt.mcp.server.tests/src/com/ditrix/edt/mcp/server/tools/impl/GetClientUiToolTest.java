// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.tools.IMcpTool.ResponseType;

/** Contract and argument checks; reading needs a running client. */
public class GetClientUiToolTest
{
    private final GetClientUiTool tool = new GetClientUiTool();

    @Test public void contract()
    {
        assertEquals("get_client_ui", tool.getName());
        assertEquals(ResponseType.JSON, tool.getResponseType());
        assertTrue(tool.returnsInfobaseData());
        String schema = tool.getInputSchema();
        for (String name : List.of("applicationId", "launchConfigurationName", "window", "table", "columns", "includeHidden", "limit"))
        {
            assertTrue(name, schema.contains('"' + name + '"'));
            assertTrue(name, tool.getGuide().contains('`' + name + '`'));
        }
        assertFalse(schema.contains("\"required\":[\""));
        for (String name : List.of("windows", "messages", "dialog", "items", "rows", "truncated"))
        {
            assertTrue(name, tool.getOutputSchema().contains('"' + name + '"'));
        }
    }

    @Test public void columnsNeedATable()
    {
        String answer = tool.execute(Map.of("columns", "[\"Price\"]"));
        assertTrue(answer, answer.contains("columns needs table"));
    }

    @Test public void theLimitIsBounded()
    {
        for (String limit : List.of("0", "1001"))
        {
            String answer = tool.execute(Map.of("limit", limit));
            assertTrue(answer, answer.contains("from 1 to 1000"));
        }
    }
}
