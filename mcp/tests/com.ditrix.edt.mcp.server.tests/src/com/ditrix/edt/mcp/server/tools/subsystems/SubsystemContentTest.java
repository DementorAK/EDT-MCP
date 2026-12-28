/**
 * MCP Server for EDT - Tests
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.subsystems;

import com.ditrix.edt.mcp.server.tools.impl.SubsystemUtilsTest;
import com.ditrix.edt.mcp.server.tools.impl.GetSubsystemsTool;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertFalse;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import com._1c.g5.v8.dt.metadata.mdclass.Configuration;
import com._1c.g5.v8.dt.metadata.mdclass.MdClassFactory;
import com._1c.g5.v8.dt.metadata.mdclass.Subsystem;
import com.ditrix.edt.mcp.server.utils.MdNameNormalizer;
import com.ditrix.edt.mcp.server.utils.MetadataPropertyApplier;
import com.ditrix.edt.mcp.server.utils.MetadataScope;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Tests for {@link SubsystemContent}.
 * <p>
 * Covers tool metadata, the input/output schema, the on-demand guide, the pure
 * {@code getResultFileName} file-name derivation, and the projectName/subsystemFqn
 * required-argument validation that returns before the first
 * {@code PlatformUI.getWorkbench()} call (the EDT boundary). Resolving the project needs a
 * live workspace and is covered by the E2E suite; what follows it ({@code renderContent}) is
 * pinned here on an in-memory configuration for the refusal of an address that names no
 * subsystem (issue #708).
 */
public class SubsystemContentTest
{
    @Test
    public void testGuideHasMigratedDetail()
    {
        String guide = new GetSubsystemsTool().getGuide();
        assertNotNull(guide);
        assertTrue(guide.length() > 0);
        // Detail moved out of the slimmed description/schema into the on-demand guide.
        assertTrue(guide.contains("recursive")); //$NON-NLS-1$
        assertTrue(guide.contains("Subsystem.Sales.Subsystem.Orders")); //$NON-NLS-1$
        assertTrue(guide.contains("without duplicates")); //$NON-NLS-1$
    }

