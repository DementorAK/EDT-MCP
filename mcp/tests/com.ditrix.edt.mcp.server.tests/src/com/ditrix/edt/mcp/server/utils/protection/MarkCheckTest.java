// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.eclipse.debug.core.ILaunch;
import org.eclipse.jface.preference.PreferenceStore;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.ditrix.edt.mcp.server.Activator;
import com.ditrix.edt.mcp.server.ActivatorSwap;
import com.ditrix.edt.mcp.server.host.PluginState;
import com.ditrix.edt.mcp.server.utils.anonymization.InfobaseAnonymizer;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Access;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Control;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Entry;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Mark;

/** Tests {@link MarkCheck}. */
public class MarkCheckTest
{
    private static final Control CONTROL = new Control("Catalog.A", "ref", "Description", "A 1");
    private static final Long LOG_START = 20261229220000L;

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    private final PreferenceStore store = new PreferenceStore();
    private final List<String> compared = new ArrayList<>();
    private final ILaunch launch = mock(ILaunch.class);
    private ActivatorSwap swap;
    private Path log;
    private String address;

    @Before
    public void prepare() throws Exception
    {
        swap = ActivatorSwap.install(activator -> when(activator.getPreferenceStore()).thenReturn(store));
        PluginState.install(Activator::getDefault);
        Path base = temporary.newFolder("base").toPath();
        log = Files.createDirectory(base.resolve("1Cv8Log")).resolve("20261227000000.lgp");
        address = InfobaseAddress.ofDirectory(base);
        logBegins(LOG_START);
        mark(List.of(CONTROL));
        answers("");
    }

    @After
    public void restore() throws Exception
    {
        MarkCheck.install(InfobaseAnonymizer::differs);
        swap.close();
    }

    private void logBegins(Long time) throws IOException
    {
        Files.writeString(log, "{" + time + ",N,\r\n");
    }

    private void mark(List<Control> control)
    {
        new InfobaseProtection(true, Map.of(address, new Entry("Base", true, new Mark("t", control, LOG_START)))).save(store);
    }

    private void answers(String differs)
    {
        MarkCheck.install((infobase, control) -> {
            compared.add(infobase + control);
            return differs;
        });
    }

    private String verify(ILaunch client)
    {
        return MarkCheck.verify(InfobaseProtection.current(), address, client);
    }

    private Access access()
    {
        return InfobaseProtection.current().accessTo(address);
    }

    @Test
    public void theReferencesAreComparedOnceForEachClient()
    {
        assertFalse(MarkCheck.verified(InfobaseProtection.current(), address, launch));
        assertNull(verify(launch));
        assertNull(verify(launch));
        assertEquals(List.of(address + List.of(CONTROL)), compared);
        assertTrue(MarkCheck.verified(InfobaseProtection.current(), address, launch));
        assertNull(verify(mock(ILaunch.class)));
        assertEquals(2, compared.size());
        assertEquals(Access.ANONYMIZED, access());
    }

    @Test
    public void anotherTextTakesTheMarkAway()
    {
        answers("Catalog.A");
        assertNull(verify(launch));
        assertEquals(Access.BLOCKED, access());
        String refusal = InfobaseDataGuard.refusal(InfobaseProtection.current(), () -> address);
        assertTrue(refusal, refusal.contains("has lost the mark"));
    }

    @Test
    public void aFailedComparisonRefusesOnceAndKeepsTheMark()
    {
        MarkCheck.install((infobase, control) -> {
            throw new IOException("the infobase is busy");
        });
        String refusal = verify(launch);
        assertNotNull(refusal);
        assertTrue(refusal, refusal.contains("the infobase is busy"));
        assertEquals(Access.ANONYMIZED, access());
        assertFalse(MarkCheck.verified(InfobaseProtection.current(), address, launch));
        answers("");
        assertNull(verify(launch));
    }

    @Test
    public void anOlderLogTakesTheMarkAwayWithoutAClient() throws Exception
    {
        assertNull(verify(null));
        assertEquals(Access.ANONYMIZED, access());
        logBegins(LOG_START - 1);
        assertFalse(MarkCheck.verified(InfobaseProtection.current(), address, launch));
        assertNull(verify(null));
        assertEquals(Access.BLOCKED, access());
        assertTrue(InfobaseProtection.current().entries().get(address).replaced());
        assertTrue(compared.isEmpty());
    }

    @Test
    public void aLogThatWasClearedLaterOrIsGoneProvesNothing() throws Exception
    {
        logBegins(LOG_START + 1);
        assertNull(verify(null));
        Files.delete(log);
        assertNull(verify(null));
        assertEquals(Access.ANONYMIZED, access());
    }

    @Test
    public void aMarkSetByHandHasOnlyTheLogToCheck()
    {
        mark(List.of());
        assertTrue(MarkCheck.verified(InfobaseProtection.current(), address, launch));
        assertNull(verify(launch));
        assertTrue(compared.isEmpty());
    }

    @Test
    public void aNewMarkTakesTheStartOfTheLog() throws Exception
    {
        assertEquals(LOG_START, MarkCheck.logStart(address));
        assertNull(MarkCheck.logStart("server:a/b"));
        Files.delete(log);
        assertTrue(MarkCheck.logStart(address) > LOG_START);
    }

    /** The page may have been closed and the infobase anonymized again while the references were compared. */
    @Test
    public void aNewerMarkIsNotTakenAway()
    {
        Mark old = new Mark("older", List.of(), null);
        InfobaseProtection.saveReplaced(store, address, old);
        assertEquals(Access.ANONYMIZED, access());
    }
}
