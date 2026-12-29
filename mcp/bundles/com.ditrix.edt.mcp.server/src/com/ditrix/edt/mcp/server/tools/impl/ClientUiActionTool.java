// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.tools.impl;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.utils.ConsentPreview;
import com.ditrix.edt.mcp.server.utils.DestructiveConsentGate;
import com.ditrix.edt.mcp.server.utils.clientui.ClientUi;
import com.ditrix.edt.mcp.server.utils.clientui.ClientUiAnswers;
import com.ditrix.edt.mcp.server.utils.clientwindow.RunningClients;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseDataGuard;

/** Performs one user action in a running 1C test client. */
public class ClientUiActionTool implements IMcpTool
{
    public static final String NAME = "client_ui_action"; //$NON-NLS-1$

    private static final String KEY_LAUNCH_CONFIGURATION_NAME = "launchConfigurationName"; //$NON-NLS-1$
    private static final String KEY_ACTION = "action"; //$NON-NLS-1$
    private static final String KEY_WINDOW = "window"; //$NON-NLS-1$
    private static final String KEY_ELEMENT = "element"; //$NON-NLS-1$
    private static final String KEY_TITLE = "title"; //$NON-NLS-1$
    private static final String KEY_VALUE = "value"; //$NON-NLS-1$
    private static final String KEY_ROW = "row"; //$NON-NLS-1$
    private static final String KEY_LINK = "link"; //$NON-NLS-1$

    private static final long MIN_BUDGET_MILLIS = 20_000;

    /** What each action takes besides the window. */
    enum Action
    {
        OPEN("open", Set.of(KEY_LINK), Set.of()), //$NON-NLS-1$
        CLOSE("close", Set.of(), Set.of()), //$NON-NLS-1$
        CLICK("click", Set.of(KEY_ELEMENT), Set.of()), //$NON-NLS-1$
        INPUT("input", Set.of(KEY_ELEMENT, KEY_VALUE), Set.of()), //$NON-NLS-1$
        CLEAR("clear", Set.of(KEY_ELEMENT), Set.of()), //$NON-NLS-1$
        TOGGLE("toggle", Set.of(KEY_ELEMENT), Set.of()), //$NON-NLS-1$
        SELECT("select", Set.of(KEY_ELEMENT, KEY_VALUE), Set.of()), //$NON-NLS-1$
        CHOOSE("choose", Set.of(KEY_ELEMENT), Set.of()), //$NON-NLS-1$
        GO_TO_ROW("goToRow", Set.of(KEY_ELEMENT, KEY_ROW), Set.of()), //$NON-NLS-1$
        OPEN_ROW("openRow", Set.of(KEY_ELEMENT), Set.of(KEY_ROW)), //$NON-NLS-1$
        ADD_ROW("addRow", Set.of(KEY_ELEMENT), Set.of()), //$NON-NLS-1$
        EDIT_ROW("editRow", Set.of(KEY_ELEMENT), Set.of(KEY_ROW)), //$NON-NLS-1$
        END_EDIT_ROW("endEditRow", Set.of(KEY_ELEMENT), Set.of(KEY_VALUE)); //$NON-NLS-1$

        private final String token;
        private final Set<String> required;
        private final Set<String> optional;

        Action(String token, Set<String> required, Set<String> optional)
        {
            this.token = token;
            this.required = required;
            this.optional = optional;
        }

        static String[] tokens()
        {
            return Arrays.stream(values()).map(action -> action.token).toArray(String[]::new);
        }

