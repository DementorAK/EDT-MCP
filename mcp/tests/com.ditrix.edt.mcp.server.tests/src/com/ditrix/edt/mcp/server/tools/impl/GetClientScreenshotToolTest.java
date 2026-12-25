// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.tools.IMcpTool.ResponseType;

/** Contract; the picture itself needs a running client. */
public class GetClientScreenshotToolTest
{
    private final GetClientScreenshotTool tool = new GetClientScreenshotTool();

    @Test public void contract()
    {
        assertEquals("get_client_screenshot", tool.getName());
        assertEquals(ResponseType.IMAGE, tool.getResponseType());
        assertEquals("client.png", tool.getResultFileName(Map.of()));
        String schema = tool.getInputSchema();
        for (String name : List.of("applicationId", "launchConfigurationName", "windowId"))
        {
            assertTrue(name, schema.contains('"' + name + '"'));
            assertTrue(name, tool.getGuide().contains('`' + name + '`'));
        }
        assertFalse(schema.contains("\"required\":[\""));
    }
}
