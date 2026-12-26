// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash

package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.impl.ImportProjectTool.Kind;

/** Tests how {@link ImportProjectTool} recognizes what {@code path} holds and which parameters that takes. */
public class ImportProjectToolTest
{
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void thePathIsRequired()
    {
        String answer = new ImportProjectTool().execute(Map.of("projectName", "New"));
        assertEquals("import_project", new ImportProjectTool().getName());
        assertTrue(answer, ToolResult.isErrorPayload(answer) && answer.contains("path is required"));
    }

    @Test
    public void theKindFollowsFromThePath() throws Exception
    {
        Path root = folder.getRoot().toPath();
        Path file = Files.write(root.resolve("base.cf"), new byte[] { 1 });
        Path xml = Files.createDirectory(root.resolve("xml"));
        Path project = Files.createDirectory(root.resolve("project"));
        Files.writeString(project.resolve(".project"), "<projectDescription/>");

        assertEquals(Kind.BINARY_FILE, Kind.of(file));
        assertEquals(Kind.XML, Kind.of(xml));
        assertEquals(Kind.EDT_PROJECT, Kind.of(project));
        // A missing path is reported by the import its name points to.
        assertEquals(Kind.BINARY_FILE, Kind.of(root.resolve("missing.cfe")));
        assertEquals(Kind.XML, Kind.of(root.resolve("missing")));
    }

    @Test
    public void aParameterTheKindHasNoUseForIsRefusedByName()
    {
        String version = ImportProjectTool.unusedParameterError(Kind.BINARY_FILE, Map.of("platformVersion", "8.3.24"));
        assertTrue(version, version.contains("Omit platformVersion") && version.contains("converterVersion"));
        String converter = ImportProjectTool.unusedParameterError(Kind.XML, Map.of("converterVersion", "8.3.24"));
        assertTrue(converter, converter.contains("Omit converterVersion"));
        String name = ImportProjectTool.unusedParameterError(Kind.EDT_PROJECT, Map.of("projectName", "New"));
        assertTrue(name, name.contains("Omit projectName"));
        assertNull(ImportProjectTool.unusedParameterError(Kind.EDT_PROJECT, Map.of("projectName", " ")));
        assertNull(ImportProjectTool.unusedParameterError(Kind.XML, Map.of("platformVersion", "8.3.24")));
        assertNull(ImportProjectTool.unusedParameterError(Kind.BINARY_FILE, Map.of("converterVersion", "8.3.24")));
    }
}
