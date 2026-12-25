// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.utils.clientui;

import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.ILaunchConfiguration;

import com.google.gson.JsonObject;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.protocol.McpConstants;
import com.ditrix.edt.mcp.server.utils.LaunchConfigUtils;
import com.ditrix.edt.mcp.server.utils.ListenerDisposables;
import com.ditrix.edt.mcp.server.utils.Refusals;
import com.ditrix.edt.mcp.server.utils.clientwindow.ClientWindowLaunch;

/**
 * Reads and operates the forms of a launched 1C client. One test manager serves every client of a platform
 * version in turn, so that at most one extra 1C session (and licence) is in use; it ends when it is idle or
 * when its client is gone.
 */
public final class ClientUi
{
    /** The whole call, so that the answer comes before an MCP client's usual limit of a minute. */
    public static final long BUDGET_MILLIS = 50_000;

    /** A command is not sent with less time than this left: its outcome would only become unknown. */
    private static final long COMMAND_MILLIS = 10_000;
    private static final long CONNECT_MILLIS = 15_000;
    /** The operation that performs a user action. */
    public static final String ACT = "act"; //$NON-NLS-1$

    static final String READ_FIRST = "Read the form with get_client_ui to see what an action has done."; //$NON-NLS-1$

    private static final long IDLE_NANOS = TimeUnit.MINUTES.toNanos(10);

    private static final ClientUi INSTANCE = new ClientUi(ClientUi::create, ClientUi::endpoint);

    /** The client under test: where it listens and which platform it runs on. */
    record Endpoint(Path binaries, int port)
    {
        /** {@code .../8.3.27.2342/bin} on Windows, {@code .../8.3.27.2342} elsewhere. */
        String version()
        {
            Path name = binaries.getFileName();
            Path parent = binaries.getParent();
            return (name.toString().equalsIgnoreCase("bin") && parent != null ? parent.getFileName() : name).toString(); //$NON-NLS-1$
        }

        Path executable(String name)
        {
            boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows"); //$NON-NLS-1$ //$NON-NLS-2$
            return binaries.resolve(windows ? name + ".exe" : name); //$NON-NLS-1$
        }
    }

    /** Creates the manager for a platform; a parameter for the tests. */
    @FunctionalInterface
    interface Factory
    {
        TestManager create(Endpoint endpoint) throws Exception; // NOSONAR starting a process on a private desktop throws unrelated checked exceptions
    }

    private final Factory factory;
    private final Function<ILaunch, Endpoint> endpoints;
    private final ReentrantLock lock = new ReentrantLock();
    // All guarded by the lock.
    private Path binaries;
    private CompletableFuture<TestManager> manager;
    private ILaunch connected;
    private long lastUse;
    private ScheduledExecutorService sweeper;

    ClientUi(Factory factory, Function<ILaunch, Endpoint> endpoints)
    {
        this.factory = factory;
        this.endpoints = endpoints;
    }

    public static ClientUi getInstance() { return INSTANCE; }

    private static TestManager create(Endpoint endpoint) throws Exception // NOSONAR see Factory
    {
        Path infobase = ServiceInfobase.inWorkspace().prepare(endpoint.executable("1cv8"), endpoint.version()); //$NON-NLS-1$
        return TestManager.start(endpoint.executable("1cv8c"), infobase, TestManager.launcher()); //$NON-NLS-1$
    }

    /**
     * Refuses a launch that cannot be operated, before anything is started or asked.
     *
     * @throws IllegalStateException with what to do about it
     */
    public static void check(ILaunch launch)
    {
        endpoint(launch);
    }

    /**
     * @param launch the running client
     * @param operation what the manager's module calls it
     * @param arguments its arguments
     * @param budgetMillis the time for everything, at most {@link #BUDGET_MILLIS}
     * @return the manager's result
     * @throws IllegalStateException when it was not carried out, or the outcome is unknown; the message says which
     */
    public JsonObject call(ILaunch launch, String operation, Map<String, ?> arguments, long budgetMillis)
        throws InterruptedException
    {
        Endpoint endpoint = endpoints.apply(launch);
        long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(budgetMillis);
        if (!lock.tryLock(budgetMillis - COMMAND_MILLIS, TimeUnit.MILLISECONDS))
        {
            throw Refusals.state("Another call is operating a 1C client. Nothing was done; retry when it has finished."); //$NON-NLS-1$
        }
        try
        {
            ManagerExchange exchange = ready(endpoint, deadline).exchange();
            if (!exchange.settled(3000))
            {
                // The manager is stuck in a call to a client that has gone or that another client replaced.
                if (connected != launch || launch.isTerminated())
                {
                    discard();
                    exchange = ready(endpoint, deadline).exchange();
                }
                else
                {
                    throw Refusals.state("The client is still busy with the previous command, so nothing new was sent. " //$NON-NLS-1$
                        + "It may be computing or be stopped at a breakpoint: see debug_status, then retry."); //$NON-NLS-1$
                }
            }
            connect(exchange, launch, endpoint, deadline);
            if (left(deadline) < COMMAND_MILLIS)
            {
                throw Refusals.state("The client is connected now, but the time of this call is used up. " //$NON-NLS-1$
                    + McpConstants.NOTHING_RAN_RETRY_IS_SAFE);
            }
            return send(exchange, operation, arguments, left(deadline));
        }
        finally
        {
            lastUse = System.nanoTime();
            lock.unlock();
        }
    }

