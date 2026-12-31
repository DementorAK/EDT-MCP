// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Set;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;

public class AnonymizationRulesTest
{
    @Rule
    public TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void testSavedRulesAreReadBack() throws IOException
    {
        AnonymizationRules rules = new AnonymizationRules(Map.of("Catalog.ФизическиеЛица",
            Map.of("Description", new AnonymizationRules.Rule(Action.TEMPLATE, "Физлицо #####", null),
                "Контакты.Адрес", AnonymizationRules.Rule.of(Action.CLEAR)),
            "InformationRegister.ФИО", Map.of("Имя", new AnonymizationRules.Rule(Action.TEMPLATE, "Имя #####", "Физлицо")),
            "InformationRegister.Склонения", Map.of(AnonymizationRules.RECORDS, AnonymizationRules.Rule.of(Action.DELETE)),
            "Catalog.Банки", Map.of("Адрес", AnonymizationRules.Rule.of(Action.KEEP))), Set.of("Catalog.ФизическиеЛица"));
        Path directory = folder.getRoot().toPath().resolve("new");
        assertNull(AnonymizationRules.load(directory, "Trade"));
        rules.save(directory, "Trade");
        rules.save(directory, "Trade");
        assertEquals(rules, AnonymizationRules.load(directory, "Trade"));
        assertNull("the rules belong to one project", AnonymizationRules.load(directory, "Other"));
        assertEquals("only the rules stay on disk", 1, directory.toFile().list().length);
    }

    @Test
    public void testDamagedFileIsNotTakenForNoRules() throws IOException
    {
        Path directory = folder.getRoot().toPath();
        for (String text : new String[] {"", "{", "{\"version\":2,\"objects\":{}}",
            "{\"version\":1,\"objects\":{\"Catalog.A\":{\"B\":{\"action\":\"other\"}}}}"})
        {
            Files.writeString(directory.resolve("Trade.json"), text);
            assertThrows(text, IOException.class, () -> AnonymizationRules.load(directory, "Trade"));
        }
    }
}
