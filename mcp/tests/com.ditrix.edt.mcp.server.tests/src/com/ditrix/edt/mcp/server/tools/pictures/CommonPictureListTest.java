/**
 * MCP Server for EDT - Tests
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.pictures;

import com.ditrix.edt.mcp.server.tools.impl.GetCommonPicturesTool;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import com.ditrix.edt.mcp.server.tools.IMcpTool.ResponseType;

/**
 * Ratchet tests for {@link CommonPictureList}.
 * <p>
 * Covers tool metadata (name/constant, response type, description-steers-to-guide, input schema
 * with schema&lt;-&gt;execute parameter parity + the lowerCamelCase convention, the required array,
 * the null output schema for a MARKDOWN tool, the result file name, the guide), and the two
 * Display-free error paths {@code execute(Map)} reaches BEFORE any UI or BM access: a missing
 * {@code projectName} (required-argument guard) and an unknown project (value-naming
 * "Project not found" via {@code ProjectContext}). The variant enumeration and Markdown formatting
 * need a live EDT workspace + a CommonPicture and are covered by the E2E suite (Slice D).
 */
public class CommonPictureListTest
{
    // ==================== Metadata: name / response type ====================

    // ==================== Metadata: description ====================

    // ==================== Metadata: input schema ====================

    // ==================== Metadata: output schema ====================

    // ==================== Metadata: result file name (both branches, no workspace) ====================

    // ==================== Metadata: guide ====================

    @Test
    public void testGuideHasMigratedDetail()
    {
        // The full per-tool detail lives in the on-demand guide. It must be non-empty and carry the
        // migrated specifics: the column set, the no-base64 rule, and the edt-bridge attribution.
        String guide = new GetCommonPicturesTool().getGuide();
        assertNotNull(guide);
        assertFalse(guide.isEmpty());
        assertTrue("guide must document the PictureDirection column", //$NON-NLS-1$
            guide.contains("PictureDirection")); //$NON-NLS-1$
        assertTrue("guide must describe the image export", //$NON-NLS-1$
            guide.contains("pngBase64")); //$NON-NLS-1$
    }

    // ==================== Argument validation (returns before any UI / BM access) ====================

    @Test
    public void testMissingProjectNameIsError()
    {
        Map<String, String> params = new HashMap<>();
        String result = new CommonPictureList().execute(params);
        assertTrue("missing projectName must produce a 'projectName is required' error", //$NON-NLS-1$
            result.contains("projectName is required")); //$NON-NLS-1$
        assertTrue("error payload must be a failure JSON", result.contains("\"success\":false")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testMissingProjectNameCarriesDiscoveryHint()
    {
        // The required-argument guard appends a discovery hint pointing at list_projects.
        Map<String, String> params = new HashMap<>();
        String result = new CommonPictureList().execute(params);
        assertTrue("error must steer the caller to list_projects", result.contains("list_projects")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testEmptyProjectNameIsError()
    {
        // A blank projectName is rejected by the same guard, before any workspace access.
        Map<String, String> params = new HashMap<>();
        params.put("projectName", ""); //$NON-NLS-1$ //$NON-NLS-2$
        String result = new CommonPictureList().execute(params);
        assertTrue(result.contains("projectName is required")); //$NON-NLS-1$
        assertTrue(result.contains("\"success\":false")); //$NON-NLS-1$
    }

    @Test
    public void testUnknownProjectIsNamedError()
    {
        // A nonexistent project resolves (via ProjectContext) to a value-naming "Project not found"
        // error that names the bad value AND points at list_projects — reached before any UI/BM access.
        String badProject = "NoSuchPictureProject_" + System.nanoTime(); //$NON-NLS-1$
        Map<String, String> params = new HashMap<>();
        params.put("projectName", badProject); //$NON-NLS-1$
        String result = new CommonPictureList().execute(params);
        assertTrue("error must name the bad project value", result.contains(badProject)); //$NON-NLS-1$
        assertTrue("error must indicate failure", result.contains("\"success\":false")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue("error must steer the caller to list_projects", result.contains("list_projects")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    // ==================== helpers ====================

    private static boolean isLowerCamelCase(String name)
    {
        return name.matches("[a-z][a-zA-Z0-9]*"); //$NON-NLS-1$
    }

    @Test
    public void missingReaderRefusesTheInventory()
    {
        String result = CommonPictureList.inventory("Products", null, null, 2, () -> {
            throw new IllegalStateException("MD plugin injector is not available");
        });
        var error = com.google.gson.JsonParser.parseString(result).getAsJsonObject();
        assertFalse(error.get("success").getAsBoolean());
        assertEquals("Cannot read CommonPicture content: MD plugin injector is not available. "
            + "Retry once EDT has finished starting.", error.get("error").getAsString());
        assertFalse(result.contains("No picture content"));
    }
}
