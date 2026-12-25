// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.utils.clientui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import org.eclipse.debug.core.ILaunch;
import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.gson.JsonObject;

import com.ditrix.edt.mcp.server.utils.clientui.ClientUi.ClientRefusal;
import com.ditrix.edt.mcp.server.utils.clientui.ClientUi.Endpoint;

/** One manager for all clients, and what the caller learns when something does not work. */
public class ClientUiTest
{
    private static final String DONE = "{\"ok\":true,\"result\":{\"activeWindow\":\"Goods\"}}";

    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    private final List<FakeManager> managers = new ArrayList<>();
    private final AtomicBoolean terminated = new AtomicBoolean();
    private volatile Function<JsonObject, String> answers = command -> DONE;
    private Path binaries = Path.of("1cv8", "8.3.27.1", "bin");
    private final ClientUi ui = new ClientUi(endpoint -> TestManager.start(endpoint.executable("1cv8c"),
        folder.getRoot().toPath().resolve("infobase"), line -> {
            FakeManager manager = new FakeManager(line, command -> answers.apply(command));
            managers.add(manager);
            return manager;
        }), launch -> new Endpoint(binaries, 1538));

    @After public void stop()
    {
        ui.shutdown();
    }

    private ILaunch launch()
    {
        return (ILaunch)Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { ILaunch.class },
            (self, method, arguments) -> switch (method.getName())
            {
                case "isTerminated" -> terminated.get();
                case "equals" -> self == arguments[0];
                case "hashCode" -> 1;
                default -> null;
            });
    }

    private String refusal(ILaunch launch, long budget)
    {
        return assertThrows(IllegalStateException.class, () -> ui.call(launch, "act", Map.of(), budget)).getMessage();
    }

    @Test public void oneManagerServesSeveralClients() throws Exception
    {
        ILaunch first = launch();
        ILaunch second = launch();
        assertEquals("Goods", ui.call(first, "read", Map.of(), 20_000).get("activeWindow").getAsString());
        ui.call(first, "read", Map.of(), 20_000);
        ui.call(second, "read", Map.of(), 20_000);
        assertEquals(1, managers.size());
        assertEquals(List.of("connect", "read", "read", "connect", "read"), managers.get(0).operations());
        assertEquals("only the start-up file's folder is left", 0, folder.getRoot().list().length);
    }

    @Test public void anotherPlatformVersionGetsItsOwnManager() throws Exception
    {
        ui.call(launch(), "read", Map.of(), 20_000);
        binaries = Path.of("1cv8", "8.5.1.1", "bin");
        ui.call(launch(), "read", Map.of(), 20_000);
        assertEquals(2, managers.size());
        assertFalse(managers.get(0).alive());
    }

    @Test public void theManagerEndsWithItsClient() throws Exception
    {
        ui.call(launch(), "read", Map.of(), 20_000);
        ui.sweep();
        assertTrue(managers.get(0).alive());
        terminated.set(true);
        ui.sweep();
        assertFalse(managers.get(0).alive());
        assertTrue(managers.get(0).operations().contains("stop"));
    }

    @Test public void aRefusalCarriesTheStateOfTheClient()
    {
        answers = command -> "connect".equals(command.get("op").getAsString()) ? DONE
            : "{\"ok\":false,\"error\":\"No element\",\"state\":{\"activeWindow\":\"Question\"}}";
        ClientRefusal refusal = assertThrows(ClientRefusal.class, () -> ui.call(launch(), "act", Map.of(), 20_000));
        assertEquals("No element", refusal.getMessage());
        assertEquals("Question", refusal.state().get("activeWindow").getAsString());
    }

    @Test public void aLostConnectionIsMadeAnew() throws Exception
    {
        ILaunch launch = launch();
        answers = command -> "connect".equals(command.get("op").getAsString()) ? DONE
            : "{\"ok\":false,\"error\":\"gone\",\"connectionLost\":true}";
        assertThrows(ClientUi.UnknownOutcome.class, () -> ui.call(launch, "act", Map.of(), 20_000));
        String read = assertThrows(IllegalStateException.class, () -> ui.call(launch, "read", Map.of(), 20_000)).getMessage();
        assertTrue(read, read.contains("connection to the client was lost"));
        answers = command -> DONE;
        ui.call(launch, "read", Map.of(), 20_000);
        assertEquals(List.of("connect", "act", "connect", "read", "connect", "read"), managers.get(0).operations());
    }

    @Test public void afterATimeoutNothingNewIsSent() throws Exception
    {
        ILaunch launch = launch();
        ui.call(launch, "read", Map.of(), 20_000);
        answers = command -> null;
        assertThrows(ClientUi.UnknownOutcome.class, () -> ui.call(launch, "act", Map.of(), 12_000));
        assertTrue(refusal(launch, 20_000).contains("nothing new was sent"));
        assertEquals(List.of("connect", "read", "act"), managers.get(0).operations());
    }

    @Test public void aFailedStartIsReportedAndTriedAgain()
    {
        int[] starts = { 0 };
        ClientUi failing = new ClientUi(endpoint -> {
            starts[0]++;
            throw new IOException("no thick client");
        }, launch -> new Endpoint(binaries, 1538));
        for (int i = 0; i < 2; i++)
        {
            String message = assertThrows(IllegalStateException.class, () -> failing.call(launch(), "read", Map.of(), 20_000)).getMessage();
            assertTrue(message, message.contains("no thick client") && message.contains("nothing was done"));
        }
        assertEquals(2, starts[0]);
        failing.shutdown();
    }

    @Test public void theVersionIsReadFromTheInstallationFolder()
    {
        assertEquals("8.3.27.1", new Endpoint(Path.of("1cv8", "8.3.27.1", "bin"), 1).version());
        assertEquals("8.3.27.1", new Endpoint(Path.of("x86_64", "8.3.27.1"), 1).version());
    }

    @Test public void aRefusalIsWithheldWhileRedactionIsOn()
    {
        JsonObject state = new JsonObject();
        state.addProperty("activeWindow", "Ivan Petrov");
        ClientUiAnswers.Call call = () -> { throw new ClientRefusal("No row for Ivan Petrov", state); };
        String open = ClientUiAnswers.answer("client_ui_action", true, false, call);
        assertTrue(open, open.contains("No row for Ivan Petrov") && open.contains("\"state\""));
        String redacted = ClientUiAnswers.answer("client_ui_action", true, true, call);
        assertFalse(redacted, redacted.contains("Petrov"));
        assertTrue(redacted, redacted.contains("get_client_ui"));
    }

    @Test public void onlyAnActionIsMarkedAsPossiblyDone()
    {
        String unknown = ClientUiAnswers.answer("client_ui_action", true, false,
            () -> { throw new ClientUi.UnknownOutcome("No answer.", null); });
        assertTrue(unknown, unknown.contains("\"mutationOutcomeUnknown\"") && unknown.contains("get_client_ui"));
        for (boolean action : new boolean[] { true, false })
        {
            String interrupted = ClientUiAnswers.answer("tool", action, false, () -> { throw new InterruptedException(); });
            assertTrue(Thread.interrupted());
            assertEquals(interrupted, action, interrupted.contains("\"mutationOutcomeUnknown\""));
        }
    }

    @Test public void anAnswerIsPassedOnAsItIs()
    {
        JsonObject answer = new JsonObject();
        answer.addProperty("activeWindow", "Goods");
        String result = ClientUiAnswers.answer("get_client_ui", false, true, () -> answer);
        assertTrue(result, result.contains("\"activeWindow\"") && result.contains("Goods") && result.contains("true"));
    }
}