        static Action of(String token)
        {
            return Arrays.stream(values()).filter(action -> action.token.equals(token)).findFirst().orElse(null);
        }
    }

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Do one user action in a running 1C client (launched with automatedTestingMode 'TESTCLIENT'): open a " //$NON-NLS-1$
            + "navigation link, click, fill a field, work with table rows, answer a dialog. It runs the application's " //$NON-NLS-1$
            + "code and can change infobase data; the user confirms it. Take element names from get_client_ui. " //$NON-NLS-1$
            + "Actions and examples: get_tool_guide('client_ui_action')."; //$NON-NLS-1$
    }

    @Override
    public String getInputSchema()
    {
        return JsonSchemaBuilder.object()
            .stringProperty(McpKeys.APPLICATION_ID,
                "Application of the running client, from debug_status. Optional while one client is running.") //$NON-NLS-1$
            .stringProperty(KEY_LAUNCH_CONFIGURATION_NAME,
                "Launch configuration of the running client; tells apart two clients of one application.") //$NON-NLS-1$
            .enumProperty(KEY_ACTION, "What to do.", true, Action.tokens()) //$NON-NLS-1$
            .stringProperty(KEY_WINDOW, "Title of the window to work in. Default: the active window.") //$NON-NLS-1$
            .stringProperty(KEY_ELEMENT, "Name of the form element: a field, button or table.") //$NON-NLS-1$
            .stringProperty(KEY_TITLE, "Visible title instead of element, for dialog and command interface buttons.") //$NON-NLS-1$
            .stringProperty(KEY_VALUE,
                "input: text as a user types it; select: item of the choice list; endEditRow: 'cancel' to discard.") //$NON-NLS-1$
            .objectProperty(KEY_ROW, "Cells that identify the row: {\"<column element name>\": \"<displayed text>\"}.") //$NON-NLS-1$
            .stringProperty(KEY_LINK, "open: navigation link, e.g. e1cib/list/Catalog.Goods.") //$NON-NLS-1$
            .build();
    }

    @Override
    public String getOutputSchema()
    {
        return JsonSchemaBuilder.object()
            .booleanProperty("success", "Whether the action was done", true) //$NON-NLS-1$ //$NON-NLS-2$
            .stringProperty(KEY_VALUE, "The field's text after the action") //$NON-NLS-1$
            .stringProperty("activeWindow", "Title of the active window after the action") //$NON-NLS-1$ //$NON-NLS-2$
            .objectArrayProperty("windows", "Open windows: title, main, active") //$NON-NLS-1$ //$NON-NLS-2$
            .stringArrayProperty("messages", "Messages to the user in the active window") //$NON-NLS-1$ //$NON-NLS-2$
            .objectProperty("dialog", "A question or warning that is now active: title, texts, buttons") //$NON-NLS-1$ //$NON-NLS-2$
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
        String missing = JsonUtils.requireArgument(params, KEY_ACTION);
        if (missing != null)
        {
            return missing;
        }
        Map<String, Object> given = new LinkedHashMap<>();
        put(given, KEY_ELEMENT, blankToNull(JsonUtils.extractStringArgument(params, KEY_ELEMENT)));
        put(given, KEY_TITLE, blankToNull(JsonUtils.extractStringArgument(params, KEY_TITLE)));
        // Not trimmed: spaces are part of what is typed.
        put(given, KEY_VALUE, JsonUtils.extractStringArgument(params, KEY_VALUE));
        put(given, KEY_LINK, blankToNull(JsonUtils.extractStringArgument(params, KEY_LINK)));
        put(given, KEY_WINDOW, blankToNull(JsonUtils.extractStringArgument(params, KEY_WINDOW)));
        try
        {
            put(given, KEY_ROW, row(JsonUtils.extractStringArgument(params, KEY_ROW)));
            Action action = check(JsonUtils.extractStringArgument(params, KEY_ACTION), given);
            RunningClients.Candidate client = RunningClients.choose(RunningClients.live(),
                blankToNull(JsonUtils.extractStringArgument(params, McpKeys.APPLICATION_ID)),
                blankToNull(JsonUtils.extractStringArgument(params, KEY_LAUNCH_CONFIGURATION_NAME)));
            String refusal = InfobaseDataGuard.refuse(client.launch());
            if (refusal != null)
            {
                return refusal;
            }
            ClientUi.check(client.launch());
            long started = System.nanoTime();
            DestructiveConsentGate.ConsentDecision decision = DestructiveConsentGate.getInstance()
                .requireConsent(consentKey(client.applicationId()), preview(client, action, given));
            if (decision != DestructiveConsentGate.ConsentDecision.ALLOW)
            {
                return ToolResult.error(DestructiveConsentGate.consentDeniedMessage(decision, NAME)).toJson();
            }
            given.put(KEY_ACTION, action.token);
            // The wait for the user's answer counts against the same client-side limit.
            long left = ClientUi.BUDGET_MILLIS - (System.nanoTime() - started) / 1_000_000;
            return ClientUiAnswers.run(NAME, client.launch(), ClientUi.ACT, given, Math.max(MIN_BUDGET_MILLIS, left));
        }
        catch (IllegalStateException | IllegalArgumentException e)
        {
            return ToolResult.error(e.getMessage()).toJson();
        }
    }

    /** "Allow for session" remembers this key, so that it covers one infobase and not every client. */
    static String consentKey(String applicationId)
    {
        return NAME + ":" + applicationId; //$NON-NLS-1$
    }

    static ConsentPreview preview(RunningClients.Candidate client, Action action, Map<String, Object> given)
    {
        String details = given.entrySet().stream().map(entry -> entry.getKey() + " = " + entry.getValue()) //$NON-NLS-1$
            .collect(Collectors.joining(", ")); //$NON-NLS-1$
        return ConsentPreview.withUnloggableNames("Operate the running 1C client", //$NON-NLS-1$
            "The action runs the application's code and may change data of the infobase opened by '" //$NON-NLS-1$
                + client.configuration() + "' (application " + client.applicationId() //$NON-NLS-1$
                + "). Allowing it for the session covers every action in this infobase until EDT is closed.", 1, //$NON-NLS-1$
            List.of(details.isEmpty() ? action.token : action.token + ": " + details)); //$NON-NLS-1$
    }

    /** Refuses a call whose arguments do not fit its action, before the user is asked anything. */
    static Action check(String token, Map<String, Object> given)
    {
        Action action = Action.of(token);
        if (action == null)
        {
            throw new IllegalArgumentException("Unknown action '" + token + "'. Use one of: " //$NON-NLS-1$ //$NON-NLS-2$
                + String.join(", ", Action.tokens()) + "."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (given.containsKey(KEY_ELEMENT) && given.containsKey(KEY_TITLE))
        {
            throw new IllegalArgumentException("Pass element or title, not both."); //$NON-NLS-1$
        }
        for (String name : action.required)
        {
            if (!given.containsKey(name) && !(KEY_ELEMENT.equals(name) && given.containsKey(KEY_TITLE)))
            {
                throw new IllegalArgumentException("Action '" + token + "' needs " + name //$NON-NLS-1$ //$NON-NLS-2$
                    + (KEY_ELEMENT.equals(name) ? " or title; get_client_ui lists the names." : ".")); //$NON-NLS-1$ //$NON-NLS-2$
            }
        }
        for (String name : given.keySet())
        {
            boolean target = KEY_TITLE.equals(name) && action.required.contains(KEY_ELEMENT);
            boolean window = KEY_WINDOW.equals(name) && action != Action.OPEN;
            if (!target && !window && !action.required.contains(name) && !action.optional.contains(name))
            {
                throw new IllegalArgumentException("Action '" + token + "' does not take " + name + "."); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            }
        }
        if (action == Action.END_EDIT_ROW && given.containsKey(KEY_VALUE) && !"cancel".equals(given.get(KEY_VALUE))) //$NON-NLS-1$
        {
            throw new IllegalArgumentException("endEditRow takes no value but 'cancel', which discards the row's changes."); //$NON-NLS-1$
        }
        if (action == Action.OPEN && !given.get(KEY_LINK).toString().startsWith("e1cib/")) //$NON-NLS-1$
        {
            throw new IllegalArgumentException("link must be a navigation link inside the infobase, such as " //$NON-NLS-1$
                + "e1cib/list/Catalog.Goods or e1cib/command/Document.Order.Create, got '" + given.get(KEY_LINK) + "'."); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return action;
    }

    static Map<String, String> row(String json)
    {
        if (json == null || json.isBlank())
        {
            return null; // NOSONAR absent, as opposed to an empty object, which is refused
        }
        JsonObject cells;
        try
        {
            cells = JsonParser.parseString(json).getAsJsonObject();
        }
        catch (JsonParseException | IllegalStateException e)
        {
            throw new IllegalArgumentException("row must be an object of displayed cell texts by column name, got: " + json, e); //$NON-NLS-1$
        }
        Map<String, String> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> cell : cells.entrySet())
        {
            if (!cell.getValue().isJsonPrimitive())
            {
                throw new IllegalArgumentException("The cell '" + cell.getKey() + "' of row must be the displayed text."); //$NON-NLS-1$ //$NON-NLS-2$
            }
            result.put(cell.getKey(), cell.getValue().getAsString());
        }
        if (result.isEmpty())
        {
            throw new IllegalArgumentException("row is empty: name at least one cell that identifies the row."); //$NON-NLS-1$
        }
        return result;
    }

    private static void put(Map<String, Object> target, String key, Object value)
    {
        if (value != null)
        {
            target.put(key, value);
        }
    }

    private static String blankToNull(String value)
    {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
