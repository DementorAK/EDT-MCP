// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.clientwindow;

import java.util.Locale;

import org.eclipse.debug.core.ILaunch;

import com.ditrix.edt.mcp.server.utils.ClientClose;

/** Posts the close request of {@link ClientClose} to the client's window. Only Windows is supported. */
public final class WindowCloseRequest implements ClientClose.Request
{
    @Override
    public boolean post(ILaunch launch) throws Exception // NOSONAR passes on the failure of the window worker
    {
        String os = System.getProperty("os.name", ""); //$NON-NLS-1$ //$NON-NLS-2$
        if (!os.toLowerCase(Locale.ROOT).startsWith("windows")) //$NON-NLS-1$
        {
            return false;
        }
        WindowsIsolatedClient isolated = ClientWindowRegistry.isolatedWindowsClient(launch);
        return isolated != null ? isolated.requestClose()
            : WindowsNative.requestClose(new WindowsNative().windows(ClientWindowLaunch.pids(launch)));
    }
}
