/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.utils;

import static com.ditrix.edt.mcp.server.utils.FormModelNames.*;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.emf.common.util.TreeIterator;
import org.eclipse.emf.ecore.EClass;
import org.eclipse.emf.ecore.EObject;

import com.google.gson.JsonElement;

/**
 * Checks an id a client gives a form element. The id must stay unique where the platform requires it:
 * among all items of the form, among its commands, and within one list of attributes or columns
 * (see {@link FormIdAllocation}). A taken id is refused, never passed to another element.
 */
public final class FormIdAssignment
{
    private static final int PREDEFINED_ID = -1;

    private FormIdAssignment()
    {
    }

    /** @return whether the property is the id of a form element */
    public static boolean isId(EObject member, String property)
    {
        return FEATURE_ID.equalsIgnoreCase(property) && member.eClass().getEStructuralFeature(FEATURE_ID) != null;
    }

    /**
     * Explains why the element cannot take the id.
     *
     * @param form the content form that owns the element
     * @param member the element
     * @param value the requested id
     * @return the refusal, or {@code null} when the id can be written
     */
    public static String refusal(EObject form, EObject member, JsonElement value)
    {
        Integer id = value == null || !value.isJsonPrimitive() ? null
            : MetadataPropertyValues.parseInteger(value.getAsString());
        if (id == null || id.intValue() <= 0)
        {
            return "'id' takes a positive whole number; got " + value + "."; //$NON-NLS-1$ //$NON-NLS-2$
        }
        int current = FormModelValues.intFeature(member, FEATURE_ID);
        if (current == id.intValue())
        {
            return null;
        }
        if (current == PREDEFINED_ID)
        {
            return "This element's id " + PREDEFINED_ID + " is fixed by the platform and cannot be changed."; //$NON-NLS-1$ //$NON-NLS-2$
        }
        if (!FormIdNormalizer.isFormObjectRenumberable(member))
        {
            return "The element is adopted from the base configuration: its id must stay the same as in the " //$NON-NLS-1$
                + "base form. Change the id only of elements the extension itself adds."; //$NON-NLS-1$
        }
        int max = 0;
        EObject holder = null;
        for (EObject other : idSpace(form, member))
        {
            int taken = FormModelValues.intFeature(other, FEATURE_ID);
            max = Math.max(max, taken);
            if (other != member && taken == id.intValue())
            {
                holder = other;
            }
        }
        return holder == null ? null : "The id " + id + " is already taken by '" //$NON-NLS-1$ //$NON-NLS-2$
            + FormModelValues.stringFeature(holder, FEATURE_NAME) + "' (" + holder.eClass().getName() //$NON-NLS-1$
            + ") and must stay unique. The highest id in use is " + max + "."; //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static List<EObject> idSpace(EObject form, EObject member)
    {
        for (String wide : new String[] { ECLASS_FORM_ITEM, ECLASS_FORM_COMMAND })
        {
            EClass type = FormModelAccess.formEClass(member, wide);
            if (type != null && type.isInstance(member))
            {
                List<EObject> result = new ArrayList<>();
                for (TreeIterator<EObject> it = form.eAllContents(); it.hasNext();)
                {
                    EObject next = it.next();
                    if (type.isInstance(next))
                    {
                        result.add(next);
                    }
                }
                return result;
            }
        }
        List<EObject> siblings = new ArrayList<>();
        for (EObject next : member.eContainer().eContents())
        {
            if (next.eContainingFeature() == member.eContainingFeature())
            {
                siblings.add(next);
            }
        }
        return siblings;
    }
}
