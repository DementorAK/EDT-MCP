// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.IMcpTool.ResponseType;

/** Tests how {@link GetCommonPicturesTool} chooses between the list and one picture. */
public class GetCommonPicturesToolTest
{
    private static String refused(Map<String, String> params)
    {
        String answer = new GetCommonPicturesTool().execute(params);
        assertTrue(answer, ToolResult.isErrorPayload(answer));
        return answer;
    }

    @Test
    public void theListIsMarkdownAndOnePictureIsJson()
    {
        GetCommonPicturesTool tool = new GetCommonPicturesTool();
        assertEquals("get_common_pictures", tool.getName());
        assertEquals(ResponseType.MARKDOWN, tool.getResponseType(Map.of("projectName", "Demo")));
        assertEquals(ResponseType.MARKDOWN, tool.getResponseType(Map.of("projectName", "Demo", "fqn", " ")));
        assertEquals(ResponseType.JSON, tool.getResponseType(Map.of("fqn", "CommonPicture.Logo")));
    }

    @Test
    public void aProjectIsRequiredInBothForms()
    {
        assertTrue(refused(Map.of()).contains("projectName is required"));
        assertTrue(refused(Map.of("fqn", "CommonPicture.Logo")).contains("projectName is required"));
    }

    @Test
    public void aVariantNeedsAPicture()
    {
        assertTrue(refused(Map.of("projectName", "Demo", "variant", "best")).contains("variant needs fqn"));
    }

    @Test
    public void listParametersAreRefusedForOnePicture()
    {
        for (String name : new String[] { "language", "limit" })
        {
            String answer = refused(Map.of("projectName", "Demo", "fqn", "CommonPicture.Logo", name, "1"));
            assertTrue(answer, answer.contains("Omit " + name));
        }
    }
}
