// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.utils.clientwindow;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.debug.core.ILaunch;

import com.ditrix.edt.mcp.server.utils.Refusals;

/** Takes a picture of one window of a launched 1C client, on the user's desktop or on an isolated one. */
public final class ClientScreenshot
{
    private ClientScreenshot() { }

    /**
     * @param launch the live launch whose client owns the window
     * @param windowId the window to take, or {@code null} for the client's topmost titled window
     * @return the PNG in Base64
     * @throws IllegalStateException when there is nothing to take, with what to do about it
     */
    public static String capture(ILaunch launch, String windowId) throws Exception // NOSONAR passes on the interrupt and the failure of the window worker
    {
        if (ClientPlatforms.os(System.getProperty("os.name")) != ClientPlatforms.Os.WINDOWS) //$NON-NLS-1$
        {
            throw Refusals.state("Client screenshots work on Windows only."); //$NON-NLS-1$
        }
        WindowsIsolatedClient isolated = ClientWindowRegistry.isolatedWindowsClient(launch);
        if (isolated != null)
        {
            // Its windows exist only on the private desktop, so the client's own worker takes the picture.
            return png(isolated.diagnose(select(isolated.windows(), windowId).id()));
        }
        Set<Long> pids = ClientWindowLaunch.pids(launch);
        if (pids.isEmpty())
        {
            throw Refusals.state("This launch has no running client process: an Attach or server launch opens no " //$NON-NLS-1$
                + "window, and a starting client has none yet. Check debug_status and retry."); //$NON-NLS-1$
        }
        WindowController.Window window = select(new WindowsNative().windows(pids), windowId);
        if (WindowsNative.desktops().IsIconic(WindowsNative.hwnd(window.id())))
        {
            throw Refusals.state("The client window '" + window.title() + "' is minimized and paints nothing. " //$NON-NLS-1$ //$NON-NLS-2$
                + "Restore it, or launch the client with windowMode 'normal' or 'isolated'."); //$NON-NLS-1$
        }
        Map<String, Object> picture = RenderWindow.bounded(window.pid(), WindowWorker.ANSWER_MS,
            () -> WindowsScreenshot.capture(WindowsNative.hwnd(window.id()), window.pid()));
        if (picture == null)
        {
            throw Refusals.state("The client window did not answer in time; the client may be busy or stopped at a " //$NON-NLS-1$
                + "breakpoint. Retry later, or check debug_status."); //$NON-NLS-1$
        }
        return png(picture);
    }

    /**
     * Windows arrive topmost first, so a modal dialog wins over the form it blocks. The untitled ones are
     * popups such as notifications: they are taken only when named, or when the client shows nothing else.
     */
    static WindowController.Window select(List<WindowController.Window> windows, String windowId)
    {
        if (windows.isEmpty())
        {
            throw Refusals.state("The client shows no window yet. Retry when it has started."); //$NON-NLS-1$
        }
        if (windowId == null)
        {
            return windows.stream().filter(window -> !window.title().isBlank()).findFirst().orElse(windows.get(0));
        }
        // A 1C client keeps a dozen untitled helper windows, so only the titled ones are offered.
        return windows.stream().filter(window -> window.id().equals(windowId)).findFirst()
            .orElseThrow(() -> Refusals.state("Window '" + windowId + "' is not open. Open titled windows, topmost " //$NON-NLS-1$ //$NON-NLS-2$
                + "first: " + windows.stream().filter(window -> !window.title().isBlank()) //$NON-NLS-1$
                    .map(window -> window.id() + " (" + window.title() + ")") //$NON-NLS-1$ //$NON-NLS-2$
                    .collect(Collectors.joining(", ")) + ". Omit windowId to take the topmost one.")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private static String png(Map<String, Object> picture)
    {
        return (String)picture.get("pngBase64"); //$NON-NLS-1$
    }
}
