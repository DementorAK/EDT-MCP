// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.eventlog;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.utils.eventlog.EventLogReader.EventLogException;

/** Tells when an event log begins, by its first record: the names of its files can be older than what is left in them. */
public final class EventLogStart
{
    private static final Pattern RECORD = Pattern.compile("^\\{(\\d{14}),"); //$NON-NLS-1$

    private EventLogStart()
    {
    }

    /**
     * @param logDirectory the {@code 1Cv8Log} folder
     * @return the time of the oldest record as {@code YYYYMMDDhhmmss}, or {@code null} when the log is empty, is not
     *     there or cannot be read
     */
    public static Long of(Path logDirectory)
    {
        if (!Files.isDirectory(logDirectory))
        {
            return null;
        }
        try
        {
            for (Path partition : EventLogPartitions.listAllPartitions(logDirectory))
            {
                Long first = firstRecord(partition);
                if (first != null)
                {
                    return first;
                }
            }
        }
        catch (IOException | EventLogException e)
        {
            Log.warning("Cannot tell when an event log begins: " + e.getMessage()); //$NON-NLS-1$
        }
        return null;
    }

    private static Long firstRecord(Path partition) throws IOException
    {
        // A record can hold any bytes, and only ASCII is looked at.
        try (BufferedReader reader = Files.newBufferedReader(partition, StandardCharsets.ISO_8859_1))
        {
            for (String line = reader.readLine(); line != null; line = reader.readLine())
            {
                Matcher record = RECORD.matcher(line);
                if (record.find())
                {
                    return Long.valueOf(record.group(1));
                }
            }
            return null;
        }
    }
}
