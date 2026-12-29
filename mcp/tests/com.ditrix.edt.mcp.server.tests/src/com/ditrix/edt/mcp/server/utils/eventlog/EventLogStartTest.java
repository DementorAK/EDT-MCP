// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.eventlog;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Tests {@link EventLogStart}. */
public class EventLogStartTest
{
    private static final String HEAD = "\uFEFF1CV8LOG(ver 2.0)\r\n0a0b\r\n\r\n";

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    @Test
    public void theFirstRecordCountsAndNotTheFileName() throws Exception
    {
        Path log = temporary.getRoot().toPath();
        assertNull(EventLogStart.of(log));
        Files.writeString(log.resolve("20261227000000.lgp"), HEAD);
        assertNull(EventLogStart.of(log));
        Files.writeString(log.resolve("20261230000000.lgp"), HEAD + "{20261230010203,N,\r\n{0,0}},\r\n{20261230020000,N,\r\n");
        assertEquals(Long.valueOf(20261230010203L), EventLogStart.of(log));
        Files.writeString(log.resolve("20261227000000.lgp"), HEAD + "{20261229214212,N,\r\n");
        assertEquals(Long.valueOf(20261229214212L), EventLogStart.of(log));
    }

    @Test
    public void aMissingFolderHasNoStart()
    {
        assertNull(EventLogStart.of(temporary.getRoot().toPath().resolve("absent")));
    }
}
