/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.preferences;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.ditrix.edt.mcp.server.tools.Toolsets;

/**
 * The sections of the Tools preference tab, whose tools can be enabled or disabled together.
 * The division itself is {@link Toolsets}, the same one the {@code toolsets} tool shows.
 */
public enum ToolGroup
{
    PROJECTS(Toolsets.PROJECTS),
    ERRORS(Toolsets.ERRORS),
    CODE(Toolsets.CODE),
    METADATA(Toolsets.METADATA),
    FORMS(Toolsets.FORMS),
    APPLICATIONS(Toolsets.APPLICATIONS),
    DEBUG(Toolsets.DEBUG),
    PERFORMANCE(Toolsets.PERFORMANCE),
    COMPARISON(Toolsets.COMPARISON),
    GIT(Toolsets.GIT);

    private final String id;
    private final String displayName;
    private final String description;
    private final List<String> toolNames;

    /** Reverse lookup: tool name -> group */
    private static final Map<String, ToolGroup> TOOL_TO_GROUP;

    static
    {
        Map<String, ToolGroup> map = new HashMap<>();
        for (ToolGroup group : values())
        {
            for (String toolName : group.toolNames)
            {
                map.put(toolName, group);
            }
        }
        TOOL_TO_GROUP = Collections.unmodifiableMap(map);
    }

    ToolGroup(String id)
    {
        Toolsets.Toolset section = Toolsets.get(id);
        this.id = id;
        this.displayName = section.getTitle();
        this.description = section.getDescription();
        this.toolNames = Toolsets.toolNamesOf(id);
    }

    /**
     * Returns the group identifier used in preference keys.
     */
    public String getId()
    {
        return id;
    }

    /**
     * Returns the human-readable group name for UI display.
     */
    public String getDisplayName()
    {
        return displayName;
    }

    /**
     * Returns the group description for tooltips.
     */
    public String getDescription()
    {
        return description;
    }

    /**
     * Returns the ordered list of tool names in this group.
     */
    public List<String> getToolNames()
    {
        return toolNames;
    }

    /**
     * Returns the group that contains the given tool, or null if not found.
     */
    public static ToolGroup getGroupForTool(String toolName)
    {
        return TOOL_TO_GROUP.get(toolName);
    }

    /**
     * Returns the total number of tools across all groups.
     */
    public static int getTotalToolCount()
    {
        return TOOL_TO_GROUP.size();
    }
}
