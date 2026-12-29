// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.nio.file.Path;
import java.util.Optional;
import java.util.function.Supplier;

import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;
import org.eclipse.debug.core.model.IDebugTarget;
import org.eclipse.debug.core.model.IStackFrame;

import com.ditrix.edt.mcp.server.protocol.ToolResult;
import com.ditrix.edt.mcp.server.utils.ApplicationSupport;
import com.ditrix.edt.mcp.server.utils.DebugServerTargetSupport;
import com.ditrix.edt.mcp.server.utils.LaunchConfigUtils;
import com.ditrix.edt.mcp.server.utils.eventlog.EventLogLocator;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Access;
import com.e1c.g5.dt.applications.IApplication;

/**
 * Refuses to read data of a protected infobase that is not anonymized (see {@link InfobaseProtection}). Every tool that
 * returns infobase data asks here before it reads. With the mode off nothing is looked up.
 */
public final class InfobaseDataGuard
{
    /** Where the user decides; the same words as on the page. */
    static final String WHERE = "Window > Preferences > AIDA MCP > Protection"; //$NON-NLS-1$

    private static final String HIDDEN_TEXT = "(the text of the platform is hidden, because it can hold data of an " //$NON-NLS-1$
        + "infobase that is protected and not anonymized; the user can see it in the Error Log of EDT)"; //$NON-NLS-1$

    private InfobaseDataGuard()
    {
    }

    /** @return the error to answer with, or {@code null} when the data of this client may be read */
    public static String refuse(ILaunch launch)
    {
        return checkedRefusal(() -> addressOf(launch), launch);
    }

    /** @return the error to answer with, or {@code null} when the variables of this frame may be read */
    public static String refuse(IStackFrame frame)
    {
        IDebugTarget target = frame == null ? null : frame.getDebugTarget();
        return checkedRefusal(() -> addressOf(frame), target == null ? null : target.getLaunch());
    }

    /** @return the error to answer with, or {@code null} when this {@code 1Cv8Log} folder may be read */
    public static String refuseEventLog(Path logDirectory)
    {
        return checkedRefusal(() -> addressOfLog(logDirectory), null);
    }

    /**
     * The technological log holds queries of every infobase of the computer, so it opens only when none is closed.
     *
     * @return the error to answer with, or {@code null} when the log may be read
     */
    public static String refuseTechnologicalLog()
    {
        InfobaseProtection protection = InfobaseProtection.current();
        if (!protection.enabled())
        {
            return null;
        }
        ConnectedInfobases.Listing listing = ConnectedInfobases.list();
        listing.infobases().forEach(infobase -> MarkCheck.verify(protection, infobase.address(), null));
        return technologicalLogRefusal(InfobaseProtection.current(), listing);
    }

    /** Checks the mark first: it may be gone after that. */
    private static String checkedRefusal(Supplier<String> address, ILaunch launch)
    {
        InfobaseProtection protection = InfobaseProtection.current();
        if (!protection.enabled())
        {
            return null;
        }
        String found = address.get();
        String notNow = MarkCheck.verify(protection, found, launch);
        return notNow != null ? ToolResult.error(notNow).toJson() : refusal(InfobaseProtection.current(), () -> found);
    }

    /**
     * Texts of the platform about a database update can quote the data, such as the names that are no longer unique.
     *
     * @return the text, or a note in its place when the data of the infobase may not be read
     */
    public static String platformText(String projectName, String applicationId, String text)
    {
        InfobaseProtection protection = InfobaseProtection.current();
        if (!protection.enabled())
        {
            return text;
        }
        String address = addressOf(projectName, applicationId);
        MarkCheck.verify(protection, address, null);
        return InfobaseProtection.current().accessTo(address) == Access.BLOCKED ? HIDDEN_TEXT : text;
    }

    /** @return whether texts of this client, such as window titles, must be left out of an answer */
    public static boolean hides(ILaunch launch)
    {
        InfobaseProtection protection = InfobaseProtection.current();
        if (!protection.enabled())
        {
            return false;
        }
        String address = addressOf(launch);
        return protection.accessTo(address) == Access.BLOCKED || !MarkCheck.verified(protection, address, launch);
    }

