// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash
package com.ditrix.edt.mcp.server.tools.impl;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.tools.subsystems.SubsystemContent;
import com.ditrix.edt.mcp.server.tools.subsystems.SubsystemList;

/** The subsystem tree of a configuration ({@link SubsystemList}), or one subsystem's content ({@link SubsystemContent}). */
public class GetSubsystemsTool implements IMcpTool
{
    public static final String NAME = "get_subsystems"; //$NON-NLS-1$

    private static final String KEY_SUBSYSTEM_FQN = "subsystemFqn"; //$NON-NLS-1$
    private static final String KEY_NAME_FILTER = "nameFilter"; //$NON-NLS-1$
    private static final String KEY_OFFSET = "offset"; //$NON-NLS-1$

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Discover the subsystem hierarchy of a 1C configuration, or the metadata objects of one subsystem. " //$NON-NLS-1$
            + "Parameters and examples: get_tool_guide('get_subsystems')."; //$NON-NLS-1$
    }

    @Override
    public String getInputSchema()
    {
        return JsonSchemaBuilder.object()
            .stringProperty(McpKeys.PROJECT_NAME, "EDT project name (required)", true) //$NON-NLS-1$
            .stringProperty(KEY_SUBSYSTEM_FQN, "Return the content of this subsystem, e.g. " //$NON-NLS-1$
                + "'Subsystem.Sales.Subsystem.Orders'; omit to list the subsystems") //$NON-NLS-1$
            .booleanProperty("recursive", "Include nested subsystems (default: true for the list, false for " //$NON-NLS-1$ //$NON-NLS-2$
                + "subsystemFqn)") //$NON-NLS-1$
            .stringProperty(KEY_NAME_FILTER, "List: case-insensitive partial match on Name only (not Synonym)") //$NON-NLS-1$
            .integerProperty(KEY_OFFSET, "List: rows to skip after filtering (default 0)") //$NON-NLS-1$
            .integerProperty(McpKeys.LIMIT, "List: max results (default from preferences: 100, max 1000)") //$NON-NLS-1$
            .stringProperty("language", //$NON-NLS-1$
                "Synonym language code, e.g. 'en'/'ru' (default: configuration default)") //$NON-NLS-1$
            .build();
    }

    @Override
    public ResponseType getResponseType()
    {
        return ResponseType.MARKDOWN;
    }

    @Override
    public String getResultFileName(Map<String, String> params)
    {
        String fqn = subsystemOf(params);
        if (fqn != null)
        {
            return "subsystem-" + fqn.replace('.', '-').toLowerCase(Locale.ROOT) + ".md"; //$NON-NLS-1$ //$NON-NLS-2$
        }
        String projectName = JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME);
        return projectName != null && !projectName.isEmpty()
            ? "subsystems-" + projectName.toLowerCase(Locale.ROOT) + ".md" : "subsystems.md"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Override
    public String execute(Map<String, String> params)
    {
        if (subsystemOf(params) == null)
        {
            return new SubsystemList().execute(params);
        }
        for (String listOnly : List.of(KEY_NAME_FILTER, KEY_OFFSET, McpKeys.LIMIT))
        {
            if (JsonUtils.extractStringArgument(params, listOnly) != null)
            {
                return ToolResult.error(listOnly + " applies to the list of subsystems, not to the content of one. " //$NON-NLS-1$
                    + "Omit " + listOnly + ", or omit subsystemFqn to list the subsystems.").toJson(); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }
        return new SubsystemContent().execute(params);
    }

    private static String subsystemOf(Map<String, String> params)
    {
        String fqn = JsonUtils.extractStringArgument(params, KEY_SUBSYSTEM_FQN);
        return fqn == null || fqn.isBlank() ? null : fqn;
    }
}
