// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IMarker;
import org.junit.Test;

import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Tests the arguments of {@link SetMarkersTool} and what it does to the bookmarks of a line. */
public class SetMarkersToolTest
{
    private static String refused(Map<String, String> params)
    {
        String answer = new SetMarkersTool().execute(params);
        assertTrue(answer, ToolResult.isErrorPayload(answer));
        return answer;
    }

    private static Map<String, String> params(String... more)
    {
        Map<String, String> result =
            new HashMap<>(Map.of("projectName", "Demo", "fqn", "CommonModule.Common", "lineNumber", "3"));
        for (int i = 0; i < more.length; i += 2)
        {
            result.put(more[i], more[i + 1]);
        }
        return result;
    }

    private static IMarker bookmark(int line, String text)
    {
        IMarker marker = mock(IMarker.class);
        when(marker.getAttribute(eq(IMarker.LINE_NUMBER), anyInt())).thenReturn(line);
        when(marker.getAttribute(eq(IMarker.MESSAGE), anyString())).thenReturn(text);
        return marker;
    }

    private static IFile fileWith(IMarker... markers) throws Exception
    {
        IFile file = mock(IFile.class);
        when(file.findMarkers(eq(IMarker.BOOKMARK), anyBoolean(), anyInt())).thenReturn(markers);
        return file;
    }

    private static JsonObject json(ToolResult result)
    {
        return JsonParser.parseString(result.toJson()).getAsJsonObject();
    }

    @Test
    public void theArgumentsAreCheckedBeforeTheProject()
    {
        assertEquals("set_markers", new SetMarkersTool().getName());
        assertTrue(refused(Map.of("projectName", "Demo", "fqn", "CommonModule.Common")).contains("lineNumber"));
        assertTrue(refused(params()).contains("text is required"));
        assertTrue(refused(params("text", " ")).contains("text is required"));
        assertTrue(refused(params("action", "remove", "text", "x")).contains("Omit it"));
        assertTrue(refused(params("action", "drop", "text", "x")).contains("drop"));
    }

    @Test
    public void aLineWithoutABookmarkGetsOne() throws Exception
    {
        IFile file = fileWith(bookmark(7, "Other"));
        JsonObject answer = json(SetMarkersTool.set(file, 3, "Check this"));
        assertEquals("created", answer.get("action").getAsString());
        assertEquals(1, answer.get("changed").getAsInt());
        verify(file).createMarker(IMarker.BOOKMARK,
            Map.of(IMarker.LINE_NUMBER, 3, IMarker.MESSAGE, "Check this", IMarker.USER_EDITABLE, true));
    }

    @Test
    public void anExistingBookmarkGetsTheNewTextAndTheSameTextChangesNothing() throws Exception
    {
        IMarker marker = bookmark(3, "Old");
        IFile file = fileWith(marker);
        assertEquals("updated", json(SetMarkersTool.set(file, 3, "New")).get("action").getAsString());
        verify(marker).setAttribute(IMarker.MESSAGE, "New");
        JsonObject same = json(SetMarkersTool.set(file, 3, "Old"));
        assertEquals("unchanged", same.get("action").getAsString());
        assertEquals(0, same.get("changed").getAsInt());
        verify(file, never()).createMarker(any(), anyMap());
    }

    @Test
    public void removeDeletesOnlyTheBookmarksOfTheLine() throws Exception
    {
        IMarker first = bookmark(3, "A");
        IMarker second = bookmark(3, "B");
        IMarker other = bookmark(4, "C");
        JsonObject answer = json(SetMarkersTool.remove(fileWith(first, other, second), 3));
        assertEquals("removed", answer.get("action").getAsString());
        assertEquals(2, answer.get("changed").getAsInt());
        verify(first).delete();
        verify(second).delete();
        verify(other, never()).delete();
        assertEquals("unchanged", json(SetMarkersTool.remove(fileWith(other), 3)).get("action").getAsString());
    }
}
