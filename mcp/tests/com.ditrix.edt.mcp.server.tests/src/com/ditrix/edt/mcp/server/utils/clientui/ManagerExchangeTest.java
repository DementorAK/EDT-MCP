// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.utils.clientui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeoutException;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** The long poll itself: who may use it, and that no command is ever handed out twice. */
public class ManagerExchangeTest
{
    private final HttpClient http = HttpClient.newHttpClient();
    private ManagerExchange exchange;

    @Before public void open() throws Exception
    {
        exchange = new ManagerExchange();
    }

    @After public void close()
    {
        exchange.close();
    }

    private HttpResponse<String> poll(String token) throws Exception
    {
        return http.send(FakeManager.request("http://127.0.0.1:" + exchange.port() + "/next", token).build(),
            HttpResponse.BodyHandlers.ofString());
    }

    private void answer(int id, String word) throws Exception
    {
        http.send(FakeManager.request("http://127.0.0.1:" + exchange.port() + "/result", exchange.token())
            .POST(HttpRequest.BodyPublishers.ofString("{\"id\":" + id + ",\"ok\":true,\"word\":\"" + word + "\"}")).build(),
            HttpResponse.BodyHandlers.discarding());
    }

    @Test public void aStrangerGetsNoCommand() throws Exception
    {
        assertEquals(401, poll("wrong").statusCode());
        assertFalse(exchange.firstPoll().isDone());
    }

    @Test public void aCommandIsAnswered() throws Exception
    {
        CompletableFuture<HttpResponse<String>> polled = CompletableFuture.supplyAsync(() -> unchecked(() -> poll(exchange.token())));
        CompletableFuture<JsonObject> called = CompletableFuture.supplyAsync(
            () -> unchecked(() -> exchange.call("read", Map.of("window", "Goods \u0422\u043E\u0432\u0430\u0440"), 5000)));
        JsonObject command = JsonParser.parseString(polled.get().body()).getAsJsonObject();
        assertEquals("read", command.get("op").getAsString());
        assertEquals("Goods \u0422\u043E\u0432\u0430\u0440", command.getAsJsonObject("args").get("window").getAsString());
        answer(command.get("id").getAsInt(), "done");
        assertEquals("done", called.get().get("word").getAsString());
        assertFalse(exchange.busy());
        assertTrue(exchange.firstPoll().isDone());
    }

    @Test public void aLateAnswerSettlesItsOwnCommandOnly() throws Exception
    {
        assertThrows(TimeoutException.class, () -> exchange.call("act", Map.of(), 50));
        assertTrue(exchange.busy());
        assertFalse(exchange.settled(50));
        int id = JsonParser.parseString(poll(exchange.token()).body()).getAsJsonObject().get("id").getAsInt();
        answer(id + 1, "someone else's");
        assertTrue(exchange.busy());
        answer(id, "late");
        assertTrue(exchange.settled(2000));
    }

    @FunctionalInterface
    private interface Checked<T>
    {
        T get() throws Exception;
    }

    private static <T> T unchecked(Checked<T> work)
    {
        try
        {
            return work.get();
        }
        catch (Exception e)
        {
            throw new IllegalStateException(e);
        }
    }
}
