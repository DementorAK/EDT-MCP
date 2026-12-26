// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Dmitry Kinash
package com.ditrix.edt.mcp.server.tools.impl;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.tools.project.BinaryFileImport;
import com.ditrix.edt.mcp.server.tools.project.ExistingProjectImport;
import com.ditrix.edt.mcp.server.tools.project.XmlConfigurationImport;
import com.ditrix.edt.mcp.server.utils.AllowedRoots;
import com.ditrix.edt.mcp.server.utils.LocationScrubber;
import com.ditrix.edt.mcp.server.utils.ProjectLocation;

/**
 * Brings a project into the workspace. What {@code path} names decides how: a 1C binary file is converted and imported
 * into a new project ({@link BinaryFileImport}), an EDT project folder is added in place
 * ({@link ExistingProjectImport}), any other folder is read as exported configuration XML
 * ({@link XmlConfigurationImport}). A parameter the chosen kind does not use is refused, not ignored.
 */
public class ImportProjectTool implements IMcpTool
{
    public static final String NAME = "import_project"; //$NON-NLS-1$

    private static final String KEY_PATH = "path"; //$NON-NLS-1$
    private static final String KEY_BASE_PROJECT_NAME = "baseProjectName"; //$NON-NLS-1$
    private static final String KEY_PLATFORM_VERSION = "platformVersion"; //$NON-NLS-1$
    private static final String KEY_CONVERTER_VERSION = "converterVersion"; //$NON-NLS-1$
    private static final String KEY_PROJECT_NATURE = "projectNature"; //$NON-NLS-1$
    private static final String KEY_WAIT_SECONDS = "waitSeconds"; //$NON-NLS-1$
    private static final int MAX_WAIT_SECONDS = 45;

    /** How {@code path} is imported, and the parameters that kind has no use for. */
    enum Kind
    {
        XML("a folder of exported XML files", List.of(KEY_CONVERTER_VERSION)), //$NON-NLS-1$
        BINARY_FILE("a 1C binary file", List.of(KEY_PLATFORM_VERSION, KEY_PROJECT_NATURE)), //$NON-NLS-1$
        EDT_PROJECT("an existing EDT project folder, which is added in place under the name from its .project", //$NON-NLS-1$
            List.of(McpKeys.PROJECT_NAME, McpKeys.LOCATION, KEY_BASE_PROJECT_NAME, KEY_PLATFORM_VERSION,
                KEY_CONVERTER_VERSION, KEY_PROJECT_NATURE));

        final String description;
        final List<String> unused;

        Kind(String description, List<String> unused)
        {
            this.description = description;
            this.unused = unused;
        }

        /** The kind of an existing or missing path: a missing one is reported by the import it would have used. */
        static Kind of(Path path)
        {
            if (Files.isRegularFile(path) || !Files.exists(path) && looksLikeFile(path))
            {
                return BINARY_FILE;
            }
            return Files.isRegularFile(path.resolve(".project")) ? EDT_PROJECT : XML; //$NON-NLS-1$
        }

        private static boolean looksLikeFile(Path path)
        {
            return com.ditrix.edt.mcp.server.utils.BinaryToXmlConverter.SourceKind.ofFile(path) != null;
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
        return "Bring a project into the workspace; path decides how. A .cf/.cfe/.epf/.erf file is converted by an " //$NON-NLS-1$
            + "installed 1C:Enterprise platform, a folder of exported configuration XML is imported: both create a NEW " //$NON-NLS-1$
            + "project. A folder with .project (for example in a git clone) is added in place, nothing is copied. " //$NON-NLS-1$
            + "Runs in background: an unfinished call returns a jobId - poll get_job_status, do not call again. " //$NON-NLS-1$
            + "Parameters and examples: get_tool_guide('import_project')."; //$NON-NLS-1$
    }

