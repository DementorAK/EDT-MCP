// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BiConsumer;

import org.eclipse.core.resources.IProject;

import com._1c.g5.v8.dt.core.platform.IV8Project;
import com._1c.g5.v8.dt.core.platform.IV8ProjectManager;
import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.utils.ApplicationSupport;
import com.ditrix.edt.mcp.server.utils.EdtAccess;
import com.e1c.g5.dt.applications.IApplication;
import com.e1c.g5.dt.applications.IApplicationManager;

/** The infobases connected to the open projects: what an MCP client of this EDT can reach. */
public final class ConnectedInfobases
{
    /**
     * One infobase.
     *
     * @param address its {@link InfobaseAddress}
     * @param name the application name EDT shows
     * @param projects the projects that use it
     */
    public record Infobase(String address, String name, List<String> projects)
    {
    }

    /**
     * What was found.
     *
     * @param infobases the infobases, by name
     * @param complete whether every open project answered; otherwise an infobase may be missing
     */
    public record Listing(List<Infobase> infobases, boolean complete)
    {
    }

    /** An application with the project it was found in. */
    public record Connection(IProject project, IApplication application)
    {
    }

    private ConnectedInfobases()
    {
    }

    /** Asks EDT project by project; each answer is waited for, so never call this on the UI thread. */
    public static Listing list()
    {
        Map<String, Infobase> found = new TreeMap<>();
        boolean complete = visit((address, connection) -> add(address, connection, found));
        List<Infobase> infobases = new ArrayList<>(found.values());
        infobases.sort((a, b) -> a.name().compareToIgnoreCase(b.name()));
        return new Listing(infobases, complete);
    }

    /** @return an application of the infobase, or {@code null} when no open project has it; not for the UI thread */
    public static Connection find(String address)
    {
        List<Connection> found = new ArrayList<>();
        visit((other, connection) -> {
            if (other.equals(address))
            {
                found.add(connection);
            }
        });
        return found.isEmpty() ? null : found.get(0);
    }

    /** @return whether every open project answered */
    private static boolean visit(BiConsumer<String, Connection> visitor)
    {
        IApplicationManager applications = EdtAccess.applications().getApplicationManager();
        IV8ProjectManager projects = EdtAccess.projects().getV8ProjectManager();
        if (applications == null || projects == null)
        {
            return false;
        }
        boolean complete = true;
        for (IV8Project v8Project : projects.getProjects())
        {
            IProject project = v8Project.getProject();
            if (project == null || !project.isAccessible())
            {
                continue;
            }
            complete &= visit(applications, project, visitor);
        }
        return complete;
    }

    private static boolean visit(IApplicationManager manager, IProject project, BiConsumer<String, Connection> visitor)
    {
        try
        {
            ApplicationSupport.BoundedRead<List<IApplication>> read =
                ApplicationSupport.getApplicationsBounded(manager, project, ApplicationSupport.LOOKUP_TIMEOUT_MS);
            if (!read.concluded())
            {
                return false;
            }
            boolean complete = true;
            for (IApplication application : read.valueOrRethrow())
            {
                String address = InfobaseAddress.of(application);
                if (address == null)
                {
                    complete = false;
                    continue;
                }
                visitor.accept(address, new Connection(project, application));
            }
            return complete;
        }
        catch (RuntimeException e)
        {
            Log.warning("Cannot list the infobases of project " + project.getName() + ": " + e.getMessage()); //$NON-NLS-1$ //$NON-NLS-2$
            return false;
        }
    }

    private static void add(String address, Connection connection, Map<String, Infobase> found)
    {
        Infobase known = found.get(address);
        List<String> projects = new ArrayList<>(known == null ? List.of() : known.projects());
        if (!projects.contains(connection.project().getName()))
        {
            projects.add(connection.project().getName());
        }
        found.put(address, new Infobase(address, known == null ? connection.application().getName() : known.name(), projects));
    }
}
