/**
 * MCP Server for EDT - Tests
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.junit.After;
import org.junit.Test;

import com.ditrix.edt.mcp.server.PluginLog;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

/**
 * Tests {@link CliReflectionErrors#toErrorJson} — the shared error mapper used by the
 * reflection-wrapped CLI tools. Verifies the three dispatch branches
 * produce actionable messages and preserve the API-mismatch contract, so the shared
 * helper cannot silently drift the wire-visible error text.
 */
public class CliReflectionErrorsTest
{
    private static String error(String json)
    {
        JsonObject obj = JsonParser.parseString(json).getAsJsonObject();
        assertFalse("error result must not report success", obj.get("success").getAsBoolean()); //$NON-NLS-1$ //$NON-NLS-2$
        return obj.get("error").getAsString(); //$NON-NLS-1$
    }

    /** InvocationTargetException → "<actionLabel> failed: <cause description>". */
    @Test
    public void invocationTargetUnwrapsCauseUnderActionLabel()
    {
        Exception e = new InvocationTargetException(new IllegalStateException("boom")); //$NON-NLS-1$
        assertEquals("Export failed: boom", //$NON-NLS-1$
            error(CliReflectionErrors.toErrorJson(e, "Export", "CLI"))); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /** InvocationTargetException with no cause falls back to the exception itself (no NPE). */
    @Test
    public void invocationTargetWithoutCauseDoesNotCrash()
    {
        String msg = error(CliReflectionErrors.toErrorJson(
            new InvocationTargetException(null), "Import", "CLI")); //$NON-NLS-1$ //$NON-NLS-2$
        assertEquals("Import failed: InvocationTargetException " //$NON-NLS-1$
            + "(the platform reported no message)", msg); //$NON-NLS-1$
    }

    /** A textless target failure is described instead of rendering a literal null message. */
    @Test
    public void invocationTargetWithTextlessCauseNamesTheCause()
    {
        Exception e = new InvocationTargetException(new IllegalStateException());
        String msg = error(
            CliReflectionErrors.toErrorJson(e, "Export", "CLI")); //$NON-NLS-1$ //$NON-NLS-2$

        assertFalse("the unwrapped target must not render a null message", //$NON-NLS-1$
            msg.contains("null")); //$NON-NLS-1$
        assertEquals("Export failed: IllegalStateException " //$NON-NLS-1$
            + "(the platform reported no message)", msg); //$NON-NLS-1$
    }

    /** NoSuchMethodException → "<apiLabel> API mismatch: <message>" (CLI shape differs). */
    @Test
    public void noSuchMethodIsAnApiMismatchUnderApiLabel()
    {
        assertEquals("CLI API mismatch: exportToFiles", //$NON-NLS-1$
            error(CliReflectionErrors.toErrorJson(
                new NoSuchMethodException("exportToFiles"), "Export", "CLI"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /** IllegalAccessException also routes to the API-mismatch branch. */
    @Test
    public void illegalAccessIsAnApiMismatchUnderApiLabel()
    {
        assertEquals("CLI API mismatch: denied", //$NON-NLS-1$
            error(CliReflectionErrors.toErrorJson(
                new IllegalAccessException("denied"), "Import", "CLI"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    /** An ordinary unexpected exception keeps its nonblank message, unprefixed. */
    @Test
    public void unexpectedExceptionReturnsRawMessage()
    {
        assertEquals("weird", //$NON-NLS-1$
            error(CliReflectionErrors.toErrorJson(new RuntimeException("weird"), "Import", "CLI"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @After
    public void restoreTheProductionSink()
    {
        Refusals.setSink(null);
    }

    /**
     * Every entry the call logs: a refusal goes through the {@link Refusals} sink, a failure
     * through {@code Activator.logError} to the platform log.
     */
    private static List<IStatus> logOf(Exception e, String actionLabel)
    {
        List<IStatus> seen = new ArrayList<>();
        Refusals.setSink(seen::add);
        try (PluginLog log = PluginLog.of(s -> s.getMessage().startsWith(actionLabel + " failed"))) //$NON-NLS-1$
        {
            CliReflectionErrors.toErrorJson(e, actionLabel, "CLI"); //$NON-NLS-1$
            seen.addAll(log.records());
        }
        assertEquals("one log entry per failed call: " + seen, 1, seen.size()); //$NON-NLS-1$
        return seen;
    }

    private static void assertLoggedAsError(Throwable failure, String actionLabel)
    {
        IStatus status = logOf(new InvocationTargetException(failure), actionLabel).get(0);
        assertEquals("a failure must stay loud: " + status, IStatus.ERROR, status.getSeverity()); //$NON-NLS-1$
        assertSame("...with its throwable", failure, status.getException()); //$NON-NLS-1$
    }

    /**
     * Every failure of the shared helper (export and import included) is logged as an ERROR with its throwable - even the EDT
     * context-restart NPE that {@link Refusals#statusFor} would demote to WARNING.
     */
    @Test
    public void everyFailureIsLoggedAsAnErrorWithItsThrowable()
    {
        NullPointerException restart = new NullPointerException();
        restart.setStackTrace(new StackTraceElement[] {
            new StackTraceElement("org.eclipse.xtext.builder.clustering.CurrentDescriptions$ResourceSetAware", //$NON-NLS-1$
                "getExportedObjects", "CurrentDescriptions.java", 1) }); //$NON-NLS-1$ //$NON-NLS-2$

        assertLoggedAsError(restart, "Export"); //$NON-NLS-1$
    }

}
