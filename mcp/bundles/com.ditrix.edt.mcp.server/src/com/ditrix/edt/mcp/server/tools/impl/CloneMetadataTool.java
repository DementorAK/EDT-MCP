/**
 * MCP Server for EDT
 * Copyright (C) 2026 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */
package com.ditrix.edt.mcp.server.tools.impl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.ditrix.edt.mcp.server.protocol.GsonProvider;
import com.ditrix.edt.mcp.server.protocol.JsonArrayArguments;
import com.ditrix.edt.mcp.server.protocol.JsonSchemaBuilder;
import com.ditrix.edt.mcp.server.protocol.JsonUtils;
import com.ditrix.edt.mcp.server.protocol.McpKeys;
import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.tools.base.AbstractMetadataCloneTool;
import com.ditrix.edt.mcp.server.tools.metadata.clone.CloneProblems;
import com.ditrix.edt.mcp.server.tools.metadata.clone.CloneProjects;
import com.ditrix.edt.mcp.server.tools.metadata.clone.CloneSetPlan;
import com.ditrix.edt.mcp.server.tools.metadata.clone.CloneSetProjects;
import com.ditrix.edt.mcp.server.tools.metadata.clone.CloneSetValidation;
import com.ditrix.edt.mcp.server.tools.metadata.clone.CloneTemplateSet;
import com.ditrix.edt.mcp.server.tools.metadata.clone.CloneVerification;
import com.ditrix.edt.mcp.server.tools.metadata.clone.CrossCloneProjects;
import com.ditrix.edt.mcp.server.tools.metadata.clone.LocalCloneProject;
import com.ditrix.edt.mcp.server.utils.CloneCallEvidence;
import com.ditrix.edt.mcp.server.utils.EdtAccess;
import com.ditrix.edt.mcp.server.utils.MetadataClonePlan;
import com.ditrix.edt.mcp.server.utils.MetadataTypeUtils;
import com.ditrix.edt.mcp.server.utils.PrefixRename;
import com.ditrix.edt.mcp.server.utils.WriteScope;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.eclipse.core.resources.IProject;

/**
 * Previewed, native EDT cloning of configuration top objects.
 *
 * <p>One top object is cloned inside its project or into another one, with a new name and the selected incoming
 * relations. A set - several objects, a prefix swap or owned templates - goes only into another project: EDT's copier
 * moves one object at a time and keeps links between the objects pointing at the source, so every member is copied with
 * a rename hook and the links inside the set are retargeted afterwards. {@link #isSet(Map)} tells the two apart.</p>
 */
public class CloneMetadataTool extends AbstractMetadataCloneTool
{
    private static final String NEW_NAME = "newName";
    private static final String CONFIRM = "confirm";
    private static final String EXPECTED_HASH = "expectedHash";
    private static final String TRANSFER = "transfer";

    public static final String NAME = "clone_metadata";

    /** The destination project: optional for one object, required for a set. */
    public static final String TARGET_PROJECT_NAME = "targetProjectName";

    /** The most objects one set may hold. */
    public static final int MAX_OBJECTS = 100;

    public static final String FQNS = "fqns";
    public static final String FROM_PREFIX = "fromPrefix";
    public static final String TO_PREFIX = "toPrefix";

    private static final String KEY_PERSISTED = "persisted";

    @Override
    public String getName()
    {
        return NAME;
    }

    @Override
    public String getDescription()
    {
        return "Clone metadata objects with EDT's native copy: one object inside its project or into another one, or "
            + "a set into another project, optionally swapping a name prefix. Call without confirm to preview, then "
            + "repeat the same arguments with confirm=true and expectedHash. For one object code text stays unchanged "
            + "and incoming relations transfer only when selected; a prefix swap also rewrites every token starting "
            + "with fromPrefix in module text and strings. "
            + "Full parameters and examples: call get_tool_guide('clone_metadata').";
    }

