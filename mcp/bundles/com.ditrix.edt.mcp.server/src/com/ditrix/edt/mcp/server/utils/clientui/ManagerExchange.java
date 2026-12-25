// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 DitriX
package com.ditrix.edt.mcp.server.utils.clientui;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import com.ditrix.edt.mcp.server.protocol.GsonProvider;

/**
 * The loopback long poll between the plugin and its 1C test manager: the manager asks for the next command and
 * posts the answer. A command is handed out once and never repeated, because a lost answer does not mean that
 * the command was not carried out.
 */
final class ManagerExchange implements AutoCloseable
{
    private static final int POLL_SECONDS = 5;

    /** One command on its way. */
    private record Pending(int id, CompletableFuture<JsonObject> answer) { }

    private final HttpServer server;
    private final ExecutorService workers = Executors.newCachedThreadPool(task -> {
        Thread thread = new Thread(task, "EDT-MCP test manager exchange"); //$NON-NLS-1$
        thread.setDaemon(true);
        return thread;
    });
    private final String token;
    private final BlockingQueue<String> commands = new LinkedBlockingQueue<>();
    private final CompletableFuture<Void> firstPoll = new CompletableFuture<>();
    private int sequence;
    private volatile Pending pending;

    ManagerExchange() throws IOException
    {
        byte[] secret = new byte[32];
        new SecureRandom().nextBytes(secret);
        token = HexFormat.of().formatHex(secret);
        server = HttpServer.create(new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0); //$NON-NLS-1$
        server.setExecutor(workers);
        server.createContext("/next", exchange -> answer(exchange, this::next)); //$NON-NLS-1$
        server.createContext("/result", exchange -> answer(exchange, this::result)); //$NON-NLS-1$
        server.start();
    }

    int port() { return server.getAddress().getPort(); }

    String token() { return token; }

    /** Completes when the manager has asked for its first command. */
    CompletableFuture<Void> firstPoll() { return firstPoll; }

    /** @return whether the last command is still being carried out */
    boolean busy()
    {
        Pending last = pending;
        return last != null && !last.answer().isDone();
    }

    /** Waits for a command that outlived its call. */
    boolean settled(long millis) throws InterruptedException
    {
        Pending last = pending;
        if (last == null) { return true; }
        try
        {
            last.answer().get(millis, TimeUnit.MILLISECONDS);
        }
        catch (ExecutionException e)
        {
            return true;
        }
        catch (TimeoutException e)
        {
            return false;
        }
        return true;
    }

    /**
     * @return the manager's answer
     * @throws TimeoutException when none came in time; the command may still be carried out
     */
    JsonObject call(String operation, Map<String, ?> arguments, long millis) throws InterruptedException, TimeoutException
    {
        Pending command;
        synchronized (this)
        {
            command = new Pending(++sequence, new CompletableFuture<>());
            pending = command;
        }
        commands.add(GsonProvider.toJson(Map.of("id", command.id(), "op", operation, "args", arguments))); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        try
        {
            return command.answer().get(millis, TimeUnit.MILLISECONDS);
        }
        catch (ExecutionException e)
        {
            throw new IllegalStateException(e.getCause().getMessage(), e.getCause());
        }
    }

    @FunctionalInterface
    private interface Handler
    {
        void handle(HttpExchange exchange) throws IOException, InterruptedException;
    }

    private void answer(HttpExchange exchange, Handler handler) throws IOException
    {
        try (exchange)
        {
            String given = exchange.getRequestHeaders().getFirst("Authorization"); //$NON-NLS-1$
            if (given == null || !MessageDigest.isEqual(given.getBytes(StandardCharsets.UTF_8),
                ("Bearer " + token).getBytes(StandardCharsets.UTF_8))) //$NON-NLS-1$
            {
                exchange.sendResponseHeaders(401, -1);
                return;
            }
            handler.handle(exchange);
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
    }

    private void next(HttpExchange exchange) throws IOException, InterruptedException
    {
        firstPoll.complete(null);
        String command = commands.poll(POLL_SECONDS, TimeUnit.SECONDS);
        if (command == null)
        {
            exchange.sendResponseHeaders(204, -1);
            return;
        }
        byte[] body = command.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8"); //$NON-NLS-1$ //$NON-NLS-2$
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
    }

    private void result(HttpExchange exchange) throws IOException
    {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(204, -1);
        Pending last = pending;
        try
        {
            JsonObject answer = JsonParser.parseString(body).getAsJsonObject();
            if (last != null && answer.get("id").getAsInt() == last.id()) { last.answer().complete(answer); } //$NON-NLS-1$
        }
        catch (RuntimeException e)
        {
            if (last != null)
            {
                last.answer().completeExceptionally(new IOException("The test manager sent an unreadable answer.", e)); //$NON-NLS-1$
            }
        }
    }

    @Override
    public void close()
    {
        server.stop(0);
        workers.shutdownNow();
    }
}
