/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.utils;

import java.lang.reflect.InvocationTargetException;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.protocol.ToolResult;

/**
 * Maps a failure from a reflection-wrapped EDT CLI-API call to an
 * actionable {@code ToolResult} error JSON, shared by the tools that invoke a CLI
 * API by reflection ({@code export_configuration_to_xml},
 * {@code import_project}).
 *
 * <p>The three failure shapes those tools all distinguish are collapsed here so
 * each tool keeps a single {@code catch (Exception e)} around its reflective call.
 */
public final class CliReflectionErrors
{
    private CliReflectionErrors()
    {
    }

    /**
     * Logs the failure and returns the matching error JSON, preserving the three-way
     * routing the tools used to do inline:
     * <ul>
     *   <li>{@link InvocationTargetException} — the API itself threw; unwrap the real
     *       cause, log it with its stack and report {@code "<actionLabel> failed: <cause description>"}.</li>
     *   <li>{@link NoSuchMethodException} / {@link IllegalAccessException} — the CLI API
     *       shape differs from what the reflection expects; report
     *       {@code "<apiLabel> API mismatch: <message>"}.</li>
     *   <li>anything else — unexpected; report the most informative platform-failure
     *       description available.</li>
     * </ul>
     *
     * @param e the exception caught around the reflective CLI-API call
     * @param actionLabel human action name used in the "failed" message, e.g.
     *        {@code "Export"}
     * @param apiLabel the CLI API family used in the "API mismatch" message, e.g.
     *        {@code "CLI"}
     * @return the error JSON the tool should return from {@code execute}
     */
    public static String toErrorJson(Exception e, String actionLabel, String apiLabel)
    {
        return ToolResult.error(toErrorMessage(e, actionLabel, apiLabel)).toJson();
    }

    /**
     * Logs the failure like {@link #toErrorJson} and returns its message alone, for a caller that
     * publishes the failure by another route (a background job's marked failure).
     *
     * @param e the exception caught around the reflective CLI-API call
     * @param actionLabel human action name used in the "failed" message
     * @param apiLabel the CLI API family used in the "API mismatch" message
     * @return the error message
     */
    public static String toErrorMessage(Exception e, String actionLabel, String apiLabel)
    {
        if (e instanceof InvocationTargetException)
        {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            String description = PlatformFailures.describe(cause);
            Log.error(actionLabel + " failed", cause); //$NON-NLS-1$
            return actionLabel + " failed: " + description; //$NON-NLS-1$
        }
        if (e instanceof NoSuchMethodException || e instanceof IllegalAccessException)
        {
            Log.error(apiLabel + " API mismatch", e); //$NON-NLS-1$
            return apiLabel + " API mismatch: " + e.getMessage(); //$NON-NLS-1$
        }
        Log.error("Unexpected error: " + actionLabel, e); //$NON-NLS-1$
        return PlatformFailures.describe(e);
    }

}
