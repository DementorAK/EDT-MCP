// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.io.File;
import java.nio.file.Path;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com._1c.g5.v8.dt.platform.services.model.FileConnectionString;
import com._1c.g5.v8.dt.platform.services.model.IConnectionString;
import com._1c.g5.v8.dt.platform.services.model.InfobaseReference;
import com._1c.g5.v8.dt.platform.services.model.ServerConnectionString;
import com.e1c.g5.dt.applications.IApplication;

public class InfobaseAddressTest
{
    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void oneFolderHasOneAddress() throws Exception
    {
        File base = temp.newFolder("Base");
        String address = InfobaseAddress.ofDirectory(base.toPath());
        assertEquals(address, InfobaseAddress.of(file(base.getPath() + File.separator)));
        assertEquals(address, InfobaseAddress.ofDirectory(base.toPath().resolve("..").resolve("Base")));
        assertNotEquals(address, InfobaseAddress.ofDirectory(temp.newFolder("Base2").toPath()));
        if (File.separatorChar == '\\')
        {
            assertEquals(address, InfobaseAddress.of(file(base.getPath().toUpperCase())));
        }
    }

    @Test
    public void aMissingFolderStillHasAnAddress()
    {
        Path missing = temp.getRoot().toPath().resolve("gone");
        assertEquals(InfobaseAddress.ofDirectory(missing), InfobaseAddress.of(file(missing.toString())));
    }

    @Test
    public void serverInfobasesIgnoreCase()
    {
        assertEquals("server:srv:1541/trade", InfobaseAddress.of(server("SRV:1541", "Trade")));
        assertNotEquals(InfobaseAddress.of(server("srv", "a")), InfobaseAddress.of(server("srv", "b")));
    }

    @Test
    public void anUnknownPlaceHasNoAddress()
    {
        assertNull(InfobaseAddress.of((InfobaseReference)null));
        assertNull(InfobaseAddress.of(reference(null)));
        assertNull(InfobaseAddress.of(file(" ")));
        assertNull(InfobaseAddress.of(server("srv", null)));
        assertNull(InfobaseAddress.of((IApplication)null));
        assertNull(InfobaseAddress.of(mock(IApplication.class)));
    }

    private static InfobaseReference file(String path)
    {
        FileConnectionString connection = mock(FileConnectionString.class);
        when(connection.getFile()).thenReturn(path);
        return reference(connection);
    }

    private static InfobaseReference server(String server, String name)
    {
        ServerConnectionString connection = mock(ServerConnectionString.class);
        when(connection.getServer()).thenReturn(server);
        when(connection.getReference()).thenReturn(name);
        return reference(connection);
    }

    private static InfobaseReference reference(IConnectionString connection)
    {
        InfobaseReference reference = mock(InfobaseReference.class);
        when(reference.getConnectionString()).thenReturn(connection);
        return reference;
    }
}