    @Override
    public String getInputSchema()
    {
        JsonObject schema = JsonParser.parseString(JsonSchemaBuilder.object()
            .stringProperty(McpKeys.PROJECT_NAME, "Configuration or extension project of the source (an extension's own "
                + "objects only); the clone stays here unless targetProjectName is set", true)
            .stringProperty(TARGET_PROJECT_NAME, "Another configuration or extension project to clone into; required "
                + "for a set, omit to clone one object inside projectName. No transfer; references missing there are refused")
            .stringArrayProperty(FQNS, "1.." + MAX_OBJECTS + " top object FQNs (Catalog, Document, Report, "
                + "DataProcessor, Constant, Enum, InformationRegister, ScheduledJob, non-global CommonModule, Role, "
                + "CommonForm, ExchangePlan, CommonTemplate, CommonCommand, FunctionalOption, CommonPicture), or only "
                + "owned templates Type.Owner.Template.Name. Only the TYPE tokens may be Russian/English; Name is a "
                + "programmatic identifier, not a synonym", true)
            .stringProperty(NEW_NAME, "One object: unused 1C identifier; omit for EDT's automatic free name")
            .stringProperty(FROM_PREFIX, "Set: name prefix in the source, for example Old_; only with toPrefix")
            .stringProperty(TO_PREFIX, "Set: new prefix replacing fromPrefix; only with fromPrefix")
            .booleanProperty(CONFIRM, "Default false: preview only. True requires expectedHash from the same preview scope")
            .stringProperty(EXPECTED_HASH, "contentHash from preview; required with confirm=true")
            .objectArrayProperty(TRANSFER, "One object. Default []: keep incoming relations unchanged. Select {kind:'subsystem'|"
                + "'roleRights', owner:'Subsystem.X'|'Role.Y'} and preview that selection before confirming")
            .build()).getAsJsonObject();
        JsonObject item = JsonParser.parseString(JsonSchemaBuilder.object()
            .enumProperty("kind", "Relation to replicate", true, "subsystem", "roleRights")
            .stringProperty("owner", "Owner FQN from incomingRelations with transferSupport=supported", true)
            .build()).getAsJsonObject();
        item.addProperty("additionalProperties", false);
        schema.getAsJsonObject("properties").getAsJsonObject(TRANSFER).add("items", item);
        return GsonProvider.toJson(schema);
    }

    @Override
    public String getOutputSchema()
    {
        return JsonSchemaBuilder.object()
            .booleanProperty("success", "Whether the operation succeeded", true)
            .enumProperty("action", "Preview or applied native clone", "preview", "cloned")
            .stringProperty(McpKeys.PROJECT_NAME, "Set: source project")
            .stringProperty(FROM_PREFIX, "Prefix replaced in names and text")
            .stringProperty(TO_PREFIX, "Prefix put in its place")
            .objectArrayProperty("objects", "Set, per object: sourceFqn, fqn (the created FQN after cloning), renamed")
            .objectProperty("renames", "Set, plan counters: memberNames, modelStrings, moduleFiles, moduleTokens")
            .objectArrayProperty("moduleRewrites", "Source module files with replacements: file, tokens")
            .objectArrayProperty("unmatchedPrefixedNames", "Prefixed names in text that belong to no object of the "
                + "set: name, newName, file, line. They must exist in the destination under the new name")
            .booleanProperty("unmatchedTruncated", "True when unmatchedPrefixedNames lists only the first entries")
            .stringArrayProperty("addToSet", "On a refusal: source objects with the prefix to add to fqns")
            .stringProperty("sourceFqn", "One object: canonical source FQN")
            .stringProperty("fqn", "One object: actual created FQN, present after cloning")
            .stringProperty(TARGET_PROJECT_NAME, "Destination project of a cross-project clone")
            .stringArrayProperty("missingReferences", "On a cross-project refusal: referenced objects the destination "
                + "lacks")
            .stringProperty("contentHash", "Preview token covering source, disk, destination names and selected owners")
            .stringProperty("namePolicy", "callerSupplied or edtAutomatic")
            .objectArrayProperty("incomingRelations", "Incoming references grouped by kind; each has owner and transferSupport")
            .booleanProperty("referenceScanComplete", "Whether the indexed incoming reference scan was complete")
            .booleanProperty("supported", "Whether this source passed clone validation")
            .objectArrayProperty("resources", "Source file inventory, or destination files with expected hashes after cloning")
            .objectArrayProperty("codeReferences", "Literal source-name occurrences in copied text files: file and 1-based line")
            .objectArrayProperty("transferred", "Explicit relation selections applied")
            .objectArrayProperty("selectedTransfers", "Explicit selections included in this preview scope")
            .objectArrayProperty("notCopied", "Incoming relations left on the source")
            .integerProperty("modelObjects", "Number of owned model nodes inventoried")
            .stringProperty("codeReferencePolicy", "preserveText; no semantic BSL/query rewriting")
            .stringProperty("incomingReferencePolicy", "explicitSelection")
            .stringProperty("roleMembershipPolicy", "platformDefaultsExceptSelectedRows")
            .stringProperty("subsystemMembershipPolicy", "selectedOnly")
            .booleanProperty(KEY_PERSISTED, "True only after export drain and resource verification")
            .stringProperty("warning", "Runtime acceptance limits and partial-result recovery advice")
            .stringArrayProperty(WriteScope.RESULT_MEMBER, WriteScope.OUTPUT_SCHEMA_DESCRIPTION)
            .build();
    }