    @Test
    public void testGuideDocumentsParametersAndSections()
    {
        // Pin the guide vocabulary agents key off: it must document the two optional params and the
        // three Markdown output sections the formatter emits.
        String guide = new GetSubsystemsTool().getGuide();
        assertTrue("guide must document the language param", guide.contains("language")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue("guide must document subsystemFqn", guide.contains("subsystemFqn")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue("guide must document the Properties section", guide.contains("Properties")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue("guide must document the Content section", guide.contains("Content")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue("guide must document the Child Subsystems section", //$NON-NLS-1$
            guide.contains("Child Subsystems")); //$NON-NLS-1$
    }

    // ==================== getResultFileName (pure helper, no live workbench needed) =================

    // ==================== Argument validation (no live workbench needed) ====================

    @Test
    public void testMissingProjectName()
    {
        Map<String, String> params = new HashMap<>();
        String result = new SubsystemContent().execute(params);
        assertTrue(result.contains("projectName is required")); //$NON-NLS-1$
    }

    @Test
    public void testMissingProjectNameCarriesDiscoveryHint()
    {
        // projectName is an enumerable parameter, so its required-error carries the list_projects hint.
        Map<String, String> params = new HashMap<>();
        String result = new SubsystemContent().execute(params);
        assertTrue("projectName error must point at list_projects", //$NON-NLS-1$
            result.contains("list_projects")); //$NON-NLS-1$
    }

    @Test
    public void testMissingSubsystemFqn()
    {
        Map<String, String> params = new HashMap<>();
        params.put("projectName", "MyProject"); //$NON-NLS-1$ //$NON-NLS-2$
        String result = new SubsystemContent().execute(params);
        assertTrue(result.contains("subsystemFqn is required")); //$NON-NLS-1$
    }

    @Test
    public void testMissingSubsystemFqnCarriesExampleHint()
    {
        // The subsystemFqn guard appends an inline example so the caller learns the FQN shape.
        Map<String, String> params = new HashMap<>();
        params.put("projectName", "MyProject"); //$NON-NLS-1$ //$NON-NLS-2$
        String result = new SubsystemContent().execute(params);
        assertTrue("subsystemFqn error must include the 'Subsystem.Sales' example", //$NON-NLS-1$
            result.contains("Subsystem.Sales")); //$NON-NLS-1$
    }

    @Test
    public void testBlankProjectNameIsTreatedAsMissing()
    {
        // A blank projectName is rejected by the same required-argument guard (empty == missing),
        // returning before the workbench is touched.
        Map<String, String> params = new HashMap<>();
        params.put("projectName", ""); //$NON-NLS-1$ //$NON-NLS-2$
        params.put("subsystemFqn", "Subsystem.Sales"); //$NON-NLS-1$ //$NON-NLS-2$
        String result = new SubsystemContent().execute(params);
        assertTrue("blank projectName must fail the required-argument guard", //$NON-NLS-1$
            result.contains("projectName is required")); //$NON-NLS-1$
    }

    @Test
    public void testValidationErrorIsStructuredJson()
    {
        // The required-argument guard returns a structured ToolResult error payload, not Markdown,
        // so the protocol layer can divert it to an isError result.
        Map<String, String> params = new HashMap<>();
        String result = new SubsystemContent().execute(params);
        assertTrue("validation error must be a JSON object", //$NON-NLS-1$
            result.trim().startsWith("{") && result.contains("\"error\"")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    // ==================== an address that names no subsystem (issue #708) ====================

    /** Sales -> Orders, linked both ways as the platform links a nested subsystem. */
    private static Configuration salesWithOrders()
    {
        Configuration config = MdClassFactory.eINSTANCE.createConfiguration();
        Subsystem sales = MdClassFactory.eINSTANCE.createSubsystem();
        sales.setName("Sales"); //$NON-NLS-1$
        Subsystem orders = MdClassFactory.eINSTANCE.createSubsystem();
        orders.setName("Orders"); //$NON-NLS-1$
        sales.getSubsystems().add(orders);
        orders.setParentSubsystem(sales);
        config.getSubsystems().add(sales);
        return config;
    }

    @Test
    public void testAnAddressThatNamesNoSubsystemIsRefusedWithTheSharedSentence()
    {
        // The "subsystem not found" modify_metadata gives for the same address: the address as
        // written, then how subsystems are addressed - a nested chain at any depth, either token
        // language - where this tool's own text used to claim the type token must be 'Subsystem'.
        Configuration config = salesWithOrders();
        for (String fqn : new String[] { "Subsystem.Sales.Subsystem.Missing", "Catalog.Catalog" }) //$NON-NLS-1$ //$NON-NLS-2$
        {
            JsonObject error = JsonParser.parseString(
                new SubsystemContent().renderContent(config, fqn, false, null)).getAsJsonObject();
            assertFalse(fqn, error.get("success").getAsBoolean()); //$NON-NLS-1$
            assertEquals("Subsystem not found: " + fqn + ". " + SubsystemUtilsTest.ADDRESSING_HINT_TEXT + ".", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                error.get("error").getAsString()); //$NON-NLS-1$
        }
        // The control: an address that names a subsystem renders it - a nested one included.
        String nested = new SubsystemContent().renderContent(config, "Subsystem.Sales.Subsystem.Orders", //$NON-NLS-1$
            false, null);
        assertTrue(nested, nested.startsWith("# Subsystem: Orders")); //$NON-NLS-1$
    }

    // ==================== property rows carry model feature names ====================

    /** Orders under Sales with every optional row set. */
    private static Configuration ordersWithEveryProperty()
    {
        Configuration config = salesWithOrders();
        var english = MdClassFactory.eINSTANCE.createLanguage();
        english.setName("English");
        english.setLanguageCode("en");
        config.getLanguages().add(english);
        Subsystem orders = config.getSubsystems().get(0).getSubsystems().get(0);
        orders.getSynonym().put("en", "Order desk");
        orders.setComment("a | b");
        orders.setIncludeInCommandInterface(true);
        orders.setIncludeHelpInContents(false);
        orders.setUseOneCommand(true);
        orders.getExplanation().put("en", "Handles orders");
        return config;
    }

    @Test
    public void propertyRowsAreLabelledByFeatureName()
    {
        String md = new SubsystemContent().renderContent(ordersWithEveryProperty(),
            "Subsystem.Sales.Subsystem.Orders", false, "en");
        assertEquals("# Subsystem: Orders (Order desk)\n\n## Properties\n\n"
            + "| Property | Value |\n|----------|-------|\n"
            + "| FQN | Subsystem.Sales.Subsystem.Orders |\n"
            + "| name | Orders |\n"
            + "| synonym | Order desk |\n"
            + "| comment | a \\| b |\n"
            + "| includeInCommandInterface | Yes |\n"
            + "| includeHelpInContents | No |\n"
            + "| useOneCommand | Yes |\n"
            + "| explanation | Handles orders |\n"
            + "| parentSubsystem | Sales |\n\n"
            + "## Content \u2014 0 objects\n\n*No objects in this subsystem.*\n\n", md);
        for (String old : List.of("| Name |", "| Synonym |", "| Comment |", "Include In Command Interface",
            "Include Help In Contents", "Use One Command", "| Explanation |", "Parent Subsystem"))
        {
            assertFalse(old, md.contains(old));
        }
    }

    @Test
    public void tableHeadersStayHeaders()
    {
        Configuration config = salesWithOrders();
        var catalog = MdClassFactory.eINSTANCE.createCatalog();
        catalog.setName("Goods");
        config.getSubsystems().get(0).getContent().add(catalog);
        String md = new SubsystemContent().renderContent(config, "Subsystem.Sales", false, "en");
        assertTrue(md, md.contains("| Type | Name | Synonym | FQN |\n"));
        assertTrue(md, md.contains("| FQN | Synonym | Content | Children |\n"));
    }

    @Test
    public void printedLabelsAreWhatModifyMetadataTakes()
    {
        Configuration config = ordersWithEveryProperty();
        String md = new SubsystemContent().renderContent(config, "Subsystem.Sales.Subsystem.Orders", false, "en");
        List<String> labels = new ArrayList<>();
        for (String line : md.substring(md.indexOf("|-"), md.indexOf("## Content")).split("\n"))
        {
            if (line.startsWith("| "))
            {
                labels.add(line.split(" \\| ")[0].substring(2));
            }
        }
        assertEquals("FQN", labels.remove(0));
        assertEquals(8, labels.size());
        Map<String, String> values = Map.of("synonym", "Desk", "comment", "note", "includeInCommandInterface", "false",
            "includeHelpInContents", "true", "useOneCommand", "false", "explanation", "Text",
            "parentSubsystem", "Subsystem.Sales");
        for (String label : labels)
        {
            JsonObject property = new JsonObject();
            property.addProperty("name", label);
            property.addProperty("value", values.getOrDefault(label, "Renamed"));
            property.addProperty("language", "en");
            List<MetadataPropertyApplier.PreparedChange> changes = new ArrayList<>();
            String error = MetadataPropertyApplier.prepare(
                new MetadataPropertyApplier.PrepareContext(null, MetadataScope.ofConfiguration(config), config, null, null),
                MdClassFactory.eINSTANCE.createSubsystem(), null, property, changes, new MdNameNormalizer.Report(false),
                false);
            if ("name".equals(label))
            {
                assertTrue(error, error.contains("rename_metadata_object"));
                continue;
            }
            assertNull(label + ": " + error, error);
            assertEquals(label, 1, changes.size());
        }
    }

    @Test
    public void testWindowedReadRunsOnTheCallingThreadInsideABmRead() throws Exception
    {
        try (var fixture = new com.ditrix.edt.mcp.server.utils.HeadlessReadFixture())
        {
            String result = fixture.callWindowed(new GetSubsystemsTool(),
                Map.of("subsystemFqn", "Subsystem.Sales")); //$NON-NLS-1$ //$NON-NLS-2$
            assertNotNull(result);
            fixture.assertWindowedReadsStayedOnCaller(false);
        }
    }

    @Test
    public void largeContentNamesOnlySupportedArguments()
    {
        Configuration config = salesWithOrders();
        var catalog = MdClassFactory.eINSTANCE.createCatalog();
        catalog.setName("X".repeat(100_001));
        config.getSubsystems().get(0).getContent().add(catalog);
        String md = new SubsystemContent().renderContent(config, "Subsystem.Sales", true, null);
        assertTrue(md.contains("use recursive:false and read each child by its own subsystemFqn."));
        assertFalse(md.contains("offset"));
    }

    @Test
    public void adoptedContentIsNotTheWholeSubsystem()
    {
        Configuration config = salesWithOrders();
        config.getSubsystems().get(0).setObjectBelonging(com._1c.g5.v8.dt.metadata.mdclass.ObjectBelonging.ADOPTED);
        for (String fqn : new String[] { "Subsystem.Sales", "Подсистема.Sales" })
        {
            String result = new SubsystemContent().renderContent(config, fqn, false, null);
            assertTrue(result, result.startsWith("**Extension scope:** This extension's additions to the adopted subsystem only."));
        }
    }
}
