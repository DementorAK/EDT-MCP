/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.metadata.write;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.function.Supplier;

import com._1c.g5.v8.bm.core.IBmBlob;
import com._1c.g5.v8.bm.integration.IBmModel;
import com._1c.g5.v8.dt.core.naming.ITopObjectFqnGenerator;
import com._1c.g5.v8.dt.core.platform.IBmModelManager;
import com._1c.g5.v8.dt.metadata.mdclass.CommonPicture;
import com._1c.g5.v8.dt.metadata.mdclass.MdObject;
import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.metadata.write.ModifyMetadataService.WriteProject;
import com.ditrix.edt.mcp.server.tools.pictures.PictureFile;
import com.ditrix.edt.mcp.server.utils.BmModelResolver;
import com.ditrix.edt.mcp.server.utils.BmTransactions;
import com.ditrix.edt.mcp.server.utils.EdtAccess;
import com.ditrix.edt.mcp.server.utils.ExtensionServices;
import com.ditrix.edt.mcp.server.utils.MetadataTypeUtils;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Sets or clears the image of a common picture: {@code {name:'content', value:{file:'<root>/<path>'}}} or
 * {@code {name:'content', value:{clear:true}}}. The image is not a model property but a blob EDT keeps beside
 * the object and saves as {@code Picture.<extension>}.
 */
final class CommonPictureContentEdit
{
    static final String PROPERTY = "content"; //$NON-NLS-1$

    private static final String KEY_FILE = "file"; //$NON-NLS-1$

    private static final String KEY_CLEAR = "clear"; //$NON-NLS-1$

    private CommonPictureContentEdit()
    {
    }

    /**
     * Plans the write when the call sets the content of a common picture.
     *
     * @return the write (or the ready refusal), or {@code null} when the call is not about picture content
     */
    static Supplier<String> plan(WriteProject ctx, String normFqn, MdObject target, List<JsonObject> properties)
    {
        if (!(target instanceof CommonPicture) || properties.stream().noneMatch(CommonPictureContentEdit::isContent))
        {
            return null;
        }
        String refusal = refusal(properties, ExtensionServices.isAdopted(target), normFqn);
        if (refusal != null)
        {
            return () -> ToolResult.error(refusal + ModificationTarget.NOTHING_CHANGED).toJson();
        }
        JsonObject value = properties.get(0).getAsJsonObject("value"); //$NON-NLS-1$
        return () -> write(ctx, MetadataTypeUtils.toCanonicalEnglishFqn(normFqn), value);
    }

    private static boolean isContent(JsonObject property)
    {
        JsonElement name = property.get("name"); //$NON-NLS-1$
        return name != null && name.isJsonPrimitive() && PROPERTY.equalsIgnoreCase(name.getAsString());
    }

    /** What is wrong with the request itself, or {@code null}. */
    static String refusal(List<JsonObject> properties, boolean adopted, String fqn)
    {
        if (adopted)
        {
            return "Cannot change the content of " + fqn //$NON-NLS-1$
                + ": the extension adopted this picture. Change it in the base configuration."; //$NON-NLS-1$
        }
        if (properties.size() != 1)
        {
            return "The 'content' of a common picture is set in a call of its own. Send the other properties " //$NON-NLS-1$
                + "separately."; //$NON-NLS-1$
        }
        JsonElement value = properties.get(0).get("value"); //$NON-NLS-1$
        if (value != null && value.isJsonObject() && value.getAsJsonObject().size() == 1)
        {
            JsonElement file = value.getAsJsonObject().get(KEY_FILE);
            JsonElement clear = value.getAsJsonObject().get(KEY_CLEAR);
            if (file != null && file.isJsonPrimitive() && file.getAsJsonPrimitive().isString()
                || clear != null && clear.isJsonPrimitive() && clear.getAsJsonPrimitive().isBoolean()
                    && clear.getAsBoolean())
            {
                return null;
            }
        }
        return "The 'content' of a common picture takes {file:'<root>/<path>'} (" + PictureFile.FORMATS //$NON-NLS-1$
            + ") or {clear:true}, got " + value + "."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String write(WriteProject ctx, String fqn, JsonObject value)
    {
        PictureFile picture = null;
        if (value.has(KEY_FILE))
        {
            try
            {
                picture = PictureFile.read(value.get(KEY_FILE).getAsString());
            }
            catch (IllegalArgumentException e)
            {
                return ToolResult.error(e.getMessage() + ModificationTarget.NOTHING_CHANGED).toJson();
            }
        }
        IBmModelManager models = EdtAccess.projects().getBmModelManager();
        ITopObjectFqnGenerator names = EdtAccess.projects().getTopObjectFqnGenerator();
        IBmModel model = models == null ? null : BmModelResolver.resolve(ctx.project, models).getModel();
        if (model == null || names == null)
        {
            return ToolResult.error("EDT's model services are not available. Ensure EDT is fully started, then " //$NON-NLS-1$
                + "retry." + ModificationTarget.NOTHING_CHANGED).toJson(); //$NON-NLS-1$
        }
        try
        {
            store(model, names, fqn, picture);
        }
        catch (RuntimeException e)
        {
            Log.error("Cannot change the content of " + fqn, e); //$NON-NLS-1$
            return ToolResult.error("Cannot change the content of " + fqn + ": " //$NON-NLS-1$ //$NON-NLS-2$
                + WriteProject.failureMessage(e)).toJson();
        }
        boolean persisted = BmTransactions.forceExportToDisk(ctx.project, fqn);
        return ToolResult.success()
            .put(McpKeys.ACTION, ModifyMetadataService.VAL_MODIFIED)
            .put("fqn", fqn) //$NON-NLS-1$
            .put(ModifyMetadataService.KEY_APPLIED, List.of(PROPERTY))
            .put(ModifyMetadataService.KEY_PERSISTED, persisted)
            .put(McpKeys.MESSAGE, picture == null ? "Cleared the content of " + fqn //$NON-NLS-1$
                : "Loaded the content of " + fqn + " (" + picture.description() + ")") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            .toJson();
    }

    /**
     * Replaces or removes the blob in one transaction. Committed through the global context: only that commit
     * has EDT save the blob's file and delete the one of a previous format; an export of the object does not.
     */
    private static void store(IBmModel model, ITopObjectFqnGenerator names, String fqn, PictureFile picture)
    {
        BmTransactions.writeInGlobalContext(model, "SetCommonPictureContent", (tx, monitor) -> //$NON-NLS-1$
        {
            if (!(tx.getTopObjectByFqn(fqn) instanceof CommonPicture target))
            {
                throw new IllegalStateException("the picture no longer exists"); //$NON-NLS-1$
            }
            String address = names.generateAssociatedBlobFqn(target);
            IBmBlob blob = tx.getBlob(address);
            if (picture != null)
            {
                (blob != null ? blob : tx.createBlob(address)).setContent(picture.extension(),
                    new ByteArrayInputStream(picture.bytes()));
            }
            else if (blob != null)
            {
                tx.removeBlob(blob);
            }
            return null;
        });
    }
}
