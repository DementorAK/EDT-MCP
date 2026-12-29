// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com._1c.g5.v8.dt.platform.services.model.InfobaseReference;
import com.ditrix.edt.mcp.server.host.Log;

/**
 * EDT keeps a background Designer connected to an infobase, and no other Designer can open that infobase meanwhile.
 * This takes the background one off the infobase, as EDT itself does, and {@link #close()} puts it back.
 */
public final class DesignerSuspension implements AutoCloseable
{
    /** One background Designer. */
    interface Connection
    {
        void suspend() throws Exception; // NOSONAR EDT throws unrelated checked exceptions

        void resume() throws Exception; // NOSONAR EDT throws unrelated checked exceptions
    }

    private final List<Connection> suspended = new ArrayList<>();

    DesignerSuspension(List<Connection> connections)
    {
        for (Connection connection : connections)
        {
            try
            {
                connection.suspend();
                suspended.add(connection);
            }
            catch (Exception e) // NOSONAR the caller's own Designer reports a busy infobase
            {
                Log.warning("Cannot disconnect the background Designer of EDT from the infobase: " //$NON-NLS-1$
                    + PlatformFailures.describe(e));
            }
        }
    }

    /** @param reference the infobase, or {@code null} for one that EDT opens no Designer for */
    public static DesignerSuspension of(InfobaseReference reference)
    {
        List<Connection> connections = List.of();
        if (reference != null)
        {
            try
            {
                connections = find(reference);
            }
            catch (Exception e) // NOSONAR a pool of another EDT version must not stop the caller
            {
                Log.warning("Cannot find the background Designer of EDT: " + PlatformFailures.describe(e)); //$NON-NLS-1$
            }
        }
        return new DesignerSuspension(connections);
    }

    private static List<Connection> find(InfobaseReference reference) throws Exception
    {
        Class<?> pool = PlatformServicesSupport.bundle().loadClass(
            DesignerExtensionBackend.CONNECTION_PACKAGE + "DesignerSessionPool"); //$NON-NLS-1$
        Object found = call(pool.getMethod("find", InfobaseReference.class), //$NON-NLS-1$
            PlatformServicesSupport.resolve(pool), reference);
        List<Connection> result = new ArrayList<>();
        for (Object connection : (Collection<?>)found)
        {
            result.add(new Connection()
            {
                @Override
                public void suspend() throws Exception
                {
                    call(connection.getClass().getMethod("suspend"), connection); //$NON-NLS-1$
                }

                @Override
                public void resume() throws Exception
                {
                    call(connection.getClass().getMethod("resume"), connection); //$NON-NLS-1$
                }
            });
        }
        return result;
    }

    private static Object call(Method method, Object target, Object... arguments) throws Exception
    {
        try
        {
            return method.invoke(target, arguments);
        }
        catch (InvocationTargetException e)
        {
            throw e.getCause() instanceof Exception cause ? cause : e;
        }
    }

    @Override
    public void close()
    {
        for (Connection connection : suspended)
        {
            try
            {
                connection.resume();
            }
            catch (Exception e) // NOSONAR the work is done; EDT reconnects at its next operation or reports it
            {
                Log.warning("Cannot connect the background Designer of EDT to the infobase again: " //$NON-NLS-1$
                    + PlatformFailures.describe(e));
            }
        }
        suspended.clear();
    }
}
