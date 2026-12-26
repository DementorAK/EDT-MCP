// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.protocol.ToolResult;

/** Tests how {@link GetProjectErrorsTool} chooses between the list and the counts. */
public class GetProjectErrorsGroupByTest
{
    private static String refused(Map<String, String> params)
    {
        String answer = new GetProjectErrorsTool().execute(params);
        assertTrue(answer, ToolResult.isErrorPayload(answer));
        return answer;
    }

    @Test
    public void theSchemaDeclaresBothForms()
    {
        String schema = new GetProjectErrorsTool().getInputSchema();
        assertEquals("get_project_errors", new GetProjectErrorsTool().getName());
        assertTrue(schema, schema.contains("\"groupBy\"") && schema.contains("\"top\"") && schema.contains("\"limit\""));
        assertTrue(schema, schema.contains("[\"project\",\"check\",\"module\",\"object\"]"));
    }

    @Test
    public void listParametersAreRefusedWithGroupBy()
    {
        for (String name : new String[] { "objects", "objectFqns", "limit", "offset", "responseFormat" })
        {
            String answer = refused(Map.of("groupBy", "check", name, "1"));
            assertTrue(answer, answer.contains("Omit " + name) && answer.contains("omit groupBy"));
        }
    }

    @Test
    public void topNeedsGroupBy()
    {
        assertTrue(refused(Map.of("top", "5")).contains("top applies only with groupBy"));
        assertTrue(refused(Map.of("top", "5", "groupBy", " ")).contains("top applies only with groupBy"));
    }

    @Test
    public void anUnknownGroupingIsRefusedByName()
    {
        assertTrue(refused(Map.of("groupBy", "author")).contains("author"));
    }
}