    static String technologicalLogRefusal(InfobaseProtection protection, ConnectedInfobases.Listing listing)
    {
        String closed = listing.infobases().stream()
            .filter(infobase -> protection.accessTo(infobase.address()) == Access.BLOCKED)
            .map(ConnectedInfobases.Infobase::name).findFirst().orElse(null);
        if (closed == null && listing.complete())
        {
            return null;
        }
        return ToolResult.error("The technological log holds data of every infobase, and " //$NON-NLS-1$
            + (closed == null ? "the infobases of the open projects could not all be checked" //$NON-NLS-1$
                : "infobase '" + closed + "' is protected and not anonymized") //$NON-NLS-1$ //$NON-NLS-2$
            + ". " + advice()).toJson(); //$NON-NLS-1$
    }

    static String refusal(InfobaseProtection protection, Supplier<String> address)
    {
        if (!protection.enabled())
        {
            return null;
        }
        String found = address.get();
        if (protection.accessTo(found) != Access.BLOCKED)
        {
            return null;
        }
        InfobaseProtection.Entry entry = found == null ? null : protection.entries().get(found);
        String subject;
        if (found == null)
        {
            subject = "Its infobase could not be determined, and protection of infobase data is on"; //$NON-NLS-1$
        }
        else if (entry == null)
        {
            subject = "This infobase is new to the protection of infobase data and is not anonymized"; //$NON-NLS-1$
        }
        else if (entry.replaced())
        {
            subject = "Infobase '" + entry.name() //$NON-NLS-1$
                + "' has lost the mark of anonymization, because other data was found in it"; //$NON-NLS-1$
        }
        else
        {
            subject = "Infobase '" + entry.name() + "' is protected and not anonymized"; //$NON-NLS-1$ //$NON-NLS-2$
        }
        return ToolResult.error(subject + ", so its data was not read. " + advice()).toJson(); //$NON-NLS-1$
    }

    private static String advice()
    {
        return "Only the user can open it: ask them to anonymize the infobase and mark it, or to exclude it, in " //$NON-NLS-1$
            + WHERE + ". Code, metadata, launches and breakpoints work without that."; //$NON-NLS-1$
    }

    private static String addressOf(IStackFrame frame)
    {
        IDebugTarget target = frame == null ? null : frame.getDebugTarget();
        String address = addressOf(target);
        return address != null || target == null ? address : addressOfConfiguration(target.getLaunch());
    }

    private static String addressOf(ILaunch launch)
    {
        if (launch == null)
        {
            return null;
        }
        for (IDebugTarget target : launch.getDebugTargets())
        {
            String address = addressOf(target);
            if (address != null)
            {
                return address;
            }
        }
        return addressOfConfiguration(launch);
    }

    /** The application the session really runs against, which outlives a later change of the configuration. */
    private static String addressOf(IDebugTarget target)
    {
        return DebugServerTargetSupport.applicationOf(target) instanceof IApplication application
            ? InfobaseAddress.of(application) : null;
    }

    private static String addressOfConfiguration(ILaunch launch)
    {
        ILaunchConfiguration configuration = launch == null ? null : launch.getLaunchConfiguration();
        if (configuration == null)
        {
            return null;
        }
        String project = LaunchConfigUtils.readAttribute(configuration, LaunchConfigUtils.ATTR_PROJECT_NAME, ""); //$NON-NLS-1$
        String application = LaunchConfigUtils.readAttribute(configuration, LaunchConfigUtils.ATTR_APPLICATION_ID, ""); //$NON-NLS-1$
        return addressOf(project, application);
    }

    private static String addressOf(String project, String application)
    {
        if (project == null || project.isBlank() || application == null || application.isBlank())
        {
            return null;
        }
        ApplicationSupport.ManagerResult manager = ApplicationSupport.resolveManager(project);
        if (!manager.ok())
        {
            return null;
        }
        ApplicationSupport.BoundedRead<Optional<IApplication>> read = ApplicationSupport.getApplicationBounded(
            manager.manager(), manager.project(), application, ApplicationSupport.LOOKUP_TIMEOUT_MS);
        return read.concluded() && read.failure() == null
            ? read.valueOrRethrow().map(InfobaseAddress::of).orElse(null) : null;
    }

    /** A log that was copied elsewhere, or one of a server infobase, cannot be tied to an infobase. */
    static String addressOfLog(Path logDirectory)
    {
        Path name = logDirectory.getFileName();
        Path infobase = logDirectory.toAbsolutePath().normalize().getParent();
        return infobase != null && name != null && EventLogLocator.LOG_DIR_NAME.equalsIgnoreCase(name.toString())
            ? InfobaseAddress.ofDirectory(infobase) : null;
    }
}
