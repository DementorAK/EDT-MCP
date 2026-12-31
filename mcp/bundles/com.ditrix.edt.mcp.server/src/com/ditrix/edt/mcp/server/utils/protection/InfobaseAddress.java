// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

import com._1c.g5.v8.dt.platform.services.model.FileConnectionString;
import com._1c.g5.v8.dt.platform.services.model.IConnectionString;
import com._1c.g5.v8.dt.platform.services.model.InfobaseReference;
import com._1c.g5.v8.dt.platform.services.model.ServerConnectionString;
import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.utils.InfobaseSessionSupport;
import com.ditrix.edt.mcp.server.utils.StandaloneServerSupport;
import com.e1c.g5.dt.applications.IApplication;
import com.e1c.g5.dt.applications.infobases.IInfobaseApplication;

/**
 * Names an infobase by where its data lives, so that the same infobase keeps its protection settings when it is
 * registered again, opened by another project or served by a standalone server.
 */
public final class InfobaseAddress
{
    private static final String FILE_PREFIX = "file:"; //$NON-NLS-1$
    private static final String SERVER_PREFIX = "server:"; //$NON-NLS-1$
    private static final String STANDALONE_PREFIX = "standalone:"; //$NON-NLS-1$

    private InfobaseAddress()
    {
    }

    /** @return the address of the application's infobase, or {@code null} when it cannot be determined */
    public static String of(IApplication application)
    {
        try
        {
            if (application instanceof IInfobaseApplication infobase)
            {
                return of(infobase.getInfobase());
            }
            if (InfobaseSessionSupport.appliesTo(application))
            {
                Path directory = StandaloneServerSupport.servedDatabaseDirOrThrow(application);
                // A server over a DBMS has no folder; its application id is the only stable name EDT gives.
                return directory == null ? STANDALONE_PREFIX + application.getId() : ofDirectory(directory);
            }
        }
        catch (ReflectiveOperationException | RuntimeException e)
        {
            Log.warning("Cannot determine the infobase of an application, so it counts as protected: " + e.getMessage()); //$NON-NLS-1$
        }
        return null;
    }

    static String of(InfobaseReference reference)
    {
        IConnectionString connection = reference == null ? null : reference.getConnectionString();
        if (connection instanceof FileConnectionString file && !isBlank(file.getFile()))
        {
            return ofDirectory(Paths.get(file.getFile().trim()));
        }
        if (connection instanceof ServerConnectionString server && !isBlank(server.getServer())
            && !isBlank(server.getReference()))
        {
            return SERVER_PREFIX + (server.getServer().trim() + '/' + server.getReference().trim()).toLowerCase(Locale.ROOT);
        }
        return null;
    }

    /** @return the address of the file infobase in this folder */
    public static String ofDirectory(Path directory)
    {
        Path real;
        try
        {
            real = directory.toRealPath();
        }
        catch (IOException e)
        {
            real = directory.toAbsolutePath().normalize();
        }
        String text = real.toString();
        return FILE_PREFIX + (File.separatorChar == '\\' ? text.toLowerCase(Locale.ROOT) : text);
    }

    /** @return the folder of a file infobase, or {@code null} for another one */
    static Path directoryOf(String address)
    {
        return address != null && address.startsWith(FILE_PREFIX) ? Paths.get(address.substring(FILE_PREFIX.length())) : null;
    }

    private static boolean isBlank(String value)
    {
        return value == null || value.isBlank();
    }
}
