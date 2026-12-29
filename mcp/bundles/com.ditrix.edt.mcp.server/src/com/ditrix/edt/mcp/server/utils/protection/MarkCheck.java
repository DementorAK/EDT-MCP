// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.eclipse.debug.core.ILaunch;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.host.PluginState;
import com.ditrix.edt.mcp.server.utils.PlatformFailures;
import com.ditrix.edt.mcp.server.utils.eventlog.EventLogLocator;
import com.ditrix.edt.mcp.server.utils.eventlog.EventLogStart;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Control;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Entry;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Mark;

/**
 * Checks that an infobase with the mark is still the one that was anonymized. Real data loaded into it later shows in two
 * ways: its event log has records older than the mark, or a control reference has another text. The log is looked at on
 * every read. The references need a 1C client, so they are compared once for each client that is started.
 */
public final class MarkCheck
{
    /** Compares the control references with the infobase. */
    @FunctionalInterface
    public interface References
    {
        /**
         * @return the full name of the first object with another text, or an empty string
         * @throws Exception when they could not be compared
         */
        String differs(String address, List<Control> control) throws Exception; // NOSONAR the platform services throw unrelated checked exceptions
    }

    /** A tool call has to answer; the comparison goes on, and the next call finds its result. */
    private static final long WAIT_SECONDS = 40;

    private static final DateTimeFormatter LOG_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss"); //$NON-NLS-1$

    private static volatile References references = (address, control) -> {
        throw new IllegalStateException("The plugin is starting"); //$NON-NLS-1$
    };

    /** The comparison of each started client, by its launch. */
    private static final Map<ILaunch, CompletableFuture<String>> COMPARED = new WeakHashMap<>();

    private MarkCheck()
    {
    }

    /** Sets who compares the references; the plugin does it once when it starts. */
    public static void install(References source)
    {
        references = source;
    }

    /** @return when the event log of a file infobase begins, for a new mark; {@code null} for another infobase */
    public static Long logStart(String address)
    {
        Path directory = InfobaseAddress.directoryOf(address);
        if (directory == null)
        {
            return null;
        }
        Long first = EventLogStart.of(directory.resolve(EventLogLocator.LOG_DIR_NAME));
        return first == null ? Long.valueOf(LocalDateTime.now().format(LOG_TIME)) : first;
    }

    /**
     * Checks the mark, if there is one, and takes it away when the data has been replaced.
     *
     * @param launch the client whose data is wanted, or {@code null} when no client takes part
     * @return why the data cannot be read just now, or {@code null}
     */
    static String verify(InfobaseProtection protection, String address, ILaunch launch)
    {
        Entry entry = address == null ? null : protection.entries().get(address);
        if (entry == null || !entry.checked() || entry.mark() == null)
        {
            return null;
        }
        if (olderLog(address, entry.mark()))
        {
            replaced(address, entry, "its event log has records older than the mark"); //$NON-NLS-1$
            return null;
        }
        if (launch == null || entry.mark().control().isEmpty())
        {
            return null;
        }
        try
        {
            String differs = compare(launch, address, entry.mark().control()).get(WAIT_SECONDS, TimeUnit.SECONDS);
            if (!differs.isEmpty())
            {
                replaced(address, entry, "the control reference of " + differs + " has another text"); //$NON-NLS-1$ //$NON-NLS-2$
            }
            return null;
        }
        catch (TimeoutException e)
        {
            return "AIDA MCP is still checking that infobase '" + entry.name() //$NON-NLS-1$
                + "' is the anonymized one. 1C may be waiting for the user's answer in its window. Repeat the call later."; //$NON-NLS-1$
        }
        catch (ExecutionException e)
        {
            return "AIDA MCP could not check that infobase '" + entry.name() //$NON-NLS-1$
                + "' is the anonymized one, so its data was not read: " + PlatformFailures.describe(e.getCause()) //$NON-NLS-1$
                + ". Repeat the call; if it fails again, ask the user."; //$NON-NLS-1$
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
            return "The call was cancelled."; //$NON-NLS-1$
        }
    }

    /** @return whether the data of this client has been found to be the anonymized one, without checking it now */
    static boolean verified(InfobaseProtection protection, String address, ILaunch launch)
    {
        Entry entry = address == null ? null : protection.entries().get(address);
        if (entry == null || !entry.checked() || entry.mark() == null)
        {
            return true;
        }
        if (olderLog(address, entry.mark()))
        {
            return false;
        }
        if (entry.mark().control().isEmpty())
        {
            return true;
        }
        synchronized (COMPARED)
        {
            CompletableFuture<String> known = COMPARED.get(launch);
            return known != null && known.isDone() && !known.isCompletedExceptionally() && known.join().isEmpty();
        }
    }

    private static boolean olderLog(String address, Mark mark)
    {
        Path directory = mark.logStart() == null ? null : InfobaseAddress.directoryOf(address);
        Long first = directory == null ? null : EventLogStart.of(directory.resolve(EventLogLocator.LOG_DIR_NAME));
        return first != null && first < mark.logStart();
    }

    private static CompletableFuture<String> compare(ILaunch launch, String address, List<Control> control)
    {
        synchronized (COMPARED)
        {
            CompletableFuture<String> known = COMPARED.get(launch);
            if (known != null && !known.isCompletedExceptionally())
            {
                return known;
            }
            CompletableFuture<String> result = new CompletableFuture<>();
            Thread worker = new Thread(() -> {
                try
                {
                    result.complete(references.differs(address, control));
                }
                catch (Exception e) // NOSONAR it is told to the caller, and the next call tries again
                {
                    result.completeExceptionally(e);
                }
            }, "AIDA MCP control references"); //$NON-NLS-1$
            worker.setDaemon(true);
            COMPARED.put(launch, result);
            worker.start();
            return result;
        }
    }

    private static void replaced(String address, Entry entry, String reason)
    {
        Log.warning("The data of infobase '" + entry.name() + "' has been replaced since its anonymization: " + reason); //$NON-NLS-1$ //$NON-NLS-2$
        InfobaseProtection.saveReplaced(PluginState.current().getPreferenceStore(), address, entry.mark());
    }
}
