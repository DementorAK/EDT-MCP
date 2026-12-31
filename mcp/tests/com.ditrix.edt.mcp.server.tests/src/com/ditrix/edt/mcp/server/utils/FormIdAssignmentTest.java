/**
 * MCP Server for EDT - Tests
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.utils;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.eclipse.emf.ecore.EObject;
import org.junit.Before;
import org.junit.Test;

import com._1c.g5.v8.dt.form.model.Form;
import com._1c.g5.v8.dt.form.model.FormAttribute;
import com._1c.g5.v8.dt.form.model.FormCommand;
import com._1c.g5.v8.dt.form.model.FormFactory;
import com._1c.g5.v8.dt.form.model.FormGroup;
import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;

/** Which ids {@link FormIdAssignment} lets a client give a form element. */
public class FormIdAssignmentTest
{
    private final Form form = FormFactory.eINSTANCE.createForm();
    private final FormGroup outer = FormFactory.eINSTANCE.createFormGroup();
    private final FormGroup inner = FormFactory.eINSTANCE.createFormGroup();
    private final FormAttribute attribute = FormFactory.eINSTANCE.createFormAttribute();
    private final FormCommand command = FormFactory.eINSTANCE.createFormCommand();

    @Before
    public void fillForm()
    {
        outer.setName("Outer"); //$NON-NLS-1$
        outer.setId(5);
        inner.setName("Inner"); //$NON-NLS-1$
        inner.setId(9);
        outer.getItems().add(inner);
        form.getItems().add(outer);
        attribute.setName("Data"); //$NON-NLS-1$
        attribute.setId(5);
        form.getAttributes().add(attribute);
        command.setName("Run"); //$NON-NLS-1$
        command.setId(5);
        form.getFormCommands().add(command);
    }

    private String refusal(EObject member, int id)
    {
        return FormIdAssignment.refusal(form, member, new JsonPrimitive(Integer.valueOf(id)));
    }

    @Test
    public void testAFreeOrOwnIdIsAccepted()
    {
        assertNull(refusal(inner, 120));
        assertNull(refusal(inner, 9));
    }

    @Test
    public void testAnItemIdIsUniqueAcrossTheWholeForm()
    {
        String nested = refusal(outer, 9);
        assertNotNull(nested);
        assertTrue(nested, nested.contains("'Inner'") && nested.contains("in use is 9")); //$NON-NLS-1$ //$NON-NLS-2$
        assertNotNull(refusal(inner, 5));
    }

    @Test
    public void testItemsAttributesAndCommandsAreNumberedApart()
    {
        assertNull(refusal(attribute, 9));
        assertNull(refusal(command, 9));

        FormAttribute second = FormFactory.eINSTANCE.createFormAttribute();
        second.setId(6);
        form.getAttributes().add(second);
        assertNotNull(refusal(second, 5));
        FormCommand other = FormFactory.eINSTANCE.createFormCommand();
        other.setId(6);
        form.getFormCommands().add(other);
        assertNotNull(refusal(other, 5));
    }

    @Test
    public void testAColumnIdIsUniqueWithinItsOwnList()
    {
        var column = FormFactory.eINSTANCE.createFormAttributeColumn();
        column.setId(1);
        attribute.getColumns().add(column);
        assertNull("the attribute's own id does not clash with a column", refusal(column, 5)); //$NON-NLS-1$

        var second = FormFactory.eINSTANCE.createFormAttributeColumn();
        second.setId(2);
        attribute.getColumns().add(second);
        assertNotNull(refusal(second, 1));
    }

    @Test
    public void testOnlyAPositiveWholeNumberIsAnId()
    {
        assertNotNull(refusal(inner, 0));
        assertNotNull(refusal(inner, -7));
        assertNotNull(FormIdAssignment.refusal(form, inner, new JsonPrimitive("abc"))); //$NON-NLS-1$
        assertNotNull(FormIdAssignment.refusal(form, inner, new JsonPrimitive(Double.valueOf(1.5))));
        assertNotNull(FormIdAssignment.refusal(form, inner, JsonNull.INSTANCE));
        assertNotNull(FormIdAssignment.refusal(form, inner, null));
    }

    @Test
    public void testAPredefinedOrAdoptedIdStays()
    {
        inner.setId(-1);
        assertNotNull(refusal(inner, 120));
        inner.setId(9);
        inner.setAdopted(Boolean.TRUE);
        assertNotNull(refusal(inner, 120));
    }

    @Test
    public void testOnlyAnElementWithAnIdHasTheProperty()
    {
        assertTrue(FormIdAssignment.isId(inner, "ID")); //$NON-NLS-1$
        assertFalse(FormIdAssignment.isId(form, "id")); //$NON-NLS-1$
        assertFalse(FormIdAssignment.isId(inner, "name")); //$NON-NLS-1$
    }
}