    @Override
    protected String validateRequest(Map<String, String> params)
    {
        String required = JsonUtils.requireArguments(params, McpKeys.PROJECT_NAME, FQNS);
        if (required != null)
        {
            return required;
        }
        if (isSet(params))
        {
            return validateSetRequest(params);
        }
        String error = MetadataClonePlan.requestError(onlyFqn(params),
            JsonUtils.extractStringArgument(params, NEW_NAME),
            JsonUtils.extractBooleanArgument(params, CONFIRM, false),
            JsonUtils.extractStringArgument(params, EXPECTED_HASH), params.get(TRANSFER));
        if (error == null)
        {
            error = CloneProjects.targetRequestError(JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME),
                params.containsKey(TARGET_PROJECT_NAME), JsonUtils.extractStringArgument(params, TARGET_PROJECT_NAME),
                JsonArrayArguments.extractObjectArray(params, TRANSFER));
        }
        return error == null ? null : ToolResult.error(error).toJson();
    }

    /** Whether the call clones a set: several objects, a prefix swap or an owned template. */
    static boolean isSet(Map<String, String> params)
    {
        List<String> fqns = JsonArrayArguments.extractArrayArgument(params, FQNS);
        return fqns == null || fqns.size() != 1 || params.containsKey(FROM_PREFIX) || params.containsKey(TO_PREFIX)
            || MetadataClonePlan.ownedTemplate(fqns.get(0));
    }

    private static String onlyFqn(Map<String, String> params)
    {
        return Objects.requireNonNull(JsonArrayArguments.extractArrayArgument(params, FQNS)).get(0);
    }

    private static String validateSetRequest(Map<String, String> params)
    {
        for (String single : List.of(NEW_NAME, TRANSFER))
        {
            if (params.containsKey(single))
            {
                return ToolResult.error(single + " applies to one top object. Omit it for a set, or clone the objects "
                    + "one by one; a set is renamed with fromPrefix and toPrefix.").toJson();
            }
        }
        String required = JsonUtils.requireArgument(params, TARGET_PROJECT_NAME,
            ": several objects, a prefix swap and owned templates are cloned only into another project.");
        if (required != null)
        {
            return required;
        }
        String error = CloneSetValidation.requestError(JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME),
            JsonUtils.extractStringArgument(params, TARGET_PROJECT_NAME),
            JsonArrayArguments.extractArrayArgument(params, FQNS),
            new CloneSetValidation.RequestedPrefixes(params.containsKey(FROM_PREFIX),
                JsonUtils.extractStringArgument(params, FROM_PREFIX), params.containsKey(TO_PREFIX),
                JsonUtils.extractStringArgument(params, TO_PREFIX)),
            JsonUtils.extractBooleanArgument(params, CONFIRM, false),
            JsonUtils.extractStringArgument(params, EXPECTED_HASH));
        return error == null ? null : ToolResult.error(error).toJson();
    }

    @Override
    protected boolean reportsWrittenObjectMarkers(Map<String, String> params)
    {
        return isSet(params);
    }

    /** Every exported object is a clone except the {@code Configuration} root that registers them. */
    @Override
    protected List<String> writtenObjectSlice(Map<String, String> params, List<String> exportedFqns)
    {
        List<String> slice = new ArrayList<>();
        for (String fqn : exportedFqns)
        {
            if (!"Configuration".equals(fqn))
            {
                slice.add(fqn);
            }
        }
        return slice;
    }

    @Override
    protected String beforeUiThreadOrError(Map<String, String> params)
    {
        return CloneProjects.exportGateError(JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME),
            JsonUtils.extractStringArgument(params, TARGET_PROJECT_NAME));
    }

    @Override
    protected String executeClone(Map<String, String> params, CloneCallEvidence evidence)
        throws Exception
    {
        if (isSet(params))
        {
            return executeSetClone(params, evidence);
        }
        String projectName = JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME);
        String fqn = MetadataTypeUtils.normalizeFqn(onlyFqn(params));
        String newName = JsonUtils.extractStringArgument(params, NEW_NAME);
        boolean confirm = JsonUtils.extractBooleanArgument(params, CONFIRM, false);
        String expectedHash = JsonUtils.extractStringArgument(params, EXPECTED_HASH);
        List<JsonObject> transfer = JsonArrayArguments.extractObjectArray(params, TRANSFER);
        ProjectContext ctx = resolveProjectAndScope(projectName);
        if (ctx.hasError())
        {
            return ctx.error;
        }
        if (EdtAccess.projects().getV8ProjectManager() == null)
        {
            return ToolResult.error("EDT's project manager is unavailable. Wait for the project to load "
                + "or restart EDT, then preview again.").toJson();
        }
        if (ctx.scope.isExternalObjects())
        {
            return ToolResult.error("Project '" + projectName + "' is an external-objects project. "
                + "Use list_projects and select a configuration or extension project; external-objects projects "
                + "are unsupported by clone_metadata.").toJson();
        }
        String target = JsonUtils.extractStringArgument(params, TARGET_PROJECT_NAME);
        if (CloneProjects.crossProject(projectName, target))
        {
            return executeIntoProject(ctx, target, fqn, newName, confirm, expectedHash, evidence);
        }
        return LocalCloneProject.execute(ctx.project, projectName,
            new LocalCloneProject.CloneSubject(fqn, newName, transfer), confirm, expectedHash, evidence);
    }

    private static String executeSetClone(Map<String, String> params, CloneCallEvidence evidence)
        throws Exception
    {
        String projectName = JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME);
        String targetName = JsonUtils.extractStringArgument(params, TARGET_PROJECT_NAME);
        List<String> fqns = new ArrayList<>();
        // validateRequest has already refused a call without fqns.
        for (String fqn : Objects.requireNonNull(JsonArrayArguments.extractArrayArgument(params, FQNS)))
        {
            fqns.add(MetadataTypeUtils.normalizeFqn(fqn));
        }
        String from = JsonUtils.extractStringArgument(params, FROM_PREFIX);
        String to = JsonUtils.extractStringArgument(params, TO_PREFIX);
        CloneSetPlan.Request request = new CloneSetPlan.Request(fqns, from == null ? PrefixRename.NONE : new PrefixRename(from, to),
            JsonUtils.extractBooleanArgument(params, CONFIRM, false),
            JsonUtils.extractStringArgument(params, EXPECTED_HASH));
        return CloneSetProjects.execute(projectName, targetName, request, evidence);
    }

    private String executeIntoProject(ProjectContext source, String targetName, String fqn, String newName,
        boolean confirm, String expectedHash, CloneCallEvidence evidence) throws Exception
    {
        String projectName = source.project.getName();
        String reload = com.ditrix.edt.mcp.server.utils.ProjectStateChecker.checkoutReloadErrorOrNull(targetName);
        if (reload != null)
        {
            return ToolResult.error(reload).toJson();
        }
        ProjectContext target = resolveProjectAndScope(targetName);
        if (target.hasError())
        {
            return target.error;
        }
        if (target.scope.isExternalObjects())
        {
            return ToolResult.error("Project '" + targetName + "' is an external-objects project. Use list_projects "
                + "and pass a configuration or extension project as targetProjectName; external-objects projects are "
                + "unsupported by clone_metadata.").toJson();
        }
        return new CrossCloneProjects(source.project, target.project, projectName, targetName, fqn, newName,
            confirm, expectedHash, evidence).execute();
    }

    @Override
    protected String refreshAfterExportAwait(Map<String, String> params, String result, boolean drainEstablished)
    {
        JsonObject response = JsonParser.parseString(result).getAsJsonObject();
        if (!"cloned".equals(resultString(response, "action")))
        {
            return result;
        }
        if (isSet(params))
        {
            return verifiedSet(response, drainEstablished);
        }
        String fqn = resultString(response, "fqn");
        String warning = resultString(response, "warning");
        if (!drainEstablished)
        {
            return CloneProblems.partial(fqn, "export completion is unobservable", warning);
        }
        // The clone lives in the destination of a cross-project clone, which the result names.
        String target = resultString(response, TARGET_PROJECT_NAME);
        JsonArray references = new JsonArray();
        try
        {
            String failure = CloneVerification.verifyCommittedClone(response,
                Map.of(fqn, resultString(response, "cloneModelHash")), resultString(response, "configurationFile"),
                resultString(response, "sourceFqn"), references, reason -> CloneProblems.partial(fqn, reason, warning),
                cloneVerification(target != null ? target : JsonUtils.extractStringArgument(params, McpKeys.PROJECT_NAME)));
            if (failure != null)
            {
                return failure;
            }
            response.remove("cloneModelHash");
            response.remove("configurationFile");
            response.remove("collection");
            response.add("codeReferences", references);
            response.addProperty(KEY_PERSISTED, true);
            return GsonProvider.toJson(response);
        }
        catch (Exception e)
        {
            return CloneProblems.partial(fqn, unwrapCauseMessage(e), warning);
        }
    }

    private String verifiedSet(JsonObject response, boolean drainEstablished)
    {
        String warning = resultString(response, "warning");
        if (response.has(CloneTemplateSet.TEMPLATE_OWNERS))
        {
            return verifiedTemplates(response, warning, drainEstablished);
        }
        Map<String, String> hashes = new LinkedHashMap<>();
        response.getAsJsonObject("cloneModelHashes").entrySet()
            .forEach(entry -> hashes.put(entry.getKey(), entry.getValue().getAsString()));
        List<String> fqns = new ArrayList<>(hashes.keySet());
        if (!drainEstablished)
        {
            return CloneProblems.partialSet(fqns, "export completion is unobservable", warning, true)
                .toJson();
        }
        String failure = CloneVerification.verifyCommittedClone(response, hashes,
            resultString(response, "configurationFile"), null, null,
            reason -> CloneProblems.partialSet(fqns, reason, warning, true).toJson(),
            cloneVerification(resultString(response, TARGET_PROJECT_NAME)));
        if (failure != null)
        {
            return failure;
        }
        response.remove("cloneModelHashes");
        response.remove("configurationFile");
        response.addProperty(KEY_PERSISTED, true);
        return GsonProvider.toJson(response);
    }

    private String verifiedTemplates(JsonObject response, String warning, boolean drainEstablished)
    {
        List<String> fqns = new ArrayList<>();
        response.getAsJsonArray("objects").forEach(entry -> fqns.add(entry.getAsJsonObject().get("fqn").getAsString()));
        String failure = drainEstablished ? CloneVerification.verifyCommittedResources(response,
            reason -> CloneProblems.partialSet(fqns, reason, warning, true).toJson(),
            cloneVerification(resultString(response, TARGET_PROJECT_NAME)))
            : CloneProblems.partialSet(fqns, "export completion is unobservable", warning, true).toJson();
        if (failure != null)
        {
            return failure;
        }
        response.remove(CloneTemplateSet.TEMPLATE_OWNERS);
        response.remove(CloneVerification.REGISTRATIONS);
        response.addProperty(KEY_PERSISTED, true);
        return GsonProvider.toJson(response);
    }

    protected CloneVerification.Verification cloneVerification(String projectName)
    {
        IProject project = com.ditrix.edt.mcp.server.utils.ProjectContext.of(projectName).project();
        return CloneVerification.verificationForProject(project);
    }

}
