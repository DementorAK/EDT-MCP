// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.ditrix.edt.mcp.server.utils.protection.ConnectedInfobases.Infobase;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Access;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Entry;

public class ProtectionTabModelTest
{
    private static final Infobase FOUND = new Infobase("file:a", "A", List.of("P"));

    @Test
    public void turningTheModeOnLeavesTheTicksToTheUser()
    {
        ProtectionTabModel model = new ProtectionTabModel(new InfobaseProtection(false, Map.of()));
        model.setEnabled(true);
        model.add(List.of(FOUND));
        assertFalse(model.rows().get(0).checked());
        assertEquals(Access.OPEN, model.toProtection().accessTo("file:a"));
    }

    @Test
    public void anInfobaseAddedLaterIsTicked()
    {
        ProtectionTabModel model = new ProtectionTabModel(new InfobaseProtection(true, Map.of()));
        model.add(List.of(FOUND));
        assertTrue(model.rows().get(0).checked());
        assertEquals(Access.BLOCKED, model.toProtection().accessTo("file:a"));
    }

    @Test
    public void savedChoicesSurviveALaterListing()
    {
        ProtectionTabModel model = new ProtectionTabModel(new InfobaseProtection(true,
            Map.of("file:a", new Entry("Old name", false, null), "file:z", new Entry("Closed", true, "t"))));
        model.add(List.of(FOUND));
        assertEquals("A", model.rows().get(0).name());
        assertFalse(model.rows().get(0).checked());
        assertEquals("Closed", model.rows().get(1).name());
        assertEquals(Access.ANONYMIZED, model.toProtection().accessTo("file:z"));
    }

    @Test
    public void theMarkCanBeSetAndRemoved()
    {
        ProtectionTabModel model = new ProtectionTabModel(new InfobaseProtection(true, Map.of()));
        model.add(List.of(FOUND));
        model.setAnonymizedAt("file:a", "t", List.of());
        assertEquals(Access.ANONYMIZED, ProtectionTabModel.access(model.rows().get(0)));
        model.setAnonymizedAt("file:a", null, List.of());
        assertNull(model.rows().get(0).anonymizedAt());
        model.setChecked("file:a", false);
        assertEquals(Access.OPEN, ProtectionTabModel.access(model.rows().get(0)));
    }
}
