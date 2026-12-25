// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.tools.IMcpTool.ResponseType;
import com.ditrix.edt.mcp.server.tools.impl.ClientUiActionTool.Action;
import com.ditrix.edt.mcp.server.utils.ConsentPreview;
import com.ditrix.edt.mcp.server.utils.DestructiveConsentGate;
import com.ditrix.edt.mcp.server.utils.clientwindow.RunningClients;

/** Contract, argument checks and what the user is asked; the action needs a running client. */
public class ClientUiActionToolTest
{
    private final ClientUiActionTool tool = new ClientUiActionTool();

    @Test public void contract()
    {
        assertEquals("client_ui_action", tool.getName());
        assertEquals(ResponseType.JSON, tool.getResponseType());
        assertTrue(tool.returnsInfobaseData());
        assertTrue(DestructiveConsentGate.GATED_TOOLS.contains(tool.getName()));
        String schema = tool.getInputSchema();
        for (String name : List.of("applicationId", "launchConfigurationName", "action", "window", "element", "title", "value",
            "row", "link"))
        {
            assertTrue(name, schema.contains('"' + name + '"'));
            assertTrue(name, tool.getGuide().contains('`' + name + '`'));
        }
        assertTrue(schema, schema.contains("\"required\":[\"action\"]"));
        for (String action : Action.tokens())
        {
            assertTrue(action, schema.contains('"' + action + '"'));
            assertTrue(action, tool.getGuide().contains('`' + action + '`'));
        }
        assertTrue(tool.getOutputSchema().contains("\"dialog\""));
    }

    private static String refusal(String action, Map<String, Object> given)
    {
        return assertThrows(IllegalArgumentException.class, () -> ClientUiActionTool.check(action, given)).getMessage();
    }

    @Test public void theArgumentsMustFitTheAction()
    {
        assertTrue(refusal("press", Map.of()).contains("click"));
        assertTrue(refusal("click", Map.of()).contains("element or title"));
        assertTrue(refusal("input", Map.of("element", "Price")).contains("value"));
        assertTrue(refusal("click", Map.of("element", "Save", "value", "1")).contains("does not take value"));
        assertTrue(refusal("click", Map.of("element", "Save", "title", "Save")).contains("not both"));
        assertTrue(refusal("goToRow", Map.of("element", "List")).contains("row"));
        assertTrue(refusal("open", Map.of("link", "e1cib/list/Catalog.Goods", "window", "Goods")).contains("window"));
        assertTrue(refusal("endEditRow", Map.of("element", "List", "value", "ok")).contains("cancel"));
    }

    @Test public void onlyLinksInsideTheInfobaseAreOpened()
    {
        for (String link : List.of("https://example.com", "file:///c:/x", "e1c://server/base"))
        {
            assertTrue(link, refusal("open", Map.of("link", link)).contains("e1cib/"));
        }
        assertEquals(Action.OPEN, ClientUiActionTool.check("open", Map.of("link", "e1cib/list/Catalog.Goods")));
    }

    @Test public void fittingArgumentsAreAccepted()
    {
        assertEquals(Action.CLICK, ClientUiActionTool.check("click", Map.of("title", "OK", "window", "Question")));
        assertEquals(Action.INPUT, ClientUiActionTool.check("input", Map.of("element", "Name", "value", "")));
        assertEquals(Action.OPEN_ROW, ClientUiActionTool.check("openRow", Map.of("element", "List", "row", Map.of("Name", "A"))));
        assertEquals(Action.END_EDIT_ROW, ClientUiActionTool.check("endEditRow", Map.of("element", "List", "value", "cancel")));
        assertEquals(Action.CLOSE, ClientUiActionTool.check("close", Map.of()));
    }

    @Test public void theRowIsAnObjectOfTexts()
    {
        assertNull(ClientUiActionTool.row(null));
        assertEquals(Map.of("Name", "A", "Line", "1"), ClientUiActionTool.row("{\"Name\":\"A\",\"Line\":1}"));
        for (String bad : List.of("[1]", "text", "{}", "{\"Name\":{}}", "{\"Name\":null}"))
        {
            assertThrows(bad, IllegalArgumentException.class, () -> ClientUiActionTool.row(bad));
        }
    }

    @Test public void theUserSeesTheInfobaseAndTheActionButTheLogDoesNot()
    {
        ConsentPreview preview = ClientUiActionTool.preview(new RunningClients.Candidate("app-1", "Sales client", null),
            Action.INPUT, Map.of("value", "secret"));
        assertTrue(preview.getSubtitle(), preview.getSubtitle().contains("Sales client") && preview.getSubtitle().contains("app-1"));
        assertEquals(List.of("input: value = secret"), preview.getTopNames());
        assertFalse(preview.areNamesLoggable());
    }

    @Test public void aSessionGrantCoversOneInfobase()
    {
        assertNotEquals(ClientUiActionTool.consentKey("app-1"), ClientUiActionTool.consentKey("app-2"));
    }
}
