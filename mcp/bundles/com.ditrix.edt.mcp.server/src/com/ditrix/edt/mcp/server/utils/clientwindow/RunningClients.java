// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.utils.clientwindow;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.ILaunchManager;

import com.ditrix.edt.mcp.server.utils.DebugSessionRegistry;
import com.ditrix.edt.mcp.server.utils.LaunchConfigUtils;

/** Names the one running 1C client a tool call is about. */
public final class RunningClients
{
    /** One live launch as the caller can address it. */
    public record Candidate(String applicationId, String configuration, ILaunch launch)
    {
    }

    private RunningClients() { }

    /** @return the live launches a caller can address by application */
    public static List<Candidate> live()
    {
        List<Candidate> result = new ArrayList<>();
        ILaunchManager manager = LaunchConfigUtils.getLaunchManager();
        if (manager == null)
        {
            return result;
        }
        for (ILaunch launch : manager.getLaunches())
        {
            String applicationId = launch.isTerminated() ? null : DebugSessionRegistry.findApplicationIdFor(launch);
            ILaunchConfiguration config = launch.getLaunchConfiguration();
            if (isClient(applicationId, config))
            {
                result.add(new Candidate(applicationId, config == null ? "" : config.getName(), launch)); //$NON-NLS-1$
            }
        }
        return result;
    }

    /** EDT keeps an Attach launch for the debug server beside every debugged client; it has no window. */
    static boolean isClient(String applicationId, ILaunchConfiguration config)
    {
        return applicationId != null && !applicationId.startsWith(LaunchConfigUtils.ATTACH_APP_ID_PREFIX)
            && !LaunchConfigUtils.isAttachConfig(config);
    }

    /** The single launch the arguments name; anything else is refused with the launches to choose from. */
    public static Candidate choose(List<Candidate> live, String applicationId, String configuration)
    {
        if (live.isEmpty())
        {
            throw new IllegalStateException("No running 1C client. Start one with launch first."); //$NON-NLS-1$
        }
        List<Candidate> matching = live.stream()
            .filter(item -> applicationId == null || applicationId.equals(item.applicationId()))
            .filter(item -> configuration == null || configuration.equals(item.configuration())).toList();
        if (matching.size() == 1)
        {
            return matching.get(0);
        }
        String running = live.stream().map(item -> "applicationId='" + item.applicationId() //$NON-NLS-1$
            + "', launchConfigurationName='" + item.configuration() + "'").collect(Collectors.joining("; ")); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        throw new IllegalStateException((matching.isEmpty() ? "No running client matches the arguments." //$NON-NLS-1$
            : "Several running clients match; pass applicationId and launchConfigurationName.") //$NON-NLS-1$
            + " Running: " + running + "."); //$NON-NLS-1$ //$NON-NLS-2$
    }
}
