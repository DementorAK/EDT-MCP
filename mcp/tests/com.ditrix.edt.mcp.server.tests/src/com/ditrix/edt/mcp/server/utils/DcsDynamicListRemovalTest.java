/**
 * MCP Server for EDT - Tests
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Before;
import org.junit.Test;

import com._1c.g5.v8.dt.dcs.model.schema.DataCompositionSchemaDataSetField;
import com._1c.g5.v8.dt.dcs.model.schema.DcsFactory;
import com._1c.g5.v8.dt.form.model.DynamicListExtInfo;
import com._1c.g5.v8.dt.form.model.FormFactory;
import com._1c.g5.v8.dt.platform.version.Version;

/** Removing one field, calculated field or parameter of a dynamic list by its exact address. */
public class DcsDynamicListRemovalTest
{
    private static final String ROOT = "Catalog.Items.Form.Main.Attribute.List"; //$NON-NLS-1$

    private final DynamicListExtInfo list = FormFactory.eINSTANCE.createDynamicListExtInfo();

    @Before
    public void fillList()
    {
        addField("Ref"); //$NON-NLS-1$
        addField("Code"); //$NON-NLS-1$
        var calculated = DcsFactory.eINSTANCE.createDataCompositionSchemaCalculatedField();
        calculated.setDataPath("Twice"); //$NON-NLS-1$
        calculated.setExpression("Code + Code"); //$NON-NLS-1$
        list.getCalculatedFields().add(calculated);
        var parameter = DcsFactory.eINSTANCE.createDataCompositionSchemaParameter();
        parameter.setName("Date"); //$NON-NLS-1$
        list.getParameters().add(parameter);
    }

    private void addField(String path)
    {
        DataCompositionSchemaDataSetField field = DcsFactory.eINSTANCE.createDataCompositionSchemaDataSetField();
        field.setDataPath(path);
        list.getFields().add(field);
    }

    private DcsDynamicListWriter.Result remove(String type, String pointer)
    {
        return DcsDynamicListWriter.plan(list, "remove", type, DcsAddress.parse(ROOT + pointer).address(), null, //$NON-NLS-1$
            new DcsPresentationParser.LanguageContext(List.of("en")), Version.LATEST); //$NON-NLS-1$
    }

    private void assertRefused(DcsDynamicListWriter.Result result, String... parts)
    {
        assertFalse(result.isSuccess());
        for (String part : parts)
        {
            assertTrue(result.error(), result.error().contains(part));
        }
    }

    @Test
    public void testEachItemKindIsRemovedAlone()
    {
        var field = remove("field", "#/fields/Ref"); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(field.error(), field.isSuccess());
        assertEquals(1, field.plan().appliedCounts().fields);
        var calculated = remove("calculatedField", "#/calculatedFields/Twice"); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(calculated.error(), calculated.isSuccess());
        assertEquals(1, calculated.plan().appliedCounts().calculatedFields);
        var parameter = remove("parameter", "#/parameters/Date"); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(parameter.error(), parameter.isSuccess());
        assertEquals(1, parameter.plan().appliedCounts().parameters);
        assertEquals("planning changes nothing", 2, list.getFields().size()); //$NON-NLS-1$

        var items = DcsDynamicItems.planRemoval(list, "fields", 0); //$NON-NLS-1$
        assertEquals("Code", ((DataCompositionSchemaDataSetField)items.fields().get(0)).getDataPath()); //$NON-NLS-1$
        assertEquals(1, items.fields().size());
        assertTrue(items.fieldsTouched() && !items.calculatedFieldsTouched() && !items.parametersTouched());
    }

    @Test
    public void testAFieldInUseIsKeptUnlessTheQuerySuppliesIt()
    {
        list.setAutoFillAvailableFields(false);
        assertRefused(remove("field", "#/fields/Code"), "Code", "#/calculatedFields/Twice"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        list.setAutoFillAvailableFields(true);
        var allowed = remove("field", "#/fields/Code"); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(allowed.error(), allowed.isSuccess());
    }

    @Test
    public void testAMissingOrInexactAddressIsRefused()
    {
        assertRefused(remove("field", "#/fields/Nothing"), "Nothing", "Ref, Code"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        assertRefused(remove("field", "#/fields"), "#/fields/<naturalKey>"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertRefused(remove("parameter", "#/fields/Ref"), "#/parameters/<naturalKey>"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        addField("Ref"); //$NON-NLS-1$
        assertRefused(remove("field", "#/fields/Ref"), "found 2"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        assertRefused(remove("dynamicList", "#/fields/Ref"), "#/listSettings"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }
}
