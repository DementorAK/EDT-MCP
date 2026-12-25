// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.utils.clientui;

import java.util.Map;

import org.eclipse.debug.core.ILaunch;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.protocol.McpConstants;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.settings.PiiRedactionSettings;
import com.ditrix.edt.mcp.server.utils.clientui.ClientUi.ClientRefusal;

/** Turns what the client answered into a tool result. */
public final class ClientUiAnswers
{
    /** One command to the client. */
    @FunctionalInterface
    interface Call
    {
        JsonObject run() throws InterruptedException;
    }

    private ClientUiAnswers() { }

    /** Runs the command on the client and answers in JSON, whatever happens. */
    public static String run(String tool, ILaunch launch, String operation, Map<String, ?> arguments, long budgetMillis)
    {
        return answer(tool, ClientUi.ACT.equals(operation), PiiRedactionSettings.isEnabled(),
            () -> ClientUi.getInstance().call(launch, operation, arguments, budgetMillis));
    }

    static String answer(String tool, boolean action, boolean redacted, Call call)
    {
        try
        {
            ToolResult result = ToolResult.success();
            for (Map.Entry<String, JsonElement> entry : call.run().entrySet())
            {
                if (!entry.getValue().isJsonNull()) { result.put(entry.getKey(), entry.getValue()); }
            }
            return result.toJson();
        }
        catch (ClientRefusal e)
        {
            if (redacted)
            {
                // Redaction masks answers but not errors, and both the reason and the state quote the client's windows.
                return ToolResult.error("The client did not carry the command out. The reason may quote infobase data and " //$NON-NLS-1$
                    + "is withheld because PII redaction is on. Read the window with get_client_ui and check the " //$NON-NLS-1$
                    + "arguments.").toJson(); //$NON-NLS-1$
            }
            ToolResult refusal = ToolResult.error(e.getMessage());
            if (e.state() != null) { refusal.put("state", e.state()); } //$NON-NLS-1$
            return refusal.toJson();
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            return action ? unknownOutcome("The call was interrupted.") //$NON-NLS-1$
                : ToolResult.error("The call was interrupted. Retry.").toJson(); //$NON-NLS-1$
        }
        catch (ClientUi.UnknownOutcome e)
        {
            return unknownOutcome(e.getMessage());
        }
        catch (IllegalStateException | IllegalArgumentException e)
        {
            return ToolResult.error(e.getMessage()).toJson();
        }
        catch (RuntimeException e)
        {
            Log.error("Error in " + tool, e); //$NON-NLS-1$
            return ToolResult.error("Cannot operate the client: " + e.getMessage()).toJson(); //$NON-NLS-1$
        }
    }

    private static String unknownOutcome(String what)
    {
        return ToolResult.errorWithUnknownMutationOutcome(what + ' ' + McpConstants.OUTCOME_UNKNOWN + ' '
            + ClientUi.READ_FIRST).toJson();
    }
}
