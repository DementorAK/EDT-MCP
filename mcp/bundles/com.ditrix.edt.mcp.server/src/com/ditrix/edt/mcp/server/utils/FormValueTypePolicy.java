/**
 * Copyright (c) 2026 DitriX
 */
package com.ditrix.edt.mcp.server.utils;

import java.util.List;
import java.util.function.BiFunction;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EReference;

import com._1c.g5.v8.dt.form.model.AbstractFormAttribute;
import com._1c.g5.v8.dt.form.model.FormParameter;
import com._1c.g5.v8.dt.mcore.TypeDescription;
import com._1c.g5.v8.dt.mcore.TypeItem;
import com._1c.g5.v8.dt.mcore.TypeSet;
import com._1c.g5.v8.dt.mcore.util.McoreUtil;
import com._1c.g5.v8.dt.platform.core.typeinfo.TypeDescriptionInfo;
import com._1c.g5.v8.dt.platform.core.typeinfo.TypeDescriptionInfoWithCategories;
import com._1c.g5.v8.dt.platform.core.typeinfo.TypeProviderService;
import com.google.gson.JsonElement;

/** Checks form value types against the same provider and predicate as EDT's type editor. */
public final class FormValueTypePolicy
{
    public static final String INVALID_TYPE = "invalid-form-value-type"; //$NON-NLS-1$
    public static final String UNAVAILABLE = "unavailable-form-value-types"; //$NON-NLS-1$

    static BiFunction<EObject, EReference, TypeDescriptionInfoWithCategories> typeInfoSource =
        (owner, feature) -> TypeProviderService.INSTANCE.getTypeDescriptionInfo(owner, feature);

    /** The ready list of types the editor shows, built for the member as EDT's type dialog builds it. */
    static BiFunction<EObject, EReference, TypeDescriptionInfo> typeListSource =
        (owner, feature) -> TypeProviderService.INSTANCE.getTypeDescriptionInfoWithTypeInfo(owner,
            owner.eContainer(), feature, null);

    /** The types a type set stands for, seen from the member. */
    static BiFunction<TypeSet, EObject, List<? extends TypeItem>> contentSource = TypeSet::types;

    private FormValueTypePolicy()
    {
    }

    public record Problem(String code, String message)
    {
    }

    /** Reads only; the member and its type must be accessed within a BM transaction. */
    public static Problem check(EObject member, TypeDescription valueType)
    {
        if (!(member instanceof FormParameter || member instanceof AbstractFormAttribute)
            || valueType == null || valueType.getTypes().isEmpty())
        {
            return null;
        }
        String role = member instanceof FormParameter ? "parameter" : "attribute"; //$NON-NLS-1$ //$NON-NLS-2$
        try
        {
            EReference feature = (EReference)member.eClass().getEStructuralFeature("valueType"); //$NON-NLS-1$
            TypeDescriptionInfoWithCategories info = typeInfoSource.apply(member, feature);
            if (info == null)
            {
                return unavailable(role);
            }
            for (TypeItem type : valueType.getTypes())
            {
                String name = McoreUtil.getTypeName(type);
                if (name == null || name.isBlank())
                {
                    return unavailable(role);
                }
                if (!info.contains(type) && !acceptsObjectTypeSet(member, feature, info, type, name))
                {
                    return new Problem(INVALID_TYPE, "Type '" + name + "' is not offered by EDT's form " //$NON-NLS-1$ //$NON-NLS-2$
                        + role + " type picker. Remove it from valueType. " + arbitraryAdvice(role)); //$NON-NLS-1$
                }
            }
            return null;
        }
        catch (RuntimeException e)
        {
            return unavailable(role);
        }
    }

    /**
     * Whether the member takes a type set that names one object. For a parameter EDT narrows its list with
     * the same check of a single type, so the list loses these type sets although the platform loads them
     * there; a parameter therefore takes one when EDT offers every type it stands for.
     */
    private static boolean acceptsObjectTypeSet(EObject member, EReference feature,
        TypeDescriptionInfoWithCategories info, TypeItem type, String name)
    {
        if (!(type instanceof TypeSet set) || name.indexOf('.') < 0)
        {
            return false;
        }
        return isListed(member, feature, type)
            || member instanceof FormParameter && contentSource.apply(set, member).stream().allMatch(info::contains);
    }

    /**
     * Whether the editor's list has a type set that names one object ({@code DefinedType.Money},
     * {@code Characteristic.Kinds}). EDT lists it, but its check of a single type knows only the general
     * type sets ({@code CatalogRef}) and answers no, so for these the list itself is asked.
     */
    private static boolean isListed(EObject member, EReference feature, TypeItem type)
    {
        TypeDescriptionInfo list = typeListSource.apply(member, feature);
        if (list == null)
        {
            throw new IllegalStateException("EDT gave no type list"); //$NON-NLS-1$
        }
        return list.contains(type);
    }

    private static Problem unavailable(String role)
    {
        return new Problem(UNAVAILABLE, "Cannot check valueType against EDT's form " + role //$NON-NLS-1$
            + " type picker. Wait for project indexing to finish and retry; restart EDT if it persists."); //$NON-NLS-1$
    }

    private static String arbitraryAdvice(String role)
    {
        return "For an array or structure, declare the " + role //$NON-NLS-1$
            + " without a type (arbitrary, <valueType/>)."; //$NON-NLS-1$
    }

    /** Creation does not accept valueType; name the requested value and the supported next step. */
    public static String creationRefusal(JsonElement requested, boolean parameter)
    {
        String role = parameter ? "parameter" : "attribute"; //$NON-NLS-1$ //$NON-NLS-2$
        return "Cannot set valueType " + requested + " when creating a form " + role //$NON-NLS-1$ //$NON-NLS-2$
            + ". Create it without a type; use modify_metadata to select a type offered by EDT's form " //$NON-NLS-1$
            + role + " type picker. " + arbitraryAdvice(role); //$NON-NLS-1$
    }
}
