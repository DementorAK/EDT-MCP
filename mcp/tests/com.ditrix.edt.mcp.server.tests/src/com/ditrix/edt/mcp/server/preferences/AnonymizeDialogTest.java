// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.ditrix.edt.mcp.server.utils.anonymization.InfobaseAnonymizer.Outcome;
import com.ditrix.edt.mcp.server.utils.anonymization.InfobaseAnonymizer.State;

/** What the window says at the end. */
public class AnonymizeDialogTest
{
    private static String text(State state, int merged, List<String> missing, String error)
    {
        return AnonymizeDialog.describe(new Outcome(state, 3, merged, missing, List.of(), error));
    }

    @Test
    public void testEveryUnfinishedStateHasItsOwnTextWithTheReason()
    {
        assertEquals(State.values().length,
            Arrays.stream(State.values()).map(state -> text(state, 0, List.of(), "why")).distinct().count()); //$NON-NLS-1$
        assertTrue(text(State.FAILED, 0, List.of(), "why").contains("why")); //$NON-NLS-1$ //$NON-NLS-2$
        assertTrue(text(State.LOG_KEPT, 0, List.of(), "why").contains("why")); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testJoinedRecordsAndMissingFieldsAreToldOnlyWhenThereAreAny()
    {
        String plain = text(State.DONE, 0, List.of(), null);
        assertFalse(plain.contains("\n")); //$NON-NLS-1$
        String full = text(State.DONE, 2, Collections.nCopies(6, "Catalog.A"), null); //$NON-NLS-1$
        assertEquals(3, full.split("\n").length); //$NON-NLS-1$
        assertEquals(5, full.split("Catalog.A", -1).length - 1); //$NON-NLS-1$
        assertTrue(full.contains("...")); //$NON-NLS-1$
    }
}
