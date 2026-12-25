// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.utils.clientwindow;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import com.ditrix.edt.mcp.server.utils.clientwindow.RunningClients.Candidate;

/** Which running client a call is about. */
public class RunningClientsTest
{
    private static final Candidate CLIENT = new Candidate("app-1", "Test client", null);
    private static final Candidate MANAGER = new Candidate("app-1", "Test manager", null);
    private static final Candidate OTHER = new Candidate("app-2", "Other", null);

    @Test public void theDebugServerOfADebuggedClientIsNotAClient()
    {
        assertFalse(RunningClients.isClient("attach:Debug server", null));
        assertFalse(RunningClients.isClient(null, null));
        assertTrue(RunningClients.isClient("app-1", null));
    }

    @Test public void theOnlyClientNeedsNoArguments()
    {
        assertSame(CLIENT, RunningClients.choose(List.of(CLIENT), null, null));
    }

    @Test public void argumentsNarrowTheChoice()
    {
        List<Candidate> live = List.of(CLIENT, MANAGER, OTHER);
        assertSame(OTHER, RunningClients.choose(live, "app-2", null));
        assertSame(MANAGER, RunningClients.choose(live, "app-1", "Test manager"));
    }

    @Test public void anAmbiguousOrUnknownClientIsRefusedWithTheRunningOnes()
    {
        List<Candidate> live = List.of(CLIENT, MANAGER, OTHER);
        for (String application : new String[] { null, "app-1", "app-9" })
        {
            String message = assertThrows(IllegalStateException.class,
                () -> RunningClients.choose(live, application, null)).getMessage();
            assertTrue(message, message.contains("'Test manager'") && message.contains("'app-2'"));
        }
    }

    @Test public void noClientPointsAtLaunch()
    {
        String message = assertThrows(IllegalStateException.class,
            () -> RunningClients.choose(List.of(), null, null)).getMessage();
        assertTrue(message, message.contains("launch"));
    }
}
