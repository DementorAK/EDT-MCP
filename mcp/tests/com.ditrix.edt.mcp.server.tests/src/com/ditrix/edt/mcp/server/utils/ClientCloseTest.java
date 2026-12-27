// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.model.IDebugTarget;
import org.eclipse.debug.core.model.IProcess;
import org.eclipse.debug.core.model.IThread;
import org.junit.Test;

import com.ditrix.edt.mcp.server.utils.ClientClose.Outcome;

/** The request to close comes before any kill, and is skipped where a window cannot answer. */
public class ClientCloseTest
{
    private final ILaunch launch = mock(ILaunch.class);
    private final IProcess process = mock(IProcess.class);
    private final AtomicBoolean asked = new AtomicBoolean();

    private void running()
    {
        when(launch.getProcesses()).thenReturn(new IProcess[] { process });
    }

    @Test
    public void aClientThatExitsIsClosed()
    {
        running();
        assertEquals(Outcome.CLOSED, ClientClose.close(launch, 5000, item -> {
            when(process.isTerminated()).thenReturn(true);
            return true;
        }));
    }

    @Test
    public void aClientThatStaysIsReportedAfterTheWait()
    {
        running();
        assertEquals(Outcome.STILL_RUNNING, ClientClose.close(launch, 1, item -> true));
    }

    @Test
    public void aPausedClientIsNotAsked() throws Exception
    {
        running();
        IThread thread = mock(IThread.class);
        when(thread.isSuspended()).thenReturn(true);
        IDebugTarget target = mock(IDebugTarget.class);
        when(target.getThreads()).thenReturn(new IThread[] { thread });
        when(launch.getDebugTargets()).thenReturn(new IDebugTarget[] { target });
        assertEquals(Outcome.PAUSED, ClientClose.close(launch, 5000, this::record));
        assertFalse(asked.get());
    }

    @Test
    public void withoutAProcessOrAWindowNothingIsAwaited()
    {
        assertEquals(Outcome.NOT_ASKED, ClientClose.close(null, 5000, this::record));
        assertEquals(Outcome.NOT_ASKED, ClientClose.close(launch, 5000, this::record));
        assertFalse(asked.get());
        running();
        assertEquals(Outcome.NOT_ASKED, ClientClose.close(launch, 60_000, item -> false));
    }

    @Test
    public void aFailedRequestLeavesTheKillToTheCaller()
    {
        running();
        assertEquals(Outcome.NOT_ASKED, ClientClose.close(launch, 60_000, item -> {
            throw new IllegalStateException("no desktop"); //$NON-NLS-1$
        }));
    }

    @Test
    public void anInterruptIsKept()
    {
        running();
        Thread.currentThread().interrupt();
        assertEquals(Outcome.STILL_RUNNING, ClientClose.close(launch, 60_000, item -> true));
        assertTrue(Thread.interrupted());
    }

    @Test
    public void theRequestSetAtStartupIsUsed()
    {
        running();
        ClientClose.reachWindowsThrough(this::record);
        try
        {
            assertEquals(Outcome.STILL_RUNNING, ClientClose.close(launch, 1));
            assertTrue(asked.get());
        }
        finally
        {
            ClientClose.reachWindowsThrough(item -> false);
        }
    }

    private boolean record(ILaunch item)
    {
        asked.set(true);
        return true;
    }
}
