// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.ToolsetState;
import com.ditrix.edt.mcp.server.tools.Toolsets;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Tests {@link ToolsetsTool}: the catalogue and what enable and disable change. */
public class ToolsetsToolTest
{
    private static String refused(Map<String, String> params)
    {
        String answer = new ToolsetsTool().execute(params);
        assertTrue(answer, ToolResult.isErrorPayload(answer));
        return answer;
    }

    @Before
    @After
    public void reset()
    {
        ToolsetState.current().reset();
    }

    private static JsonObject answered(Map<String, String> params)
    {
        String answer = new ToolsetsTool().execute(params);
        assertFalse(answer, ToolResult.isErrorPayload(answer));
        return JsonParser.parseString(answer).getAsJsonObject();
    }

    @Test
    public void theListNamesEveryToolsetAndTheUsersSetting()
    {
        assertEquals("toolsets", new ToolsetsTool().getName());
        JsonObject answer = answered(Map.of());
        assertEquals(answer, answered(Map.of("action", "list")));
        assertEquals(Toolsets.all().size(), answer.get("count").getAsInt());
        assertEquals(Toolsets.all().stream().map(toolset -> toolset.getId()).toList(), answer.getAsJsonArray("toolsets").asList()
            .stream().map(entry -> entry.getAsJsonObject().get("id").getAsString()).toList());
        assertEquals("Exactly one toolset cannot be hidden", 1, answer.getAsJsonArray("toolsets").asList().stream()
            .filter(entry -> entry.getAsJsonObject().get("alwaysVisible").getAsBoolean()).count());
        assertFalse(answer.get("progressiveDisclosure").getAsBoolean());
        String note = answer.get("note").getAsString();
        assertTrue(note, note.contains("Progressive disclosure is OFF") && note.contains("user's setting"));
    }

    @Test
    public void wrongArgumentsAreRefusedWithTheValidOnes()
    {
        assertTrue(refused(Map.of("action", "show")).contains("list, enable or disable"));
        assertTrue(refused(Map.of("toolsets", "[\"code\"]")).contains("action=enable"));
        String missing = refused(Map.of("action", "enable"));
        assertTrue(missing, missing.contains("toolsets is required") && missing.contains(Toolsets.CODE));
        String invalid = refused(Map.of("action", "enable", "toolsets", "no_such_toolset"));
        assertTrue(invalid, invalid.contains("no_such_toolset") && invalid.contains(Toolsets.CODE));
    }

    @Test
    public void enableAndDisableChangeTheState()
    {
        JsonObject enabled = answered(Map.of("action", "enable", "toolsets", "[\"code\",\"nope\"]"));
        assertEquals("[\"code\"]", enabled.get("applied").toString());
        assertEquals("[\"nope\"]", enabled.get("invalid").toString());
        assertTrue(ToolsetState.current().isVisible(Toolsets.CODE));

        answered(Map.of("action", "disable", "toolsets", Toolsets.CODE));
        assertFalse(ToolsetState.current().isVisible(Toolsets.CODE));
    }

    @Test
    public void theAlwaysVisibleToolsetIsIgnoredNotRefused()
    {
        JsonObject answer = answered(Map.of("action", "disable", "toolsets", Toolsets.ALWAYS_VISIBLE));
        assertEquals("[\"" + Toolsets.ALWAYS_VISIBLE + "\"]", answer.get("ignored").toString());
        assertTrue(ToolsetState.current().isVisible(Toolsets.ALWAYS_VISIBLE));
    }
}
