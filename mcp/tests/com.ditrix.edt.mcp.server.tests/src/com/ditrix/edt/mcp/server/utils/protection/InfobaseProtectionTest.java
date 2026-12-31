// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.eclipse.jface.preference.PreferenceStore;
import org.junit.Test;

import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Access;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Entry;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Mark;

public class InfobaseProtectionTest
{
    private static final String TIME = "2026-12-29T10:00:00+03:00";
    private static final Map<String, Entry> ENTRIES = Map.of("file:real", new Entry("Real", true, null),
        "file:clean", new Entry("Clean", true, new Mark(TIME, List.of(), 20261229100000L)),
        "file:lost", new Entry("Lost", true, null, true), "file:free", new Entry("Free", false, null));

    @Test
    public void everythingIsOpenWhileTheModeIsOff()
    {
        InfobaseProtection off = new InfobaseProtection(false, ENTRIES);
        assertEquals(Access.OPEN, off.accessTo("file:real"));
        assertEquals(Access.OPEN, off.accessTo(null));
    }

    @Test
    public void onlyExcludedAndAnonymizedInfobasesAreReadable()
    {
        InfobaseProtection on = new InfobaseProtection(true, ENTRIES);
        assertEquals(Access.BLOCKED, on.accessTo("file:real"));
        assertEquals(Access.ANONYMIZED, on.accessTo("file:clean"));
        assertEquals(Access.OPEN, on.accessTo("file:free"));
    }

    @Test
    public void newAndUndeterminedInfobasesAreClosed()
    {
        InfobaseProtection on = new InfobaseProtection(true, ENTRIES);
        assertEquals(Access.BLOCKED, on.accessTo("file:new"));
        assertEquals(Access.BLOCKED, on.accessTo(null));
    }

    @Test
    public void savedSettingsReadBackTheSame()
    {
        PreferenceStore store = new PreferenceStore();
        new InfobaseProtection(true, ENTRIES).save(store);
        assertTrue(store.getBoolean(InfobaseProtection.PREF_ENABLED));
        assertEquals(ENTRIES, InfobaseProtection.parse(store.getString(InfobaseProtection.PREF_INFOBASES)));
    }

    /** The data has changed already, so the mark of one infobase is saved without the other choices of the page. */
    @Test
    public void markIsSavedForOneInfobaseWithItsControls()
    {
        PreferenceStore store = new PreferenceStore();
        new InfobaseProtection(true, ENTRIES).save(store);
        Entry marked = new Entry("Real", true, new Mark("2026-12-29T10:00:00+06:00",
            List.of(new InfobaseProtection.Control("Catalog.A", "ref", "Description", "P 1")), null));
        InfobaseProtection.saveMark(store, "file:real", marked); //$NON-NLS-1$
        Map<String, Entry> saved = InfobaseProtection.parse(store.getString(InfobaseProtection.PREF_INFOBASES));
        assertEquals(marked, saved.get("file:real")); //$NON-NLS-1$
        assertEquals(ENTRIES.get("file:free"), saved.get("file:free")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(store.getBoolean(InfobaseProtection.PREF_ENABLED));
    }

    @Test
    public void unreadableSettingsCloseEveryInfobase()
    {
        for (String broken : new String[] {"{", "[]", "{\"file:free\":1}", "{\"file:free\":{\"name\":\"x\"}}"})
        {
            Map<String, Entry> entries = InfobaseProtection.parse(broken);
            assertTrue(broken, entries.isEmpty());
            assertEquals(Access.BLOCKED, new InfobaseProtection(true, entries).accessTo("file:free"));
        }
        assertFalse(InfobaseProtection.parse(new InfobaseProtection(true, ENTRIES).toJson()).isEmpty());
    }
}
