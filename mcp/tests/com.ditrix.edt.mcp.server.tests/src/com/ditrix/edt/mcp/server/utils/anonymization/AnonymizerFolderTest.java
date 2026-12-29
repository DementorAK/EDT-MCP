// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.anonymization;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;
import com.ditrix.edt.mcp.server.utils.anonymization.AnonymizerFolder.Progress;
import com.ditrix.edt.mcp.server.utils.anonymization.AnonymizerFolder.Result;
import com.ditrix.edt.mcp.server.utils.anonymization.AnonymizerFolder.State;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Control;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** The job, the wait and the result of an anonymization, with a client that is played by the test. */
public class AnonymizerFolderTest
{
    private static final String DONE = "{\"state\":\"done\",\"changed\":7,\"missing\":[\"Catalog.A.B\"],\"merged\":1," //$NON-NLS-1$
        + "\"control\":[{\"object\":\"Catalog.A\",\"ref\":\"r\",\"field\":\"Description\",\"value\":\"P 1\"}]}"; //$NON-NLS-1$

    @Rule
    public TemporaryFolder temporary = new TemporaryFolder();

    /** Does one step each time it is asked whether it lives. */
    private final class PlayedClient implements AnonymizerFolder.Client
    {
        private final List<Runnable> steps;
        private boolean killed;

        PlayedClient(Runnable... steps)
        {
            this.steps = new ArrayList<>(List.of(steps));
        }

        @Override
        public boolean alive()
        {
            if (killed || steps.isEmpty())
            {
                return false;
            }
            if (steps.size() > 1 || steps.get(0) != HANGS)
            {
                steps.remove(0).run();
            }
            return true;
        }

        @Override
        public void kill()
        {
            killed = true;
        }
    }

    private static final Runnable HANGS = () -> { /* the client stays open */ };

    private AnonymizerFolder folder() throws IOException
    {
        return new AnonymizerFolder(temporary.getRoot().toPath(), 1);
    }

    private static Runnable writes(AnonymizerFolder folder, String name, String text)
    {
        return () -> {
            try
            {
                Files.writeString(folder.directory().resolve(name), "\uFEFF" + text); //$NON-NLS-1$
            }
            catch (IOException e)
            {
                throw new UncheckedIOException(e);
            }
        };
    }

    @Test
    public void testJobHoldsOnlyRulesThatChangeSomething() throws Exception
    {
        try (AnonymizerFolder folder = folder())
        {
            folder.write(new AnonymizationRules(Map.of(
                "Catalog.Физлица", Map.of("Description", new AnonymizationRules.Rule(Action.TEMPLATE, "Лицо ##", "Владелец"), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                    "Код", AnonymizationRules.Rule.of(Action.KEEP)), //$NON-NLS-1$
                "Catalog.Kept", Map.of("A", AnonymizationRules.Rule.of(Action.KEEP)), //$NON-NLS-1$ //$NON-NLS-2$
                "InformationRegister.R", Map.of("*", AnonymizationRules.Rule.of(Action.DELETE))), Set.of()), true); //$NON-NLS-1$ //$NON-NLS-2$
            JsonObject job = JsonParser.parseString(Files.readString(folder.directory().resolve("job.json"))) //$NON-NLS-1$
                .getAsJsonObject();
            assertEquals(JsonParser.parseString("{\"clearExchange\":true,\"objects\":[{\"name\":\"Catalog.Физлица\"," //$NON-NLS-1$
                + "\"rules\":[{\"key\":\"Description\",\"action\":\"template\",\"template\":\"Лицо ##\"," //$NON-NLS-1$
                + "\"numberOf\":\"Владелец\"}]},{\"name\":\"InformationRegister.R\",\"rules\":[{\"key\":\"*\"," //$NON-NLS-1$
                + "\"action\":\"delete\"}]}]}"), job); //$NON-NLS-1$
        }
    }

    @Test
    public void testProgressAndResult() throws Exception
    {
        List<Progress> seen = new ArrayList<>();
        Path directory;
        try (AnonymizerFolder folder = folder())
        {
            directory = folder.directory();
            Result result = folder.await(new PlayedClient(
                writes(folder, "progress.json", "{\"done\":1,\"total\":2,\"object\":\"Catalog.A\"}"), //$NON-NLS-1$ //$NON-NLS-2$
                writes(folder, "result.json", DONE)), seen::add, () -> false); //$NON-NLS-1$
            assertEquals(new Result(State.DONE, 7, 1, List.of("Catalog.A.B"), //$NON-NLS-1$
                List.of(new Control("Catalog.A", "r", "Description", "P 1")), null), result); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        }
        assertEquals(List.of(new Progress(1, 2, "Catalog.A")), seen); //$NON-NLS-1$
        assertFalse(Files.exists(directory));
    }

