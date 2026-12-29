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
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Mark;

public class ProtectionTabModelTest
{
    private static final InfobaseProtection NOTHING = new InfobaseProtection(true, Map.of());
    private static final Mark MARK = new Mark("t", List.of(), 1L);
    private static final Infobase FOUND = new Infobase("file:a", "A", List.of("P"));

    @Test
    public void turningTheModeOnLeavesTheTicksToTheUser()
    {
        ProtectionTabModel model = new ProtectionTabModel(new InfobaseProtection(false, Map.of()));
        model.setEnabled(true);
        model.add(List.of(FOUND));
        assertFalse(model.rows().get(0).checked());
        assertEquals(Access.OPEN, model.toProtection(NOTHING).accessTo("file:a"));
    }

    @Test
    public void anInfobaseAddedLaterIsTicked()
    {
        ProtectionTabModel model = new ProtectionTabModel(new InfobaseProtection(true, Map.of()));
        model.add(List.of(FOUND));
        assertTrue(model.rows().get(0).checked());
        assertEquals(Access.BLOCKED, model.toProtection(NOTHING).accessTo("file:a"));
    }

    @Test
    public void savedChoicesSurviveALaterListing()
    {
        ProtectionTabModel model = new ProtectionTabModel(new InfobaseProtection(true,
            Map.of("file:a", new Entry("Old name", false, null), "file:z", new Entry("Closed", true, MARK))));
        model.add(List.of(FOUND));
        assertEquals("A", model.rows().get(0).name());
        assertFalse(model.rows().get(0).checked());
        assertEquals("Closed", model.rows().get(1).name());
        assertEquals(Access.ANONYMIZED, model.toProtection(NOTHING).accessTo("file:z"));
    }

    /** Apply of a page that was open meanwhile must not bring a lost mark back, and a new mark must win. */
    @Test
    public void aMarkLostWhileThePageIsOpenStaysLost()
    {
        InfobaseProtection marked = new InfobaseProtection(true, Map.of("file:a", new Entry("A", true, MARK)));
        InfobaseProtection lost = new InfobaseProtection(true, Map.of("file:a", new Entry("A", true, null, true)));
        ProtectionTabModel model = new ProtectionTabModel(marked);
        assertEquals(lost, model.toProtection(lost));
        model.setMark("file:a", new Mark("later", List.of(), 2L));
        assertEquals(Access.ANONYMIZED, model.toProtection(lost).accessTo("file:a"));
        assertFalse(model.toProtection(lost).entries().get("file:a").replaced());
    }

    @Test
    public void theMarkCanBeSetAndRemoved()
    {
        ProtectionTabModel model = new ProtectionTabModel(new InfobaseProtection(true, Map.of()));
        model.add(List.of(FOUND));
        model.setMark("file:a", MARK);
        assertEquals(Access.ANONYMIZED, ProtectionTabModel.access(model.rows().get(0)));
        model.setMark("file:a", null);
        assertNull(model.rows().get(0).mark());
        model.setChecked("file:a", false);
        assertEquals(Access.OPEN, ProtectionTabModel.access(model.rows().get(0)));
    }
}