    private static long left(long deadline)
    {
        return Math.max(1, TimeUnit.NANOSECONDS.toMillis(deadline - System.nanoTime()));
    }

    private TestManager ready(Endpoint endpoint, long deadline) throws InterruptedException
    {
        if (manager != null && (!endpoint.binaries().equals(binaries) || manager.isCompletedExceptionally()
            || manager.isDone() && !manager.join().alive()))
        {
            discard();
        }
        if (manager == null)
        {
            CompletableFuture<TestManager> starting = new CompletableFuture<>();
            Thread starter = new Thread(() -> start(endpoint, starting), "EDT-MCP test manager start"); //$NON-NLS-1$
            starter.setDaemon(true);
            manager = starting;
            binaries = endpoint.binaries();
            starter.start();
            watch();
        }
        try
        {
            return manager.get(left(deadline), TimeUnit.MILLISECONDS);
        }
        catch (TimeoutException e)
        {
            throw Refusals.state("The 1C test manager is still starting; the first start on a platform version creates " //$NON-NLS-1$
                + "a small service infobase in the EDT workspace. " + McpConstants.NOTHING_RAN_RETRY_IS_SAFE); //$NON-NLS-1$
        }
        catch (ExecutionException e)
        {
            manager = null;
            Log.warning("The 1C test manager could not be started", e.getCause()); //$NON-NLS-1$
            throw Refusals.state("The 1C test manager could not be started, so nothing was done. " //$NON-NLS-1$
                + (e.getCause().getMessage() == null ? e.getCause().toString() : e.getCause().getMessage()));
        }
    }

    private void start(Endpoint endpoint, CompletableFuture<TestManager> starting)
    {
        try
        {
            TestManager started = factory.create(endpoint);
            // Discarded meanwhile: nobody else would ever end it.
            if (!starting.complete(started)) { started.close(); }
        }
        catch (Exception | LinkageError e) // NOSONAR the waiting call reports it
        {
            if (e instanceof InterruptedException) { Thread.currentThread().interrupt(); }
            starting.completeExceptionally(e);
        }
    }

    private void connect(ManagerExchange exchange, ILaunch launch, Endpoint endpoint, long callDeadline)
        throws InterruptedException
    {
        if (connected == launch) { return; }
        connected = null;
        long deadline = Math.min(System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(CONNECT_MILLIS), callDeadline);
        String reason;
        do
        {
            try
            {
                JsonObject answer = exchange.call("connect", Map.of("port", endpoint.port()), left(deadline)); //$NON-NLS-1$ //$NON-NLS-2$
                if (answer.get("ok").getAsBoolean()) //$NON-NLS-1$
                {
                    connected = launch;
                    return;
                }
                reason = text(answer, "error"); //$NON-NLS-1$
            }
            catch (TimeoutException e)
            {
                reason = "no answer in time"; //$NON-NLS-1$
                break;
            }
            Thread.sleep(500);
        }
        while (System.nanoTime() < deadline && !launch.isTerminated());
        throw Refusals.state("The client does not answer on its test port " + endpoint.port() + " (" + reason //$NON-NLS-1$ //$NON-NLS-2$
            + "). Nothing was done. It may still be starting, wait in a login or licence dialog, or be stopped at a " //$NON-NLS-1$
            + "breakpoint: look with get_client_screenshot or debug_status and retry. Two clients cannot share a port."); //$NON-NLS-1$
    }

