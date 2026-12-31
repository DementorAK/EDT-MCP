// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.debug.core.ILaunch;
import org.eclipse.debug.core.model.IDebugTarget;
import org.eclipse.debug.core.model.IStackFrame;
import org.eclipse.jface.preference.PreferenceStore;
import org.junit.ClassRule;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.ditrix.edt.mcp.server.Activator;
import com.ditrix.edt.mcp.server.ActivatorSwap;
import com.ditrix.edt.mcp.server.host.PluginState;
import com.ditrix.edt.mcp.server.tools.impl.EvaluateExpressionTool;
import com.ditrix.edt.mcp.server.tools.impl.GetEventLogTool;
import com.ditrix.edt.mcp.server.tools.impl.GetTechLogTool;
import com.ditrix.edt.mcp.server.tools.impl.GetVariablesTool;
import com.ditrix.edt.mcp.server.tools.impl.ManageTechLogTool;
import com.ditrix.edt.mcp.server.tools.impl.SetVariableTool;
import com.ditrix.edt.mcp.server.utils.AllowedRootsFixture;
import com.ditrix.edt.mcp.server.utils.DebugSessionRegistry;
import com.ditrix.edt.mcp.server.utils.protection.ConnectedInfobases.Infobase;
import com.ditrix.edt.mcp.server.utils.protection.ConnectedInfobases.Listing;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Entry;

public class InfobaseDataGuardTest
{
    private static final InfobaseProtection ON = new InfobaseProtection(true,
        Map.of("file:real", new Entry("Real", true, null), "file:free", new Entry("Free", false, null)));

    @ClassRule
    public static final AllowedRootsFixture ALLOWED_ROOTS = new AllowedRootsFixture();

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void nothingIsLookedUpWhileTheModeIsOff()
    {
        assertNull(InfobaseDataGuard.refusal(new InfobaseProtection(false, Map.of()), () -> {
            throw new AssertionError("looked up");
        }));
    }

    @Test
    public void aRefusalNamesTheInfobaseAndWhoCanOpenIt()
    {
        String refusal = InfobaseDataGuard.refusal(ON, () -> "file:real");
        assertTrue(refusal, refusal.contains("'Real'") || refusal.contains("\\u0027Real"));
        assertTrue(refusal, refusal.contains("Only the user can open it"));
        assertTrue(InfobaseDataGuard.refusal(ON, () -> "file:new").contains("new to the protection"));
        assertTrue(InfobaseDataGuard.refusal(ON, () -> null).contains("could not be determined"));
        assertNull(InfobaseDataGuard.refusal(ON, () -> "file:free"));
    }

    /** A failed update can quote the names that are no longer unique. */
    @Test
    public void thePlatformTextOfAnUnknownOrClosedInfobaseIsHidden() throws Exception
    {
        PreferenceStore store = new PreferenceStore();
        try (ActivatorSwap swap = ActivatorSwap.install(activator -> when(activator.getPreferenceStore()).thenReturn(store)))
        {
            PluginState.install(Activator::getDefault);
            assertEquals("Not unique: Ivanov", InfobaseDataGuard.platformText("P", "", "Not unique: Ivanov"));
            new InfobaseProtection(true, Map.of()).save(store);
            assertFalse(InfobaseDataGuard.platformText("P", "", "Not unique: Ivanov").contains("Ivanov"));
        }
    }

    @Test
    public void theTechnologicalLogNeedsEveryInfobaseOpen()
    {
        Infobase free = new Infobase("file:free", "Free", List.of("P"));
        Infobase real = new Infobase("file:real", "Real", List.of("P"));
        assertNull(InfobaseDataGuard.technologicalLogRefusal(ON, new Listing(List.of(free), true)));
        assertTrue(InfobaseDataGuard.technologicalLogRefusal(ON, new Listing(List.of(free, real), true)).contains("Real"));
        assertTrue(InfobaseDataGuard.technologicalLogRefusal(ON, new Listing(List.of(free), false))
            .contains("could not all be checked"));
    }

    @Test
    public void anEventLogBelongsToTheInfobaseAroundIt() throws Exception
    {
        Path base = temp.newFolder("base").toPath();
        assertEquals(InfobaseAddress.ofDirectory(base),
            InfobaseDataGuard.addressOfLog(base.resolve("1Cv8Log")));
        assertNull(InfobaseDataGuard.addressOfLog(base.resolve("copy")));
    }

    @Test
    public void theToolsRefuseBeforeTheyRead() throws Exception
    {
        IStackFrame frame = mock(IStackFrame.class);
        IDebugTarget target = mock(IDebugTarget.class);
        when(frame.getDebugTarget()).thenReturn(target);
        when(target.getLaunch()).thenReturn(mock(ILaunch.class));
        String ref = Long.toString(DebugSessionRegistry.get().registerFrame(frame));
        Path log = temp.newFolder("base", "1Cv8Log").toPath();
        Files.writeString(log.resolve("1Cv8.lgf"), "1CV8LOG(ver 2.0)");

        PreferenceStore store = new PreferenceStore();
        new InfobaseProtection(true, Map.of()).save(store);
        try (ActivatorSwap swap = ActivatorSwap.install(activator -> when(activator.getPreferenceStore()).thenReturn(store)))
        {
            PluginState.install(Activator::getDefault);
            assertRefused(new GetVariablesTool().execute(Map.of("frameRef", ref)));
            assertRefused(new EvaluateExpressionTool().execute(Map.of("frameRef", ref, "expression", "1")));
            Map<String, String> change = new HashMap<>(Map.of("frameRef", ref, "value", "1"));
            change.put("variableName", "A");
            change.put("name", "A");
            assertRefused(new SetVariableTool().execute(change));
            assertRefused(new GetEventLogTool().execute(Map.of("logDir", AllowedRootsFixture.rooted(log))));
            assertRefused(new GetTechLogTool().execute(Map.of("mode", "summary", "path", "x")));
            assertRefused(new ManageTechLogTool().execute(Map.of("mode", "export", "path", "x")));
            assertFalse(new GetTechLogTool().execute(Map.of("mode", "describe")).contains("Only the user can open it"));
        }
        verify(frame, never()).getVariables();
    }

    private static void assertRefused(String answer)
    {
        assertTrue(answer, answer.contains("Only the user can open it"));
    }
}
