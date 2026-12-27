// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash
package com.ditrix.edt.mcp.server.tools.impl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.utils.BslModuleText;
import com.ditrix.edt.mcp.server.utils.ModuleAddressAnswer;
import com.ditrix.edt.mcp.server.utils.ModuleAddressArguments;
import com.ditrix.edt.mcp.server.utils.ModuleAddressSchema;
import com.ditrix.edt.mcp.server.utils.ProjectContext;

/**
 * Sets or removes a navigation bookmark on a line of a BSL module, the writing counterpart of {@link GetMarkersTool}.
 *
 * <p>A bookmark belongs to the workspace, not to the module: the file is not changed. One line keeps one bookmark, so
 * setting it again replaces the text. Task markers are not written here - EDT derives them from the comments.</p>
 */
public class SetMarkersTool implements IMcpTool
{
    public static final String NAME = "set_markers"; //$NON-NLS-1$

    private static final String KEY_ACTION = "action"; //$NON-NLS-1$
    private static final String KEY_LINE = "lineNumber"; //$NON-NLS-1$
    private static final String KEY_TEXT = "text"; //$NON-NLS-1$
    private static final String KEY_CHANGED = "changed"; //$NON-NLS-1$
    private static final String SET = "set"; //$NON-NLS-1$
    private static final String REMOVE = "remove"; //$NON-NLS-1$

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Set or remove a bookmark with a text on a line of a BSL module; the module itself is not changed. " //$NON-NLS-1$
            + "Parameters and examples: get_tool_guide('set_markers')."; //$NON-NLS-1$
    }

    @Override
    public String getInputSchema()
    {
        return ModuleAddressSchema.addModule(JsonSchemaBuilder.object()
            .stringProperty(McpKeys.PROJECT_NAME, "EDT project name (required)", true), true) //$NON-NLS-1$
            .integerProperty(KEY_LINE, "Module line, 1-based", true) //$NON-NLS-1$
            .enumProperty(KEY_ACTION, "set (default) creates the bookmark or replaces its text; remove deletes the " //$NON-NLS-1$
                + "bookmarks of the line", SET, REMOVE) //$NON-NLS-1$
            .stringProperty(KEY_TEXT, "Bookmark text; required for action=set") //$NON-NLS-1$
            .build();
    }

    @Override
    public String getOutputSchema()
    {
        return ModuleAddressSchema.addAnswerFields(JsonSchemaBuilder.object()
            .booleanProperty("success", "Whether the operation succeeded", true) //$NON-NLS-1$ //$NON-NLS-2$
            .stringProperty(KEY_ACTION, "created, updated or removed; unchanged when there was nothing to do") //$NON-NLS-1$
            .stringProperty(McpKeys.PROJECT_NAME, "EDT project name") //$NON-NLS-1$
            .integerProperty(KEY_LINE, "The line of the bookmark") //$NON-NLS-1$
            .stringProperty(KEY_TEXT, "The text of the bookmark after action=set") //$NON-NLS-1$
            .integerProperty(KEY_CHANGED, "How many bookmarks were created, updated or removed")) //$NON-NLS-1$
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
        String err = JsonUtils.requireArguments(params, McpKeys.PROJECT_NAME, McpKeys.FQN, KEY_LINE);
        if (err != null)
        {
            return err;
        }
        String action = JsonUtils.extractStringArgument(params, KEY_ACTION);
        boolean remove = REMOVE.equals(action);
        if (action != null && !remove && !SET.equals(action))
        {
            return ToolResult.error("Unknown action '" + action + "'. Use 'set' or 'remove'.").toJson(); //$NON-NLS-1$ //$NON-NLS-2$
        }
        String text = JsonUtils.extractStringArgument(params, KEY_TEXT);
        if (!remove && (text == null || text.isBlank()))
        {
            return ToolResult.error("text is required for action=set: what the bookmark says.").toJson(); //$NON-NLS-1$
        }
        if (remove && text != null)
        {
            return ToolResult.error("text applies to action=set. Omit it: action=remove deletes every bookmark of the " //$NON-NLS-1$
                + "line.").toJson(); //$NON-NLS-1$
        }
        String projectName = JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME);
        ModuleAddressArguments.Outcome target = ModuleAddressArguments.read(params, ProjectContext.of(projectName),
            ModuleAddressArguments.Need.EXISTING_FILE);
        if (!target.ok())
        {
            return target.errorJson();
        }
        IFile file = target.module().file();
        try
        {
            int line = JsonUtils.extractIntArgument(params, KEY_LINE, -1);
            int total = BslModuleText.readFileLines(file).size();
            if (line < 1 || line > total && !remove)
            {
                return ToolResult.error("lineNumber " + params.get(KEY_LINE) + " is outside the module, which has " + total //$NON-NLS-1$ //$NON-NLS-2$
                    + " lines. Pass a 1-based line of the module.").toJson(); //$NON-NLS-1$
            }
            ToolResult result = remove ? remove(file, line) : set(file, line, text.trim());
            result.put(McpKeys.PROJECT_NAME, projectName);
            ModuleAddressAnswer.of(target.module().address()).toMap().forEach(result::put);
            return result.put(KEY_LINE, line).toJson();
        }
        catch (Exception e)
        {
            Log.error("Error in set_markers", e); //$NON-NLS-1$
            return ToolResult.error("Could not change the bookmark: " + e.getMessage() //$NON-NLS-1$
                + ". Check the bookmarks of the module with get_markers.").toJson(); //$NON-NLS-1$
        }
    }

    /** Creates the bookmark of the line, or gives the existing one the text. */
    static ToolResult set(IFile file, int line, String text) throws CoreException
    {
        List<IMarker> existing = bookmarks(file, line);
        String action = "unchanged"; //$NON-NLS-1$
        int changed = 0;
        if (existing.isEmpty())
        {
            file.createMarker(IMarker.BOOKMARK, Map.of(IMarker.LINE_NUMBER, Integer.valueOf(line), IMarker.MESSAGE, text,
                IMarker.USER_EDITABLE, Boolean.TRUE));
            action = "created"; //$NON-NLS-1$
            changed = 1;
        }
        else if (!text.equals(existing.get(0).getAttribute(IMarker.MESSAGE, ""))) //$NON-NLS-1$
        {
            existing.get(0).setAttribute(IMarker.MESSAGE, text);
            action = "updated"; //$NON-NLS-1$
            changed = 1;
        }
        return ToolResult.success().put(KEY_ACTION, action).put(KEY_CHANGED, changed).put(KEY_TEXT, text);
    }

    /** Deletes every bookmark of the line. */
    static ToolResult remove(IFile file, int line) throws CoreException
    {
        List<IMarker> existing = bookmarks(file, line);
        for (IMarker marker : existing)
        {
            marker.delete();
        }
        return ToolResult.success().put(KEY_ACTION, existing.isEmpty() ? "unchanged" : "removed") //$NON-NLS-1$ //$NON-NLS-2$
            .put(KEY_CHANGED, existing.size());
    }

    private static List<IMarker> bookmarks(IFile file, int line) throws CoreException
    {
        List<IMarker> found = new ArrayList<>();
        for (IMarker marker : file.findMarkers(IMarker.BOOKMARK, true, IResource.DEPTH_ZERO))
        {
            if (marker.getAttribute(IMarker.LINE_NUMBER, -1) == line)
            {
                found.add(marker);
            }
        }
        return found;
    }
}
