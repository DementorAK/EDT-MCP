// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.Test;

import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Rule;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.FieldFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.ObjectFacts;

public class RuleDraftTest
{
    private static final ObjectFacts PEOPLE = object("Catalog.ФизическиеЛица", "Физическое лицо", 100,
        text("ИНН", 12), text("ДатаРождения", 0, "Date"));

    @Test
    public void testPersonKeepsOneNumberInRegisters()
    {
        RuleDraft.Result draft = draft(PEOPLE, object("InformationRegister.ФИОФизическихЛиц", "ФИО", 0,
            dimension("ФизическоеЛицо", "CatalogRef.ФизическиеЛица"), text("Фамилия", 50), text("Имя", 50), text("ФамилияДоИзменения", 50),
            text("ИмяДоИзменения", 50)));
        assertEquals("ИмяДоИзменения #####",
            draft.rules().rule("InformationRegister.ФИОФизическихЛиц", "ИмяДоИзменения").template());
        assertEquals(new Rule(Action.TEMPLATE, "Физическое лицо #####", null),
            draft.rules().rule("Catalog.ФизическиеЛица", AnonymizationRules.DESCRIPTION));
        assertEquals(new Rule(Action.TEMPLATE, "############", null), draft.rules().rule("Catalog.ФизическиеЛица", "ИНН"));
        assertEquals(new Rule(Action.TEMPLATE, "Фамилия #####", "ФизическоеЛицо"),
            draft.rules().rule("InformationRegister.ФИОФизическихЛиц", "Фамилия"));
        assertEquals("Имя #####", draft.rules().rule("InformationRegister.ФИОФизическихЛиц", "Имя").template());
        assertTrue(draft.similar().contains("Catalog.ФизическиеЛица.ДатаРождения"));
    }

    @Test
    public void testEnglishConfiguration()
    {
        RuleDraft.Result draft = draft(object("Catalog.Individuals", "Individual", 50, text("LastName", 30),
            text("FirstName", 30), text("TIN", 12), text("Phone", 20)),
            object("Catalog.Employees", "Employee", 50, text("Individual", 0, "CatalogRef.Individuals")));
        assertEquals("Individual #####",
            draft.rules().rule("Catalog.Individuals", AnonymizationRules.DESCRIPTION).template());
        assertEquals("LastName #####", draft.rules().rule("Catalog.Individuals", "LastName").template());
        assertEquals("FirstName #####", draft.rules().rule("Catalog.Individuals", "FirstName").template());
        assertEquals("############", draft.rules().rule("Catalog.Individuals", "TIN").template());
        assertEquals(Action.CLEAR, draft.rules().rule("Catalog.Individuals", "Phone").action());
        assertEquals("Individual", draft.rules().rule("Catalog.Employees", AnonymizationRules.DESCRIPTION).numberOf());
    }

    @Test
    public void testRecordsThatCannotBeRewrittenAreDeleted()
    {
        RuleDraft.Result draft = draft(PEOPLE, object("Catalog.Организации", "Организация", 100, text("ИНН", 12)),
            object("InformationRegister.СклоненияПредставленийОбъектов", "Склонения", 0,
                dimension("ХешПредставления", "String"), text("РодительныйПадеж", 0)),
            object("InformationRegister.ЗастрахованныеЛица", "Лица", 0,
                dimension("Страхователь", "CatalogRef.Организации"), dimension("СНИЛС", "String"),
                dimension("ФИО", "String")));
        assertEquals(Rule.of(Action.DELETE), draft.rules()
            .rule("InformationRegister.СклоненияПредставленийОбъектов", AnonymizationRules.RECORDS));
        assertEquals("people of one company must not become one person", Rule.of(Action.DELETE),
            draft.rules().rule("InformationRegister.ЗастрахованныеЛица", AnonymizationRules.RECORDS));
    }

    @Test
    public void testRecordsOfADocumentAreNeverDeleted()
    {
        RuleDraft.Result draft = draft(new ObjectFacts("AccumulationRegister.Движения", "Движения", 0, false,
            List.of(dimension("НомерСчета", "String"))));
        assertTrue(draft.rules().objects().isEmpty());
        assertEquals(Set.of("AccumulationRegister.Движения.НомерСчета"), draft.similar());
    }

    @Test
    public void testNamesThatOnlyLookAlikeGetNoRule()
    {
        RuleDraft.Result draft = draft(object("Catalog.Файлы", "Файл", 100, text("ИмяФайла", 100), text("Имя", 100),
            text("АдресСервера", 100), text("УдалитьФамилия", 50)),
            object("Catalog.Банки", "Банк", 100, text("Адрес", 100), text("ИНН", 12)),
            object("Catalog.Пользователи", "Пользователь", 100, text("Фамилия", 50)),
            object("Document.Счет", "Счет", 0, text("НомерСчетаФактуры", 20), text("Номер", 20)));
        assertTrue(draft.rules().objects().toString(), draft.rules().objects().isEmpty());
        assertEquals(Set.of("Catalog.Файлы.УдалитьФамилия", "Catalog.Банки.Адрес", "Catalog.Банки.ИНН"), draft.similar());
    }

    @Test
    public void testSignerDoesNotGiveTheNumber()
    {
        RuleDraft.Result draft = draft(PEOPLE, object("Document.Заявление", "Заявление", 0,
            text("Руководитель", 0, "CatalogRef.ФизическиеЛица"), text("Фамилия", 50)));
        assertNull(draft.rules().rule("Document.Заявление", "Фамилия").numberOf());
    }

    @Test
    public void testIdentityDocumentNeedsSeriesAndNumber()
    {
        RuleDraft.Result draft = draft(object("InformationRegister.Документы", "Документы", 0,
            text("ДокументСерия", 14), text("ДокументНомер", 14)));
        assertEquals("##############", draft.rules().rule("InformationRegister.Документы", "ДокументНомер").template());
    }

    @Test
    public void testTemplateFitsTheField()
    {
        assertEquals("Фамил #####", RuleDraft.template("Фамилия", 11));
        assertEquals("####", RuleDraft.template("Фамилия", 4));
        assertEquals("Фамилия #####", RuleDraft.template("Фамилия", 0));
    }

    @Test
    public void testWords()
    {
        assertEquals(List.of("инн", "плательщика"), RuleDraft.words("ИННПлательщика"));
        assertEquals(List.of("доверитель", "фл", "снилс"), RuleDraft.words("ДоверительФЛ_СНИЛС"));
        assertEquals(List.of("last", "name"), RuleDraft.words("LastName"));
    }

    private static RuleDraft.Result draft(ObjectFacts... objects)
    {
        return RuleDraft.of(new MetadataFacts("Project", List.of(objects)));
    }

    private static ObjectFacts object(String fqn, String title, int descriptionLength, FieldFacts... fields)
    {
        return new ObjectFacts(fqn, title, descriptionLength, fqn.startsWith("InformationRegister"), List.of(fields));
    }

    private static FieldFacts text(String name, int length)
    {
        return text(name, length, "String");
    }

    private static FieldFacts text(String name, int length, String type)
    {
        return new FieldFacts(null, name, "attributes", name, Set.of(type), length);
    }

    private static FieldFacts dimension(String name, String type)
    {
        return new FieldFacts(null, name, MetadataFacts.DIMENSION, name, Set.of(type), 0);
    }
}