    private JsonObject send(ManagerExchange exchange, String operation, Map<String, ?> arguments, long millis)
        throws InterruptedException
    {
        JsonObject answer;
        try
        {
            answer = exchange.call(operation, arguments, millis);
        }
        catch (TimeoutException e)
        {
            throw noAnswer(operation, "The client did not answer in " + millis / 1000 + " s: it may be computing or be " //$NON-NLS-1$ //$NON-NLS-2$
                + "stopped at a breakpoint (see debug_status).", e); //$NON-NLS-1$
        }
        if (answer.get("ok").getAsBoolean()) { return answer.getAsJsonObject("result"); } //$NON-NLS-1$ //$NON-NLS-2$
        if (answer.has("connectionLost")) //$NON-NLS-1$
        {
            connected = null;
            throw noAnswer(operation, "The connection to the client was lost: " + text(answer, "error") //$NON-NLS-1$ //$NON-NLS-2$
                + " See debug_status.", null); //$NON-NLS-1$
        }
        throw new ClientRefusal(text(answer, "error"), answer.getAsJsonObject("state")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    /** Only an action leaves something to find out; a read that got no answer is simply repeated. */
    private static IllegalStateException noAnswer(String operation, String what, Exception cause)
    {
        return ACT.equals(operation) ? new UnknownOutcome(what, cause) : Refusals.state(what);
    }

    private static String text(JsonObject answer, String key)
    {
        return answer.has(key) ? answer.get(key).getAsString() : "no reason given"; //$NON-NLS-1$
    }

    /** An action was sent and it is not known whether it was carried out. */
    static final class UnknownOutcome extends IllegalStateException
    {
        private static final long serialVersionUID = 1L;

        UnknownOutcome(String message, Exception cause)
        {
            super(message, cause);
        }
    }

    /** The client answered that it could not do it; {@link #state()} shows what is on the screen instead. */
    public static final class ClientRefusal extends IllegalStateException
    {
        private static final long serialVersionUID = 1L;
        private final transient JsonObject state;

        ClientRefusal(String message, JsonObject state)
        {
            super(message);
            this.state = state;
        }

        public JsonObject state() { return state; }
    }

    // Lifetime ------------------------------------------------------------------------------------------------

    private void watch()
    {
        if (sweeper != null) { return; }
        sweeper = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "EDT-MCP test manager watch"); //$NON-NLS-1$
            thread.setDaemon(true);
            return thread;
        });
        sweeper.scheduleWithFixedDelay(this::sweep, 15, 15, TimeUnit.SECONDS);
        ListenerDisposables.register(this::shutdown);
    }

    /** Gives the licence back once nothing needs the manager. */
    void sweep()
    {
        if (!lock.tryLock()) { return; }
        try
        {
            boolean clientGone = connected != null && connected.isTerminated();
            if (manager != null && manager.isDone() && (clientGone || System.nanoTime() - lastUse > IDLE_NANOS)) { discard(); }
        }
        catch (RuntimeException e) // NOSONAR a failed sweep must not end the schedule
        {
            Log.warning("Could not end the idle 1C test manager", e); //$NON-NLS-1$
        }
        finally
        {
            lock.unlock();
        }
    }

    private void discard()
    {
        CompletableFuture<TestManager> old = manager;
        manager = null;
        connected = null;
        if (old == null || old.cancel(false) || old.isCompletedExceptionally()) { return; }
        try
        {
            old.join().close();
        }
        catch (CompletionException e)
        {
            Log.warning("Could not end the 1C test manager", e); //$NON-NLS-1$
        }
    }

    void shutdown()
    {
        lock.lock();
        try
        {
            if (sweeper != null) { sweeper.shutdownNow(); }
            sweeper = null;
            discard();
        }
        finally
        {
            lock.unlock();
        }
    }

    // The client under test -----------------------------------------------------------------------------------

    static Endpoint endpoint(ILaunch launch)
    {
        ILaunchConfiguration config = launch.getLaunchConfiguration();
        String mode = config == null ? "" //$NON-NLS-1$
            : LaunchConfigUtils.readAttribute(config, LaunchConfigUtils.ATTR_AUTOMATED_TESTING_MODE, ""); //$NON-NLS-1$
        if (!LaunchConfigUtils.VALUE_AUTOMATED_TESTING_TEST_CLIENT.equals(mode))
        {
            throw Refusals.state("This client was started without automated testing, so its forms cannot be read. " //$NON-NLS-1$
                + "End it with terminate_launch and start it again with launch and automatedTestingMode 'TESTCLIENT'."); //$NON-NLS-1$
        }
        return new Endpoint(binaries(ClientWindowLaunch.pids(launch)), port(config));
    }

    private static int port(ILaunchConfiguration config)
    {
        try
        {
            return config.getAttribute(LaunchConfigUtils.ATTR_AUTOMATED_TESTING_PORT_NUMBER,
                LaunchConfigUtils.DEFAULT_AUTOMATED_TESTING_PORT);
        }
        catch (CoreException e)
        {
            throw new IllegalStateException("The launch configuration cannot be read: " + e.getMessage(), e); //$NON-NLS-1$
        }
    }

    /** The manager must be of the client's own platform version, so the running process names the binaries. */
    private static Path binaries(Set<Long> pids)
    {
        return pids.stream().flatMap(pid -> ProcessHandle.of(pid).stream())
            .flatMap(handle -> handle.info().command().stream()).map(Path::of)
            .filter(path -> path.getFileName().toString().startsWith("1cv8")).map(Path::getParent).findFirst() //$NON-NLS-1$
            .orElseThrow(() -> Refusals.state("This launch has no running 1C client process: a web client or a server " //$NON-NLS-1$
                + "launch cannot be operated, and a starting client has none yet. Check debug_status and retry.")); //$NON-NLS-1$
    }
}
