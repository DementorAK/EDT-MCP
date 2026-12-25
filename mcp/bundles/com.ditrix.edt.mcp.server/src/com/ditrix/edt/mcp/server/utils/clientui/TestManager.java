// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.utils.clientui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;

import com.ditrix.edt.mcp.server.utils.clientwindow.ClientPlatforms;
import com.ditrix.edt.mcp.server.utils.clientwindow.IsolatedClientLauncher;
import com.ditrix.edt.mcp.server.utils.clientwindow.IsolatedClientLauncher.OwnedClient;
import com.ditrix.edt.mcp.server.utils.clientwindow.WindowCommands;

/** The running 1C test manager and the exchange with it. It works on a desktop of its own, out of the user's sight. */
final class TestManager implements AutoCloseable
{
    private static final long START_SECONDS = 60;

    private final OwnedClient process;
    private final ManagerExchange exchange;

    private TestManager(OwnedClient process, ManagerExchange exchange)
    {
        this.process = process;
        this.exchange = exchange;
    }

    static IsolatedClientLauncher launcher()
    {
        return ClientPlatforms.isolated(ClientPlatforms.os(System.getProperty("os.name")), WindowCommands.system()); //$NON-NLS-1$
    }

    /**
     * @param thinClient the client executable of the same platform version as the client under test
     * @param infobase the service infobase
     * @param launcher starts the process; a parameter for the tests
     */
    static TestManager start(Path thinClient, Path infobase, IsolatedClientLauncher launcher) throws Exception // NOSONAR the launcher's platform calls throw unrelated checked exceptions
    {
        ManagerExchange exchange = new ManagerExchange();
        OwnedClient process = null;
        // The token goes through a file: a command line is visible to every process of the machine.
        Path parameters = Files.createTempFile(infobase.getParent(), "start-", ".txt"); //$NON-NLS-1$ //$NON-NLS-2$
        try
        {
            Files.writeString(parameters, exchange.port() + "\n" + exchange.token() + "\n"); //$NON-NLS-1$ //$NON-NLS-2$
            process = launcher.start(command(thinClient, infobase, parameters));
            awaitFirstPoll(process, exchange);
            return new TestManager(process, exchange);
        }
        catch (Exception | Error e) // NOSONAR whatever failed, the started process must not stay behind
        {
            exchange.close();
            if (process != null) { process.close(); }
            throw e;
        }
        finally
        {
            Files.deleteIfExists(parameters);
        }
    }

    static List<String> command(Path thinClient, Path infobase, Path parameters)
    {
        return List.of(thinClient.toString(), "ENTERPRISE", "/F", infobase.toString(), "/TESTMANAGER", "/Len", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            "/DisableStartupDialogs", "/DisableStartupMessages", "/C" + parameters); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    private static void awaitFirstPoll(OwnedClient process, ManagerExchange exchange) throws Exception // NOSONAR see start
    {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(START_SECONDS);
        while (System.nanoTime() < deadline)
        {
            try
            {
                exchange.firstPoll().get(200, TimeUnit.MILLISECONDS);
                return;
            }
            catch (TimeoutException e)
            {
                if (!process.alive())
                {
                    throw new IOException("The 1C test manager exited while starting (code " + process.exitCode() + ").", e); //$NON-NLS-1$ //$NON-NLS-2$
                }
            }
            catch (ExecutionException e)
            {
                throw new IOException(e.getCause());
            }
        }
        // Typically a licence or a login question that nobody can see on that desktop.
        throw new IOException("The 1C test manager was not ready after " + START_SECONDS + " s and was stopped. Its windows: " //$NON-NLS-1$ //$NON-NLS-2$
            + process.windows().stream().map(window -> window.title()).filter(title -> !title.isBlank())
                .collect(Collectors.joining("; ")) + "."); //$NON-NLS-1$ //$NON-NLS-2$
    }

    ManagerExchange exchange() { return exchange; }

    boolean alive() { return process.alive(); }

    @Override
    public void close()
    {
        try
        {
            if (process.alive() && !exchange.busy()) { exchange.call("stop", java.util.Map.of(), 3000); } //$NON-NLS-1$
            for (int i = 0; i < 20 && process.alive(); i++) { Thread.sleep(100); }
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
        catch (TimeoutException | RuntimeException e) // NOSONAR the process is ended below in any case
        {
            // A manager that does not answer is ended like any other hung client.
        }
        finally
        {
            exchange.close();
            process.close();
        }
    }
}
