// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.tools.impl;

import java.util.Map;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.settings.PiiRedactionSettings;
import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.utils.clientwindow.ClientScreenshot;
import com.ditrix.edt.mcp.server.utils.clientwindow.RunningClients;

/** Returns a PNG of a running 1C client's window; the client is one EDT launched. */
public class GetClientScreenshotTool implements IMcpTool
{
    public static final String NAME = "get_client_screenshot"; //$NON-NLS-1$

    private static final String KEY_LAUNCH_CONFIGURATION_NAME = "launchConfigurationName"; //$NON-NLS-1$
    private static final String KEY_WINDOW_ID = "windowId"; //$NON-NLS-1$

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Take a PNG of a running 1C client's window (Windows), without bringing it to the front. " //$NON-NLS-1$
            + "Shows live infobase data, unlike get_form_screenshot, which renders the form in the EDT designer. " //$NON-NLS-1$
            + "The client must be started by launch. Parameters: get_tool_guide('get_client_screenshot')."; //$NON-NLS-1$
    }

    @Override
    public String getInputSchema()
    {
        return JsonSchemaBuilder.object()
            .stringProperty(McpKeys.APPLICATION_ID,
                "Application of the running client, from debug_status. Optional while one client is running.") //$NON-NLS-1$
            .stringProperty(KEY_LAUNCH_CONFIGURATION_NAME,
                "Launch configuration of the running client; tells apart two clients of one application.") //$NON-NLS-1$
            .stringProperty(KEY_WINDOW_ID,
                "Window to take. Default: the topmost titled window, so an open dialog wins.") //$NON-NLS-1$
            .build();
    }

    @Override
    public ResponseType getResponseType()
    {
        return ResponseType.IMAGE;
    }

    @Override
    public String getResultFileName(Map<String, String> params)
    {
        return "client.png"; //$NON-NLS-1$
    }

    @Override
    public String execute(Map<String, String> params)
    {
        if (PiiRedactionSettings.isEnabled())
        {
            return ToolResult.error("PII redaction is on and cannot mask text inside a picture, so no screenshot was " //$NON-NLS-1$
                + "taken. Ask the user whether to turn redaction off in the EDT-MCP Privacy preferences.").toJson(); //$NON-NLS-1$
        }
        try
        {
            RunningClients.Candidate chosen = RunningClients.choose(RunningClients.live(),
                blankToNull(JsonUtils.extractStringArgument(params, McpKeys.APPLICATION_ID)),
                blankToNull(JsonUtils.extractStringArgument(params, KEY_LAUNCH_CONFIGURATION_NAME)));
            return ClientScreenshot.capture(chosen.launch(), blankToNull(JsonUtils.extractStringArgument(params, KEY_WINDOW_ID)));
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            return ToolResult.error("The screenshot was interrupted. Retry.").toJson(); //$NON-NLS-1$
        }
        catch (IllegalStateException | IllegalArgumentException e)
        {
            return ToolResult.error(e.getMessage()).toJson();
        }
        catch (Exception e)
        {
            Log.error("Error in get_client_screenshot", e); //$NON-NLS-1$
            return ToolResult.error("Cannot take the client screenshot: " + e.getMessage()).toJson(); //$NON-NLS-1$
        }
    }

    private static String blankToNull(String value)
    {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
