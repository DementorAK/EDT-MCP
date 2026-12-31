// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Rule;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.FieldFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.ObjectFacts;

/** The names here are of no known language on purpose: only types and marks may decide. */
public class RuleDraftTest
{
    private static final String REF = "CatalogRef.Xa";
    private static final Set<String> MARKED = Set.of("Catalog.Xa");
    private static final ObjectFacts XA = object("Catalog.Xa", 100, text("Qo", 12), text("Wu", 0), text("Zi", 3),
        field(null, "Line", "attributes", 40, "String"), field("Rows", "Line", "attributes", 40, "String"),
        field(null, "Born", "attributes", 0, "Date"));

    @Test
    public void nothingIsProposedUntilTheUserMarksACatalog()
    {
        RuleDraft.Result draft = RuleDraft.of(new MetadataFacts("P", List.of(XA)), Set.of());
        assertTrue(draft.rules().objects().isEmpty());
        assertTrue(draft.related().isEmpty());
    }

    @Test
    public void everyTextOfAMarkedCatalogGetsARule()
    {
        AnonymizationRules rules = draft(XA).rules();
        assertEquals(template("Xa title #####", null), rules.rule("Catalog.Xa", AnonymizationRules.DESCRIPTION));
        assertEquals(template("Qo #####", null), rules.rule("Catalog.Xa", "Qo"));
        assertEquals(template("Line #####", null), rules.rule("Catalog.Xa", "Rows.Line"));
        assertEquals("a text without a limit", Rule.of(Action.CLEAR), rules.rule("Catalog.Xa", "Wu"));
        assertEquals("no room for a number", Rule.of(Action.CLEAR), rules.rule("Catalog.Xa", "Zi"));
        assertNull(rules.rule("Catalog.Xa", "Born"));
        assertEquals(MARKED, rules.subjects());
    }

    @Test
    public void aSubordinateCatalogBelongsToTheMarkedOne()
    {
        ObjectFacts owned = new ObjectFacts("Catalog.Sub", "Sub", 50, false, Set.of(REF), List.of(text("Qo", 20)));
        AnonymizationRules rules = draft(XA, owned, object("Catalog.Other", 50, text("Qo", 20))).rules();
        assertEquals(template("Sub #####", null), rules.rule("Catalog.Sub", AnonymizationRules.DESCRIPTION));
        assertEquals(template("Qo #####", null), rules.rule("Catalog.Sub", "Qo"));
        assertNull(rules.objects().get("Catalog.Other"));
    }

    @Test
    public void aRegisterKeptByAPersonTakesTheNumberOfThePerson()
    {
        AnonymizationRules rules = draft(XA, object("InformationRegister.R", 0, dimension("Who", REF),
            dimension("Key", "String"), text("Qo", 50))).rules();
        assertEquals(template("Qo #####", "Who"), rules.rule("InformationRegister.R", "Qo"));
        assertEquals("a key is never cleared", Action.TEMPLATE, rules.rule("InformationRegister.R", "Key").action());
    }

    @Test
    public void twoPeopleInAKeyLeaveTheNumberOpen()
    {
        RuleDraft.Result draft = draft(XA,
            object("InformationRegister.Pair", 0, dimension("Who", REF), dimension("Whom", REF), text("Qo", 50)),
            object("InformationRegister.Keyed", 0, dimension("Who", REF), dimension("Whom", REF), dimension("Key", "String")));
        assertNull(draft.rules().rule("InformationRegister.Pair", "Qo").numberOf());
        assertNull("the record would lose its place", draft.rules().objects().get("InformationRegister.Keyed"));
        assertEquals(Set.of("InformationRegister.Keyed.Key"), draft.related());
    }

    @Test
    public void otherTextsNextToAReferenceAreOnlyListed()
    {
        ObjectFacts movements = new ObjectFacts("AccumulationRegister.M", "M", 0, false, Set.of(),
            List.of(dimension("Who", REF), text("Qo", 20)));
        RuleDraft.Result draft = draft(XA, movements,
            object("Document.D", 0, field(null, "Who", "attributes", 0, REF), text("Qo", 20), field("Rows", "Wu", "attributes", 20, "String")),
            object("InformationRegister.Any", 0, dimension("Who", REF, "DocumentRef.D"), text("Qo", 20)),
            object("Document.Far", 0, text("Qo", 20)));
        assertEquals(Set.of("Catalog.Xa"), draft.rules().objects().keySet());
        assertEquals(Set.of("AccumulationRegister.M.Qo", "Document.D.Qo", "InformationRegister.Any.Qo"), draft.related());
    }

    @Test
    public void aRuleSetByHandTakesTheOnlyReferenceNextToIt()
    {
        RuleDraft numbers = new RuleDraft(MARKED);
        FieldFacts header = text("Qo", 20);
        FieldFacts line = field("Rows", "Wu", "attributes", 20, "String");
        ObjectFacts one = object("Document.D", 0, field(null, "Who", "attributes", 0, REF), header, line);
        assertEquals("Who", numbers.numberOf(one, header));
        assertNull(numbers.numberOf(one, line));
        assertNull(numbers.numberOf(XA, text("Qo", 12)));
    }

    @Test
    public void aMixedFieldIsNotCleared()
    {
        AnonymizationRules rules = draft(object("Catalog.Xa", 0, field(null, "Mix", "attributes", 0, "String", "DocumentRef.D"))).rules();
        assertEquals(template("Mix #####", null), rules.rule("Catalog.Xa", "Mix"));
    }

    @Test
    public void theTemplateFitsTheField()
    {
        assertEquals("Surna #####", RuleDraft.template("Surname", 11));
        assertEquals("####", RuleDraft.template("Surname", 4));
        assertEquals("Surname #####", RuleDraft.template("Surname", 0));
    }

    private static RuleDraft.Result draft(ObjectFacts... objects)
    {
        return RuleDraft.of(new MetadataFacts("Project", List.of(objects)), MARKED);
    }

    private static Rule template(String text, String numberOf)
    {
        return new Rule(Action.TEMPLATE, text, numberOf);
    }

    private static ObjectFacts object(String fqn, int descriptionLength, FieldFacts... fields)
    {
        return new ObjectFacts(fqn, fqn.substring(fqn.indexOf('.') + 1) + " title", descriptionLength,
            fqn.startsWith("InformationRegister"), Set.of(), List.of(fields));
    }

    private static FieldFacts text(String name, int length)
    {
        return field(null, name, "attributes", length, "String");
    }

    private static FieldFacts dimension(String name, String... types)
    {
        return field(null, name, MetadataFacts.DIMENSION, 0, types);
    }

    private static FieldFacts field(String section, String name, String role, int length, String... types)
    {
        return new FieldFacts(section, name, role, name, Set.copyOf(Arrays.asList(types)), length);
    }
}
