/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.ditrix.edt.mcp.server.execution.SseStreamRegistry;
import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.protocol.JsonArrayArguments;
import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.tools.ToolsetState;
import com.ditrix.edt.mcp.server.tools.Toolsets;
import com.ditrix.edt.mcp.server.tools.Toolsets.Toolset;
import com.ditrix.edt.mcp.server.utils.CurrentSession;

/**
 * Lists the tool sections (toolsets) and reveals or hides them for the calling client under progressive tool
 * disclosure.
 * <p>
 * When the visible set changes the server pushes {@code notifications/tools/list_changed} to that client's open
 * streams (capability {@code tools.listChanged}); a client without an open stream re-requests {@code tools/list}.
 * The {@link Toolsets#ALWAYS_VISIBLE} section holds this tool and cannot be toggled. When progressive disclosure is
 * off the full tool list is already exposed, so a change is recorded but has no effect until the preference is on.
 */
public class ToolsetsTool implements IMcpTool
{
    public static final String NAME = "toolsets"; //$NON-NLS-1$

    private static final String KEY_ACTION = "action"; //$NON-NLS-1$
    private static final String KEY_TOOLSETS = "toolsets"; //$NON-NLS-1$
    private static final String LIST = "list"; //$NON-NLS-1$
    private static final String ENABLE = "enable"; //$NON-NLS-1$
    private static final String DISABLE = "disable"; //$NON-NLS-1$

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Discover the groups of MCP tools and make them visible or hide them. Parameters and examples: " //$NON-NLS-1$
            + "get_tool_guide('toolsets')."; //$NON-NLS-1$
    }

    @Override
    public ResponseType getResponseType()
    {
        return ResponseType.JSON;
    }

    @Override
    public String getInputSchema()
    {
        return JsonSchemaBuilder.object()
            .enumProperty(KEY_ACTION, "list (default) reads; enable reveals and disable hides the given toolsets.", //$NON-NLS-1$
                LIST, ENABLE, DISABLE)
            .stringArrayProperty(KEY_TOOLSETS,
                "Toolset ids for enable or disable, e.g. [\"code\",\"debug\"].") //$NON-NLS-1$
            .build();
    }

    @Override
    public String getOutputSchema()
    {
        return JsonSchemaBuilder.object()
            .booleanProperty("success", "Whether the operation succeeded", true) //$NON-NLS-1$ //$NON-NLS-2$
            .stringProperty(KEY_ACTION, "The action performed") //$NON-NLS-1$
            .booleanProperty("progressiveDisclosure", "Whether progressive disclosure is currently on") //$NON-NLS-1$ //$NON-NLS-2$
            .integerProperty("count", "list: number of toolsets") //$NON-NLS-1$ //$NON-NLS-2$
            .objectArrayProperty(KEY_TOOLSETS,
                "list: the toolsets (id, title, description, tools, toolCount, visible, alwaysVisible)") //$NON-NLS-1$
            .stringArrayProperty("applied", "enable/disable: toolset ids the change was applied to") //$NON-NLS-1$ //$NON-NLS-2$
            .stringArrayProperty("invalid", "enable/disable: requested ids that are not valid toolsets") //$NON-NLS-1$ //$NON-NLS-2$
            .stringArrayProperty("ignored", "enable/disable: requested ids that are always visible") //$NON-NLS-1$ //$NON-NLS-2$
            .stringArrayProperty("visibleToolsets", "enable/disable: toolset ids visible in tools/list afterwards") //$NON-NLS-1$ //$NON-NLS-2$
            .stringProperty("note", "Human-readable next step") //$NON-NLS-1$ //$NON-NLS-2$
            .build();
    }

    @Override
    public String execute(Map<String, String> params)
    {
        try
        {
            String action = JsonUtils.extractStringArgument(params, KEY_ACTION);
            List<String> requested = JsonArrayArguments.extractArrayArgument(params, KEY_TOOLSETS);
            if (action == null || LIST.equals(action))
            {
                return requested == null || requested.isEmpty() ? list()
                    : ToolResult.error("toolsets is for action=enable or action=disable. Pass one of them, " //$NON-NLS-1$
                        + "or omit toolsets to list all of them.").toJson(); //$NON-NLS-1$
            }
            if (!ENABLE.equals(action) && !DISABLE.equals(action))
            {
                return ToolResult.error("Unknown action '" + action + "'. Use list, enable or disable.").toJson(); //$NON-NLS-1$ //$NON-NLS-2$
            }
            if (requested == null || requested.isEmpty())
            {
                return ToolResult.error("toolsets is required for action=" + action //$NON-NLS-1$
                    + ": one or more toolset ids, e.g. [\"code\",\"debug\"]. Valid ids: " + ids() + '.').toJson(); //$NON-NLS-1$
            }
            return change(requested, DISABLE.equals(action));
        }
        catch (Exception e)
        {
            Log.error("Error in toolsets", e); //$NON-NLS-1$
            return ToolResult.error(e.getMessage()).toJson();
        }
    }

    private static String list()
    {
        boolean pd = Toolsets.isProgressiveDisclosureEnabled();
        ToolsetState state = ToolsetState.current();
        List<Map<String, Object>> toolsets = new ArrayList<>();
        for (Toolset ts : Toolsets.all())
        {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("id", ts.getId()); //$NON-NLS-1$
            entry.put("title", ts.getTitle()); //$NON-NLS-1$
            entry.put("description", ts.getDescription()); //$NON-NLS-1$
            List<String> names = Toolsets.toolNamesOf(ts.getId());
            entry.put("toolCount", names.size()); //$NON-NLS-1$
            entry.put("tools", names); //$NON-NLS-1$
            // When disclosure is off, the full list is exposed, so every toolset is visible.
            entry.put("visible", !pd || state.isVisible(ts.getId())); //$NON-NLS-1$
            entry.put("alwaysVisible", Toolsets.ALWAYS_VISIBLE.equals(ts.getId())); //$NON-NLS-1$
            toolsets.add(entry);
        }
        return ToolResult.success()
            .put(KEY_ACTION, LIST)
            .put("progressiveDisclosure", pd) //$NON-NLS-1$
            .put(KEY_TOOLSETS, toolsets)
            .put("count", toolsets.size()) //$NON-NLS-1$
            .put("note", pd //$NON-NLS-1$
                ? "Progressive disclosure is ON: only the '" + Toolsets.ALWAYS_VISIBLE + "' toolset and the ones you " //$NON-NLS-1$ //$NON-NLS-2$
                    + "enable appear in tools/list. Call toolsets(action='enable', toolsets=[...]), then re-request " //$NON-NLS-1$
                    + "tools/list." //$NON-NLS-1$
                : "Progressive disclosure is OFF: every tool is already listed, nothing to reveal. It is the " //$NON-NLS-1$
                    + "user's setting: Window → Preferences → MCP Server → Tools → Progressive disclosure.") //$NON-NLS-1$
            .toJson();
    }

    private static String change(List<String> requested, boolean disable)
    {
        ToolsetState state = ToolsetState.current();
        List<String> applied = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        List<String> ignored = new ArrayList<>();
        categorizeToolsets(requested, disable, state, applied, invalid, ignored);

        if (applied.isEmpty() && ignored.isEmpty())
        {
            return ToolResult.error("No valid toolsets in " + invalid + ". Valid ids: " + ids() + '.').toJson(); //$NON-NLS-1$ //$NON-NLS-2$
        }

        boolean pd = Toolsets.isProgressiveDisclosureEnabled();
        ToolResult result = ToolResult.success().put(KEY_ACTION, disable ? DISABLE : ENABLE).put("applied", applied); //$NON-NLS-1$
        if (!invalid.isEmpty())
        {
            result.put("invalid", invalid); //$NON-NLS-1$
        }
        if (!ignored.isEmpty())
        {
            result.put("ignored", ignored); //$NON-NLS-1$
        }
        result.put("progressiveDisclosure", pd); //$NON-NLS-1$
        result.put("visibleToolsets", collectVisibleToolsets(pd, state)); //$NON-NLS-1$
        result.put("note", pd //$NON-NLS-1$
            ? "Re-request tools/list to see the updated tool set." //$NON-NLS-1$
            : "Progressive disclosure is OFF, so tools/list already exposes every tool; this change " //$NON-NLS-1$
                + "takes effect only if the user turns it on: Window → Preferences → MCP Server → Tools " //$NON-NLS-1$
                + "→ Progressive disclosure."); //$NON-NLS-1$

        // A client without an open stream relies on the pull path (the note tells it to re-list).
        if (pd && !applied.isEmpty())
        {
            SseStreamRegistry.getInstance().notifyToolsListChanged(CurrentSession.get());
        }
        return result.toJson();
    }

    private static String ids()
    {
        return String.join(", ", Toolsets.all().stream().map(Toolset::getId).toList()); //$NON-NLS-1$
    }

    /** Sorts each requested id into one of the three lists, in request order, and applies the valid ones. */
    private static void categorizeToolsets(List<String> requested, boolean disable, ToolsetState state,
        List<String> applied, List<String> invalid, List<String> ignored)
    {
        for (String raw : requested)
        {
            String id = raw == null ? "" : raw.trim(); //$NON-NLS-1$
            if (id.isEmpty())
            {
                continue;
            }
            if (!Toolsets.exists(id))
            {
                invalid.add(id);
            }
            else if (Toolsets.ALWAYS_VISIBLE.equals(id))
            {
                // Toggling it is meaningless, not an error.
                ignored.add(id);
            }
            else
            {
                if (disable)
                {
                    state.disable(id);
                }
                else
                {
                    state.enable(id);
                }
                applied.add(id);
            }
        }
    }

    private static List<String> collectVisibleToolsets(boolean pd, ToolsetState state)
    {
        List<String> visible = new ArrayList<>();
        for (Toolset ts : Toolsets.all())
        {
            if (!pd || state.isVisible(ts.getId()))
            {
                visible.add(ts.getId());
            }
        }
        return visible;
    }
}
