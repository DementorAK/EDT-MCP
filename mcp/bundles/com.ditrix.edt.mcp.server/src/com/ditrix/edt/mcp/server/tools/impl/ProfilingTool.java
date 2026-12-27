// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash
package com.ditrix.edt.mcp.server.tools.impl;

import java.util.Map;

import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.tools.profiling.StartProfiling;
import com.ditrix.edt.mcp.server.tools.profiling.StopProfiling;

/** Starts and stops the performance measurement of a debug session ({@link StartProfiling}, {@link StopProfiling}). */
public class ProfilingTool implements IMcpTool
{
    public static final String NAME = "profiling"; //$NON-NLS-1$

    private static final String KEY_ACTION = "action"; //$NON-NLS-1$
    private static final String KEY_NAME = "name"; //$NON-NLS-1$
    private static final String START = "start"; //$NON-NLS-1$
    private static final String STOP = "stop"; //$NON-NLS-1$

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Measure execution time and coverage of BSL code in a debug session: start the measurement, run the " //$NON-NLS-1$
            + "code, then stop it. Parameters and examples: get_tool_guide('profiling')."; //$NON-NLS-1$
    }

    @Override
    public String getInputSchema()
    {
        return JsonSchemaBuilder.object()
            .enumProperty(KEY_ACTION, "Start or stop the measurement", true, START, STOP) //$NON-NLS-1$
            .stringProperty(McpKeys.APPLICATION_ID, "Application id of the running debug session (required)", true) //$NON-NLS-1$
            .stringProperty(KEY_NAME,
                "action=stop: optional measurement name; a new UUID must arrive within 5 seconds.") //$NON-NLS-1$
            .build();
    }

    @Override
    public String getOutputSchema()
    {
        return JsonSchemaBuilder.object()
            .booleanProperty("success", "Whether the operation succeeded", true) //$NON-NLS-1$ //$NON-NLS-2$
            .booleanProperty("active", "Whether profiling is active after the call") //$NON-NLS-1$ //$NON-NLS-2$
            .booleanProperty("started", "start: true if this call started profiling, false if already active") //$NON-NLS-1$ //$NON-NLS-2$
            .booleanProperty("stopped", "stop: whether profiling was actually toggled off") //$NON-NLS-1$ //$NON-NLS-2$
            .stringProperty(McpKeys.APPLICATION_ID, "Application id of the profiled debug session") //$NON-NLS-1$
            .stringProperty(McpKeys.MESSAGE, "Human-readable status and next-step guidance") //$NON-NLS-1$
            .stringProperty("measurementId", "stop: new measurement UUID, only when observed after stopping") //$NON-NLS-1$ //$NON-NLS-2$
            .stringProperty(KEY_NAME, "stop: observed measurement name, only when the new measurement arrived") //$NON-NLS-1$
            .build();
    }

    @Override
    public ResponseType getResponseType()
    {
        return ResponseType.JSON;
    }

    @Override
    public String execute(Map<String, String> params)
    {
        String err = JsonUtils.requireArgument(params, KEY_ACTION, ": 'start' or 'stop'."); //$NON-NLS-1$
        if (err != null)
        {
            return err;
        }
        String action = JsonUtils.extractStringArgument(params, KEY_ACTION);
        boolean start = START.equals(action);
        if (!start && !STOP.equals(action))
        {
            return ToolResult.error("Unknown action '" + action + "'. Use 'start' or 'stop'.").toJson(); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (start && JsonUtils.extractStringArgument(params, KEY_NAME) != null)
        {
            return ToolResult.error("name is given to a measurement when it is stopped. Omit it now and pass it with " //$NON-NLS-1$
                + "action=stop.").toJson(); //$NON-NLS-1$
        }
        return start ? new StartProfiling().execute(params) : new StopProfiling().execute(params);
    }
}