    @Test
    public void testClientThatStaysOpenAfterTheResultIsEnded() throws Exception
    {
        try (AnonymizerFolder folder = folder())
        {
            PlayedClient client = new PlayedClient(writes(folder, "result.json", DONE), HANGS); //$NON-NLS-1$
            assertEquals(State.DONE, folder.await(client, step -> { /* not watched */ }, () -> false).state());
            assertTrue(client.killed);
        }
    }

    @Test
    public void testClientThatEndsWithoutAResultHasFailed() throws Exception
    {
        try (AnonymizerFolder folder = folder())
        {
            Result result = folder.await(new PlayedClient(), step -> { /* not watched */ }, () -> false);
            assertEquals(State.FAILED, result.state());
            assertEquals("", result.error()); //$NON-NLS-1$
        }
    }

    @Test
    public void testStopAtTheSecurityWarningEndsTheClient() throws Exception
    {
        try (AnonymizerFolder folder = folder())
        {
            PlayedClient client = new PlayedClient(HANGS);
            assertEquals(State.STOPPED, folder.await(client, step -> { /* not watched */ }, () -> true).state());
            assertTrue(client.killed);
        }
    }

    /** A client in the middle of its work ends by itself between two objects. */
    @Test
    public void testStopLeavesTheTimeToAWorkingClient() throws Exception
    {
        try (AnonymizerFolder folder = folder())
        {
            Runnable waits = () -> { /* busy with a large object */ };
            PlayedClient client = new PlayedClient(
                writes(folder, "progress.json", "{\"done\":0,\"total\":1,\"object\":\"A\"}"), waits, waits, waits, //$NON-NLS-1$ //$NON-NLS-2$
                () -> assertTrue(Files.exists(folder.directory().resolve("stop"))), //$NON-NLS-1$
                writes(folder, "result.json", "{\"state\":\"stopped\",\"changed\":3,\"missing\":[],\"merged\":0}")); //$NON-NLS-1$ //$NON-NLS-2$
            Result result = folder.await(client, step -> { /* not watched */ }, () -> true);
            assertEquals(State.STOPPED, result.state());
            assertEquals(3, result.changed());
            assertFalse(client.killed);
        }
    }

    @Test
    public void testFailureKeepsTheWordsOfThePlatform()
    {
        assertEquals("busy", AnonymizerFolder.result(JsonParser //$NON-NLS-1$
            .parseString("{\"state\":\"failed\",\"error\":\"busy\"}").getAsJsonObject()).error()); //$NON-NLS-1$
    }

    @Test
    public void theCollectionAsksForOneTextOfEachObject() throws Exception
    {
        AnonymizationRules.Rule text = new AnonymizationRules.Rule(Action.TEMPLATE, "T #", null); //$NON-NLS-1$
        try (AnonymizerFolder folder = folder())
        {
            folder.writeCollect(new AnonymizationRules(Map.of("Catalog.A", Map.of("Code2", text, "Description", text, //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                "Rows.B", text, "C", AnonymizationRules.Rule.of(Action.CLEAR)), "InformationRegister.R", Map.of("D", text), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
                "Constant.K", Map.of("K", text)), Set.of())); //$NON-NLS-1$ //$NON-NLS-2$
            assertEquals("{\"collect\":[{\"object\":\"Catalog.A\",\"fields\":[\"Description\",\"Code2\"]}]}", //$NON-NLS-1$
                Files.readString(folder.directory().resolve("job.json"))); //$NON-NLS-1$
        }
        AnonymizerFolder.Result result = AnonymizerFolder.result(JsonParser.parseString("{\"state\":\"collected\"," //$NON-NLS-1$
            + "\"control\":[{\"object\":\"Catalog.A\",\"ref\":\"r\",\"field\":\"C\",\"value\":\"v\"}]}").getAsJsonObject()); //$NON-NLS-1$
        assertEquals(State.COLLECTED, result.state());
        assertEquals(List.of(new Control("Catalog.A", "r", "C", "v")), result.control()); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    @Test
    public void theCheckSendsTheReferencesAndReadsWhatDiffers() throws Exception
    {
        try (AnonymizerFolder folder = folder())
        {
            folder.write(List.of(new Control("Catalog.A", "r", "Description", "P 1"))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            assertEquals("{\"control\":[{\"object\":\"Catalog.A\",\"ref\":\"r\",\"field\":\"Description\",\"value\":\"P 1\"}]}", //$NON-NLS-1$
                java.nio.file.Files.readString(folder.directory().resolve("job.json"))); //$NON-NLS-1$
        }
        AnonymizerFolder.Result result = AnonymizerFolder.result(
            JsonParser.parseString("{\"state\":\"checked\",\"differs\":\"Catalog.A\"}").getAsJsonObject()); //$NON-NLS-1$
        assertEquals(State.CHECKED, result.state());
        assertEquals("Catalog.A", result.error()); //$NON-NLS-1$
    }
}