    @Override
    public String getInputSchema()
    {
        return JsonSchemaBuilder.object()
            .stringProperty(KEY_PATH, AllowedRoots.describe("The .cf, .cfe, .epf or .erf file, the folder of XML " //$NON-NLS-1$
                + "files, or the EDT project folder that directly contains .project"), true) //$NON-NLS-1$
            .stringProperty(McpKeys.PROJECT_NAME, "Name of the NEW EDT project (must not already exist): required for " //$NON-NLS-1$
                + "a file or XML, refused for an EDT project folder.") //$NON-NLS-1$
            .stringProperty(McpKeys.LOCATION, ProjectLocation.IMPORT_PARAM_DESCRIPTION)
            .stringProperty(KEY_BASE_PROJECT_NAME, "Open configuration project the new one depends on: required for " //$NON-NLS-1$
                + "an extension, optional for external objects, refused for a configuration.") //$NON-NLS-1$
            .stringProperty(KEY_PLATFORM_VERSION, "XML: runtime version of the NEW project, e.g. '8.3.24'; empty = " //$NON-NLS-1$
                + "derive from the XML dump; refused with baseProjectName, whose runtime is inherited.") //$NON-NLS-1$
            .stringProperty(KEY_CONVERTER_VERSION, "File: installed platform version or mask that converts the " //$NON-NLS-1$
                + "file, e.g. '8.3.24'; default: the best match.") //$NON-NLS-1$
            .stringProperty(KEY_PROJECT_NATURE, "XML: check the dump's EDT nature ID, e.g. " //$NON-NLS-1$
                + "'com._1c.g5.v8.dt.core.V8ConfigurationNature'; mismatch is refused; empty = auto-detect.") //$NON-NLS-1$
            .integerProperty(KEY_WAIT_SECONDS, "Seconds this call may wait before returning the job; default 30 for a " //$NON-NLS-1$
                + "file, otherwise 20; accepts 0 to " + MAX_WAIT_SECONDS //$NON-NLS-1$
                + ". Expiry does not cancel the import.", 0, MAX_WAIT_SECONDS) //$NON-NLS-1$
            .build();
    }

    @Override
    public ResponseType getResponseType()
    {
        return ResponseType.MARKDOWN;
    }

    @Override
    public String execute(Map<String, String> params)
    {
        String err = JsonUtils.requireArgument(params, KEY_PATH, ": the '<root>/<path>' of a .cf, .cfe, .epf or .erf " //$NON-NLS-1$
            + "file, a folder of XML files or an EDT project folder. " + AllowedRoots.advice()); //$NON-NLS-1$
        if (err != null)
        {
            return err;
        }
        Kind kind;
        try
        {
            // Nothing outside an Allowed root is looked at, not even to learn the kind.
            kind = Kind.of(AllowedRoots.resolve(JsonUtils.extractStringArgument(params, KEY_PATH).trim(), KEY_PATH)
                .path());
        }
        catch (IllegalArgumentException e)
        {
            return LocationScrubber.scrubAnswer(ToolResult.error(e.getMessage()).toJson());
        }
        String unused = unusedParameterError(kind, params);
        if (unused != null)
        {
            return unused;
        }
        switch (kind)
        {
        case BINARY_FILE:
            return new BinaryFileImport().execute(params);
        case EDT_PROJECT:
            return new ExistingProjectImport().execute(params);
        default:
            return new XmlConfigurationImport().execute(params);
        }
    }

    /** The refusal of a parameter {@code kind} would ignore, or {@code null}. */
    static String unusedParameterError(Kind kind, Map<String, String> params)
    {
        for (String name : kind.unused)
        {
            String value = JsonUtils.extractStringArgument(params, name);
            if (value != null && !value.isBlank())
            {
                String hint = KEY_PLATFORM_VERSION.equals(name) && kind == Kind.BINARY_FILE
                    ? " To choose the platform that converts the file pass converterVersion." : ""; //$NON-NLS-1$ //$NON-NLS-2$
                return ToolResult.error(name + " does not apply here: path is " + kind.description + ". Omit " + name //$NON-NLS-1$ //$NON-NLS-2$
                    + "." + hint).toJson(); //$NON-NLS-1$
            }
        }
        return null;
    }
}
