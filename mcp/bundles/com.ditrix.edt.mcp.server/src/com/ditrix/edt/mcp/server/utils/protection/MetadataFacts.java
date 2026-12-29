// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.util.List;
import java.util.Set;

/**
 * What the rules of anonymization need to know about a configuration: its objects with stored data and their fields.
 *
 * @param project the configuration project
 * @param objects the objects, those added by the extension projects of the configuration included
 */
public record MetadataFacts(String project, List<ObjectFacts> objects)
{
    /** How the type of a reference to a catalog begins. */
    public static final String CATALOG_REFERENCE = "CatalogRef."; //$NON-NLS-1$

    /** The role of a field that is a dimension of a register. */
    public static final String DIMENSION = "dimensions"; //$NON-NLS-1$

    /**
     * One object.
     *
     * @param fqn its English full name, such as {@code Catalog.Name}
     * @param title what one record of it is called in the default language
     * @param descriptionLength the length of the standard description, 0 when there is none
     * @param independent whether it is an information register whose records are written without a document
     * @param owners the reference types of the objects a subordinate catalog belongs to
     * @param fields its fields, those of the tabular sections included
     */
    public record ObjectFacts(String fqn, String title, int descriptionLength, boolean independent,
        Set<String> owners, List<FieldFacts> fields)
    {
        /** @return the English type word of the full name */
        public String kind()
        {
            return fqn.substring(0, fqn.indexOf('.'));
        }

        /** @return the object's own name */
        public String name()
        {
            return fqn.substring(fqn.indexOf('.') + 1);
        }
    }

    /**
     * One field.
     *
     * @param section its tabular section, or {@code null}
     * @param role the collection it comes from, such as {@link #DIMENSION}
     * @param title its synonym in the default language, or its name
     * @param types English type names; a defined type is replaced with the types it holds
     * @param length the greatest length of a string, 0 when it is not limited
     */
    public record FieldFacts(String section, String name, String role, String title, Set<String> types, int length)
    {
        /** @return the key of this field in the rules of its object */
        public String key()
        {
            return section == null ? name : section + '.' + name;
        }

        /** @return whether the field can hold text */
        public boolean text()
        {
            return types.contains("String"); //$NON-NLS-1$
        }
    }
}
