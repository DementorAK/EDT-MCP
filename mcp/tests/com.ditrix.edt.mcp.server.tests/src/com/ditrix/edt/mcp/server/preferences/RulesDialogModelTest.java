// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import com.ditrix.edt.mcp.server.preferences.RulesDialogModel.FieldRow;
import com.ditrix.edt.mcp.server.preferences.RulesDialogModel.Problem;
import com.ditrix.edt.mcp.server.preferences.RulesDialogModel.View;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Rule;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.FieldFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.ObjectFacts;

public class RulesDialogModelTest
{
    private static final String PEOPLE = "Catalog.Individuals";
    private static final String NAMES = "InformationRegister.Names";
    private static final MetadataFacts FACTS = new MetadataFacts("Trade", List.of(
        new ObjectFacts(PEOPLE, "Individual", 50, false, Set.of(), List.of(field("LastName", "String", 20),
            field("Comment2", "String", 0), field("Color", "String", 10), field("Age", "Number", 0))),
        new ObjectFacts(NAMES, "Names", 0, true, Set.of(), List.of(
            new FieldFacts(null, "Person", MetadataFacts.DIMENSION, "Person", Set.of("CatalogRef.Individuals"), 0),
            field("Nickname", "String", 20)))));

    @Test
    public void testTheUserMarksTheCatalogsFirst()
    {
        RulesDialogModel model = new RulesDialogModel(null);
        assertFalse(model.isReady());
        model.setFacts(FACTS);
        assertFalse(model.isChanged());
        assertEquals(List.of(new RulesDialogModel.CatalogRow(PEOPLE, "Individual", 1)), model.catalogs());
        assertEquals(5, model.setSubjects(Set.of(PEOPLE)));
        assertTrue("the draft has to be saved by the user", model.isChanged());
        assertEquals("LastName #####", model.toRules().rule(PEOPLE, "LastName").template());
        assertEquals("Person", model.toRules().rule(NAMES, "Nickname").numberOf());
        assertEquals(Set.of(PEOPLE), model.toRules().subjects());
        assertEquals(2, model.objectCount());
    }

    @Test
    public void testUnmarkingTakesOnlyTheProposalsAway()
    {
        RulesDialogModel model = marked();
        model.set(model.rows(View.ALL, "color").get(0).fields(), Action.KEEP, null, null);
        assertEquals(0, model.setSubjects(Set.of()));
        assertEquals(Map.of(PEOPLE, Map.of("Color", Rule.of(Action.KEEP))), model.toRules().objects());
    }

    @Test
    public void testTheUserChoosesWhoseNumberItIs()
    {
        RulesDialogModel model = marked();
        List<FieldRow> nickname = model.rows(View.ALL, "nickname").get(0).fields();
        assertEquals(List.of("Person"), model.numberFields(nickname));
        model.set(nickname, Action.TEMPLATE, "Nick ###", "");
        assertNull(model.rule(nickname.get(0)).numberOf());
        model.set(nickname, Action.TEMPLATE, "Nick ###", "Person");
        assertEquals("Person", model.rule(nickname.get(0)).numberOf());
        List<FieldRow> all = model.rows(View.ALL, "").stream().flatMap(object -> object.fields().stream()).toList();
        assertEquals("different objects have no common field", List.of(), model.numberFields(all));
    }

    private static RulesDialogModel marked()
    {
        RulesDialogModel model = new RulesDialogModel(null);
        model.setFacts(FACTS);
        model.setSubjects(Set.of(PEOPLE));
        return model;
    }

    @Test
    public void testSavedDecisionsSurviveTheDraft()
    {
        RulesDialogModel model = new RulesDialogModel(new AnonymizationRules(Map.of(PEOPLE,
            Map.of("LastName", Rule.of(Action.KEEP), "Gone", Rule.of(Action.CLEAR))), Set.of(PEOPLE)));
        model.setFacts(FACTS);
        assertFalse("reading the metadata changes nothing", model.isChanged());
        assertEquals(1, model.missingCount());
        assertEquals("two fields, the description and the register were open", 4, model.addProposals());
        assertEquals(Action.KEEP, model.toRules().rule(PEOPLE, "LastName").action());
        assertEquals(0, model.addProposals());
    }

    @Test
    public void testViews()
    {
        RulesDialogModel model = new RulesDialogModel(null);
        model.setFacts(FACTS);
        assertEquals(List.of("Color", "Comment2", "Description", "LastName"), keys(model, View.ALL, "individuals"));
        assertEquals(List.of("Color"), keys(model, View.ALL, "COLOR"));
        assertEquals(List.of(), keys(model, View.ALL, "nothing"));
    }

    @Test
    public void testTemplateIsChecked()
    {
        RulesDialogModel model = new RulesDialogModel(null);
        model.setFacts(FACTS);
        List<FieldRow> color = model.rows(View.ALL, "color").get(0).fields();
        assertEquals(Problem.NO_DIGITS, model.set(color, Action.TEMPLATE, "Colour", null));
        assertEquals(Problem.TOO_LONG, model.set(color, Action.TEMPLATE, "Colour #####", null));
        assertNull(model.rule(color.get(0)));
        assertEquals(Problem.NONE, model.set(color, Action.TEMPLATE, "C ###", null));
        assertEquals(new Rule(Action.TEMPLATE, "C ###", null), model.rule(color.get(0)));
        assertEquals(Problem.NONE, model.set(color, Action.TEMPLATE, " ", null));
        assertEquals("Colo #####", model.rule(color.get(0)).template());
        assertEquals(Problem.NONE, model.set(color, null, null, null));
        assertNull(model.rule(color.get(0)));
    }

    @Test
    public void testNumberComesFromThePerson()
    {
        RulesDialogModel model = marked();
        List<FieldRow> nickname = model.rows(View.ALL, "nickname").get(0).fields();
        model.set(nickname, Action.TEMPLATE, "Nick ###", null);
        assertEquals("Person", model.rule(nickname.get(0)).numberOf());
    }

    @Test
    public void testDeletedRecordsReplaceTheFieldRules()
    {
        RulesDialogModel model = new RulesDialogModel(null);
        model.setFacts(FACTS);
        assertEquals(Problem.NOT_A_REGISTER, model.deleteRecords(Set.of(PEOPLE)));
        List<FieldRow> nickname = model.rows(View.ALL, "nickname").get(0).fields();
        model.set(nickname, Action.CLEAR, null, null);
        assertEquals(Problem.NONE, model.deleteRecords(Set.of(NAMES)));
        assertEquals(Map.of(AnonymizationRules.RECORDS, Rule.of(Action.DELETE)), model.toRules().objects().get(NAMES));
        model.set(nickname, Action.CLEAR, null, null);
        assertEquals(Map.of("Nickname", Rule.of(Action.CLEAR)), model.toRules().objects().get(NAMES));
    }

    private static List<String> keys(RulesDialogModel model, View view, String filter)
    {
        return model.rows(view, filter).stream().flatMap(object -> object.fields().stream()).map(FieldRow::key).toList();
    }

    private static FieldFacts field(String name, String type, int length)
    {
        return new FieldFacts(null, name, "attributes", name, Set.of(type), length);
    }
}
