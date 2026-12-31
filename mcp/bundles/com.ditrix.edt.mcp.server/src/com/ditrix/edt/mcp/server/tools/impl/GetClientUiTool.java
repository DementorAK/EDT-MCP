// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.tools.impl;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.ditrix.edt.mcp.server.protocol.JsonArrayArguments;
import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.utils.clientui.ClientUi;
import com.ditrix.edt.mcp.server.utils.clientui.ClientUiAnswers;
import com.ditrix.edt.mcp.server.utils.clientwindow.RunningClients;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseDataGuard;

/** Reads the open windows, form elements and table rows of a running 1C test client. */
public class GetClientUiTool implements IMcpTool
{
    public static final String NAME = "get_client_ui"; //$NON-NLS-1$

    private static final String KEY_LAUNCH_CONFIGURATION_NAME = "launchConfigurationName"; //$NON-NLS-1$
    private static final String KEY_WINDOW = "window"; //$NON-NLS-1$
    private static final String KEY_TABLE = "table"; //$NON-NLS-1$
    private static final String KEY_COLUMNS = "columns"; //$NON-NLS-1$
    private static final String KEY_HIDDEN = "includeHidden"; //$NON-NLS-1$

    private static final int DEFAULT_LIMIT = 200;
    private static final int DEFAULT_ROWS = 50;
    private static final int MAX_LIMIT = 1000;

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Read a running 1C client as a user sees it: open windows, messages, the active form's elements with their " //$NON-NLS-1$
            + "names and values, or a table's rows. The client must be started by launch with automatedTestingMode " //$NON-NLS-1$
            + "'TESTCLIENT'. Operate it with client_ui_action."; //$NON-NLS-1$
    }

    @Override
    public String getInputSchema()
    {
        return JsonSchemaBuilder.object()
            .stringProperty(McpKeys.APPLICATION_ID,
                "Application of the running client, from debug_status. Optional while one client is running.") //$NON-NLS-1$
            .stringProperty(KEY_LAUNCH_CONFIGURATION_NAME,
                "Launch configuration of the running client; tells apart two clients of one application.") //$NON-NLS-1$
            .stringProperty(KEY_WINDOW, "Title of the window to read. Default: the active window.") //$NON-NLS-1$
            .stringProperty(KEY_TABLE, "Name of a form table: read its rows instead of the form's elements.") //$NON-NLS-1$
            .stringArrayProperty(KEY_COLUMNS, "With table: names of the column elements to read. Default: all visible.") //$NON-NLS-1$
            .booleanProperty(KEY_HIDDEN, "List hidden elements too (default false).") //$NON-NLS-1$
            .integerProperty(McpKeys.LIMIT, "Most elements (default 200) or table rows (default 50) to return.", 1, MAX_LIMIT) //$NON-NLS-1$
            .build();
    }

    @Override
    public String getOutputSchema()
    {
        return JsonSchemaBuilder.object()
            .booleanProperty("success", "Whether the client was read", true) //$NON-NLS-1$ //$NON-NLS-2$
            .stringProperty(KEY_WINDOW, "Title of the window that was read") //$NON-NLS-1$
            .stringProperty("activeWindow", "Title of the active window") //$NON-NLS-1$ //$NON-NLS-2$
            .objectArrayProperty("windows", "Open windows: title, main, active") //$NON-NLS-1$ //$NON-NLS-2$
            .stringArrayProperty("messages", "Messages to the user in the active window") //$NON-NLS-1$ //$NON-NLS-2$
            .objectProperty("dialog", "A question or warning that is active: title, texts, buttons") //$NON-NLS-1$ //$NON-NLS-2$
            .objectArrayProperty("items", "Element tree: type, name, title, kind, value, visible, enabled, items") //$NON-NLS-1$ //$NON-NLS-2$
            .stringArrayProperty(KEY_COLUMNS, "Columns that were read") //$NON-NLS-1$
            .objectArrayProperty("rows", "Table rows: cell text by column name") //$NON-NLS-1$ //$NON-NLS-2$
            .booleanProperty("truncated", "More elements or rows exist than limit allowed") //$NON-NLS-1$ //$NON-NLS-2$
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
        String table = blankToNull(JsonUtils.extractStringArgument(params, KEY_TABLE));
        List<String> columns = JsonArrayArguments.extractArrayArgument(params, KEY_COLUMNS);
        boolean hasColumns = columns != null && !columns.isEmpty();
        if (hasColumns && table == null)
        {
            return ToolResult.error("columns needs table: name the form table whose rows to read.").toJson(); //$NON-NLS-1$
        }
        int limit = JsonUtils.extractIntArgument(params, McpKeys.LIMIT, table == null ? DEFAULT_LIMIT : DEFAULT_ROWS);
        if (limit < 1 || limit > MAX_LIMIT)
        {
            return ToolResult.error("limit must be from 1 to " + MAX_LIMIT + ", got " + limit + ".").toJson(); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        }
        Map<String, Object> arguments = new LinkedHashMap<>();
        arguments.put("limit", limit); //$NON-NLS-1$
        arguments.put("hidden", JsonUtils.extractBooleanArgument(params, KEY_HIDDEN, false)); //$NON-NLS-1$
        // An absent key is Undefined for the manager's module; Gson would drop a null anyway.
        String window = blankToNull(JsonUtils.extractStringArgument(params, KEY_WINDOW));
        if (window != null) { arguments.put("window", window); } //$NON-NLS-1$
        if (table != null) { arguments.put("element", table); } //$NON-NLS-1$
        if (hasColumns) { arguments.put("columns", columns); } //$NON-NLS-1$
        RunningClients.Candidate client;
        try
        {
            client = RunningClients.choose(RunningClients.live(),
                blankToNull(JsonUtils.extractStringArgument(params, McpKeys.APPLICATION_ID)),
                blankToNull(JsonUtils.extractStringArgument(params, KEY_LAUNCH_CONFIGURATION_NAME)));
        }
        catch (IllegalStateException e)
        {
            return ToolResult.error(e.getMessage()).toJson();
        }
        String refusal = InfobaseDataGuard.refuse(client.launch());
        if (refusal != null)
        {
            return refusal;
        }
        return ClientUiAnswers.run(NAME, client.launch(), "read", arguments, ClientUi.BUDGET_MILLIS); //$NON-NLS-1$
    }

    private static String blankToNull(String value)
    {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
