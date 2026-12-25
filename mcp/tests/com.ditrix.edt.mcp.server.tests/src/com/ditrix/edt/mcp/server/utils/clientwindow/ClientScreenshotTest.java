// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.utils.clientwindow;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

public class ClientScreenshotTest
{
    private static final WindowController.Window POPUP = new WindowController.Window("1", 7, "", "V8Window");
    private static final WindowController.Window DIALOG = new WindowController.Window("2", 7, "1C:Enterprise", "V8Window");
    private static final WindowController.Window MAIN = new WindowController.Window("3", 7, "Trade", "V8Window");

    @Test public void takesTheTopmostTitledWindowSoADialogWinsAndAPopupDoesNot()
    {
        assertEquals(DIALOG, ClientScreenshot.select(List.of(POPUP, DIALOG, MAIN), null));
        assertEquals(POPUP, ClientScreenshot.select(List.of(POPUP), null));
    }

    @Test public void takesTheNamedWindow()
    {
        assertEquals(MAIN, ClientScreenshot.select(List.of(POPUP, DIALOG, MAIN), "3"));
        assertEquals(POPUP, ClientScreenshot.select(List.of(POPUP, DIALOG, MAIN), "1"));
    }

    @Test public void anUnknownWindowIsRefusedWithTheOpenOnes()
    {
        String message = assertThrows(IllegalStateException.class,
            () -> ClientScreenshot.select(List.of(POPUP, MAIN), "99")).getMessage();
        assertTrue(message, message.contains("'99'") && message.contains("3 (Trade)") && !message.contains("1 ("));
    }

    @Test public void aClientWithoutWindowsIsRefused()
    {
        assertThrows(IllegalStateException.class, () -> ClientScreenshot.select(List.of(), null));
    }
}
