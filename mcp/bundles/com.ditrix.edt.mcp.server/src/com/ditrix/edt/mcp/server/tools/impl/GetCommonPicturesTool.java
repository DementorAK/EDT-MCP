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
import com.ditrix.edt.mcp.server.tools.pictures.CommonPictureExport;
import com.ditrix.edt.mcp.server.tools.pictures.CommonPictureList;

/**
 * The common pictures of a configuration ({@link CommonPictureList}, Markdown), or the variants and the image of one
 * ({@link CommonPictureExport}, JSON).
 */
public class GetCommonPicturesTool implements IMcpTool
{
    public static final String NAME = "get_common_pictures"; //$NON-NLS-1$

    private static final String KEY_FQN = "fqn"; //$NON-NLS-1$
    private static final String KEY_VARIANT = "variant"; //$NON-NLS-1$
    private static final String KEY_LANGUAGE = "language"; //$NON-NLS-1$

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Inventory the common pictures of a 1C configuration, or inspect one and extract its image. " //$NON-NLS-1$
            + "Parameters and examples: get_tool_guide('get_common_pictures')."; //$NON-NLS-1$
    }

    @Override
    public String getInputSchema()
    {
        return JsonSchemaBuilder.object()
            .stringProperty(McpKeys.PROJECT_NAME, "EDT project name (required)", true) //$NON-NLS-1$
            .stringProperty(KEY_FQN, "Inspect this picture, e.g. 'CommonPicture.МояКартинка' (Russian type token " //$NON-NLS-1$
                + "ОбщаяКартинка accepted); omit to list the pictures") //$NON-NLS-1$
            .stringProperty(KEY_VARIANT, "With fqn: which variant to decode to PNG: 'best' (the best raster variant), " //$NON-NLS-1$
                + "'svg' (the vector variant, rasterized), or an exact variant/entry name from the 'variants' list. " //$NON-NLS-1$
                + "Omit it to return the inventory only (no image bytes).") //$NON-NLS-1$
            .stringProperty(KEY_LANGUAGE,
                "List: synonym language code, e.g. 'en'/'ru' (default: configuration default)") //$NON-NLS-1$
            .integerProperty(McpKeys.LIMIT, "List: max pictures listed (default 100, max 1000)") //$NON-NLS-1$
            .build();
    }

    /** One picture is answered in JSON, the list in Markdown. */
    @Override
    public ResponseType getResponseType(Map<String, String> params)
    {
        return pictureOf(params) == null ? ResponseType.MARKDOWN : ResponseType.JSON;
    }

    @Override
    public String getResultFileName(Map<String, String> params)
    {
        String projectName = JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME);
        return projectName != null && !projectName.isEmpty()
            ? "common-pictures-" + projectName.toLowerCase(Locale.ROOT) + ".md" : "common-pictures.md"; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Override
    public String execute(Map<String, String> params)
    {
        if (pictureOf(params) == null)
        {
            return JsonUtils.extractStringArgument(params, KEY_VARIANT) == null ? new CommonPictureList().execute(params)
                : ToolResult.error("variant needs fqn: pass the picture to decode, e.g. fqn='CommonPicture.Name', or " //$NON-NLS-1$
                    + "omit variant to list the pictures.").toJson(); //$NON-NLS-1$
        }
        for (String listOnly : List.of(KEY_LANGUAGE, McpKeys.LIMIT))
        {
            if (JsonUtils.extractStringArgument(params, listOnly) != null)
            {
                return ToolResult.error(listOnly + " applies to the list of pictures, not to one picture. Omit " //$NON-NLS-1$
                    + listOnly + ", or omit fqn to list the pictures.").toJson(); //$NON-NLS-1$
            }
        }
        return new CommonPictureExport().execute(params);
    }

    private static String pictureOf(Map<String, String> params)
    {
        String fqn = JsonUtils.extractStringArgument(params, KEY_FQN);
        return fqn == null || fqn.isBlank() ? null : fqn;
    }
}
