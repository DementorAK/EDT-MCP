// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

/** Tests {@link DesignerSuspension}. */
public class DesignerSuspensionTest
{
    private final List<String> calls = new ArrayList<>();

    private DesignerSuspension.Connection connection(String name, boolean suspends, boolean resumes)
    {
        return new DesignerSuspension.Connection()
        {
            @Override
            public void suspend()
            {
                calls.add("suspend " + name);
                if (!suspends)
                {
                    throw new IllegalStateException("busy");
                }
            }

            @Override
            public void resume()
            {
                calls.add("resume " + name);
                if (!resumes)
                {
                    throw new IllegalStateException("locked");
                }
            }
        };
    }

    @Test
    public void everySuspendedDesignerIsConnectedAgainOnce()
    {
        DesignerSuspension suspension = new DesignerSuspension(
            List.of(connection("a", true, false), connection("b", true, true)));
        assertEquals(List.of("suspend a", "suspend b"), calls);
        suspension.close();
        suspension.close();
        assertEquals(List.of("suspend a", "suspend b", "resume a", "resume b"), calls);
    }

    @Test
    public void aDesignerThatWasNotSuspendedIsLeftAlone()
    {
        try (DesignerSuspension suspension = new DesignerSuspension(
            List.of(connection("a", false, true), connection("b", true, true))))
        {
            assertEquals(List.of("suspend a", "suspend b"), calls);
        }
        assertEquals(List.of("suspend a", "suspend b", "resume b"), calls);
    }

    @Test
    public void anInfobaseWithoutAReferenceHasNothingToSuspend()
    {
        DesignerSuspension.of(null).close();
        assertEquals(List.of(), calls);
    }
}
