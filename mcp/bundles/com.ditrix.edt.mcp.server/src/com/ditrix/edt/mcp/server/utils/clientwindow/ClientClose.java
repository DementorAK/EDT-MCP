// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.clientwindow;

import org.eclipse.debug.core.DebugException;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.model.IDebugTarget;
import org.eclipse.debug.core.model.IThread;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.utils.LaunchConfigUtils;
import com.ditrix.edt.mcp.server.utils.LaunchSessionLookup;

/**
 * Asks a 1C client to exit the way a user does, by closing its main window. {@link ILaunch#terminate()} kills the
 * process instead, and a killed client leaves its session in a file infobase for as long as another process (EDT's
 * Designer agent) keeps that infobase open. Under a developer licence two such sessions block every further login.
 */
public final class ClientClose
{
    /** How long a client may take to exit; a healthy one needs about a second. */
    public static final long WAIT_MS = 5_000L;

    /** What became of the request. */
    public enum Outcome
    {
        /** The client process has exited on its own. */
        CLOSED,
        /** There was no window to close: another OS, an Attach launch, or a client without a main window. */
        NOT_ASKED,
        /** The client is stopped in the debugger, where its window answers nothing. */
        PAUSED,
        /** The client was asked but is still running: a dialog, a long call or a handler that cancels the exit. */
        STILL_RUNNING
    }

    /** Posts the close request; {@code false} when the client has no main window. */
    interface Request
    {
        boolean post(ILaunch launch) throws Exception; // NOSONAR passes on the failure of the window worker
    }

    private ClientClose() { }

    /**
     * Asks the client of {@code launch} to exit and waits for it. It never kills anything, so the caller still has to
     * terminate the launch unless it has ended.
     *
     * @param launch the live launch
     * @param waitMs the longest wait for the exit
     * @return what became of the request
     */
    public static Outcome close(ILaunch launch, long waitMs)
    {
        return close(launch, waitMs, ClientClose::post);
    }

    static Outcome close(ILaunch launch, long waitMs, Request request)
    {
        if (launch == null || launch.getProcesses() == null || launch.getProcesses().length == 0
            || LaunchConfigUtils.isAttachConfig(launch.getLaunchConfiguration()))
        {
            return Outcome.NOT_ASKED;
        }
        if (paused(launch))
        {
            return Outcome.PAUSED;
        }
        try
        {
            if (!request.post(launch))
            {
                return Outcome.NOT_ASKED;
            }
            return awaitExit(launch, waitMs) ? Outcome.CLOSED : Outcome.STILL_RUNNING;
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            return Outcome.STILL_RUNNING;
        }
        catch (Exception e) // the caller terminates the launch anyway
        {
            Log.warning("Could not ask the 1C client to close: " + e); //$NON-NLS-1$
            return Outcome.NOT_ASKED;
        }
    }

    private static boolean awaitExit(ILaunch launch, long waitMs) throws InterruptedException
    {
        long deadline = System.nanoTime() + waitMs * 1_000_000L;
        while (!launch.isTerminated() && !LaunchSessionLookup.clientExited(launch))
        {
            if (System.nanoTime() - deadline >= 0)
            {
                return false;
            }
            Thread.sleep(50);
        }
        return true;
    }

    /** Only a thread proves a pause: 1C's target flag is also set for a requested one. */
    private static boolean paused(ILaunch launch)
    {
        IDebugTarget[] targets = launch.getDebugTargets();
        if (targets == null)
        {
            return false;
        }
        for (IDebugTarget target : targets)
        {
            try
            {
                IThread[] threads = target.isTerminated() ? null : target.getThreads();
                for (int i = 0; threads != null && i < threads.length; i++)
                {
                    if (threads[i] != null && threads[i].isSuspended())
                    {
                        return true;
                    }
                }
            }
            catch (DebugException e)
            {
                Log.warning("Could not read the threads of a debug session: " + e.getMessage()); //$NON-NLS-1$
            }
        }
        return false;
    }

    private static boolean post(ILaunch launch) throws Exception // NOSONAR passes on the failure of the window worker
    {
        String os = System.getProperty("os.name", ""); //$NON-NLS-1$ //$NON-NLS-2$
        if (!os.toLowerCase(java.util.Locale.ROOT).startsWith("windows")) //$NON-NLS-1$
        {
            return false;
        }
        WindowsIsolatedClient isolated = ClientWindowRegistry.isolatedWindowsClient(launch);
        return isolated != null ? isolated.requestClose()
            : WindowsNative.requestClose(new WindowsNative().windows(ClientWindowLaunch.pids(launch)));
    }
}
