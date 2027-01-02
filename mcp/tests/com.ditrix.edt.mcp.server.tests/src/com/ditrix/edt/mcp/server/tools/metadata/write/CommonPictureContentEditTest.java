/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.metadata.write;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import com._1c.g5.v8.dt.metadata.mdclass.MdClassFactory;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** The shape of a {@code content} request; the write itself is covered by the e2e suite. */
public class CommonPictureContentEditTest
{
    private static final String FQN = "CommonPicture.Logo";

    @Test
    public void testTheTwoShapesAreAccepted()
    {
        assertNull(CommonPictureContentEdit.refusal(content("{file:'root/a.png'}"), false, FQN));
        assertNull(CommonPictureContentEdit.refusal(content("{clear:true}"), false, FQN));
    }

    @Test
    public void testAnyOtherShapeIsRefused()
    {
        for (String value : new String[] { "{}", "{clear:false}", "{file:1}", "{file:'a',clear:true}", "'root/a.png'",
            "null" })
        {
            String refusal = CommonPictureContentEdit.refusal(content(value), false, FQN);
            assertNotNull(value, refusal);
            assertTrue(refusal, refusal.contains("{file:'<root>/<path>'}"));
        }
    }

    @Test
    public void testAnAdoptedPictureAndAMixedCallAreRefused()
    {
        List<JsonObject> request = content("{clear:true}");
        assertTrue(CommonPictureContentEdit.refusal(request, true, FQN).contains("adopted"));
        request.add(JsonParser.parseString("{name:'comment',value:'x'}").getAsJsonObject());
        assertTrue(CommonPictureContentEdit.refusal(request, false, FQN).contains("separately"));
    }

    @Test
    public void testOnlyTheContentOfACommonPictureIsTaken()
    {
        var picture = MdClassFactory.eINSTANCE.createCommonPicture();
        assertNotNull(CommonPictureContentEdit.plan(null, FQN, picture, content("{}")));
        assertNull(CommonPictureContentEdit.plan(null, FQN, picture,
            List.of(JsonParser.parseString("{name:'comment',value:'x'}").getAsJsonObject())));
        assertNull(CommonPictureContentEdit.plan(null, "Catalog.A", MdClassFactory.eINSTANCE.createCatalog(),
            content("{}")));
    }

    private static List<JsonObject> content(String value)
    {
        List<JsonObject> request = new ArrayList<>();
        request.add(JsonParser.parseString("{name:'content',value:" + value + "}").getAsJsonObject());
        return request;
    }
}
