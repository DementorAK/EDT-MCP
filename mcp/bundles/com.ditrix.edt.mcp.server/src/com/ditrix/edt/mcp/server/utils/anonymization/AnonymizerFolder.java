// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.anonymization;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Control;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * The folder through which the plugin and the data processor in the 1C client talk: the job, the progress, the request
 * to stop and the result. The processor reads and writes the files on the client, so a server infobase works too.
 */
final class AnonymizerFolder implements AutoCloseable
{
    private static final String JOB = "job.json"; //$NON-NLS-1$
    private static final String PROGRESS = "progress.json"; //$NON-NLS-1$
    private static final String RESULT = "result.json"; //$NON-NLS-1$
    private static final String STOP = "stop"; //$NON-NLS-1$
    private static final long POLL_MILLIS = 300;

    /** How long a client that has written its result, or was asked to stop at an open window, may take to end. */
    private static final long END_MILLIS = 20_000;

    /** The client that carries out the job. */
    interface Client
    {
        boolean alive();

        void kill();
    }

    /** How far the client is. */
    record Progress(int done, int total, String object)
    {
    }

    /** How the job ended. */
    enum State
    {
        DONE, STOPPED, FAILED, CHECKED, COLLECTED
    }

    /**
     * What the job did.
     *
     * @param changed how many objects and records were changed
     * @param merged how many register records became equal and were joined
     * @param missing the rules without a field in the infobase
     * @param control one reference of each changed type
     * @param error what went wrong, {@code null} when nothing did; empty when the client ended without a word. After a
     *     check it is the full name of the first object that differs, or empty
     */
    record Result(State state, int changed, int merged, List<String> missing, List<Control> control, String error)
    {
        static Result of(State state, String error)
        {
            return new Result(state, 0, 0, List.of(), List.of(), error);
        }
    }

    private final Path directory;
    private final long endMillis;

    AnonymizerFolder(Path parent) throws IOException
    {
        this(parent, END_MILLIS);
    }

    AnonymizerFolder(Path parent, long endMillis) throws IOException
    {
        Files.createDirectories(parent);
        directory = Files.createTempDirectory(parent, "run-"); //$NON-NLS-1$
        this.endMillis = endMillis;
    }

    Path directory()
    {
        return directory;
    }

    /** Writes the job: only the rules that change something. */
    void write(AnonymizationRules rules, boolean clearExchange) throws IOException
    {
        JsonArray objects = new JsonArray();
        rules.objects().forEach((fqn, fields) -> {
            JsonArray items = new JsonArray();
            fields.forEach((key, rule) -> {
                if (rule.action() == Action.KEEP)
                {
                    return;
                }
                JsonObject item = new JsonObject();
                item.addProperty("key", key); //$NON-NLS-1$
                item.addProperty("action", rule.action().token()); //$NON-NLS-1$
                if (rule.template() != null)
                {
                    item.addProperty("template", rule.template()); //$NON-NLS-1$
                }
                if (rule.numberOf() != null)
                {
                    item.addProperty("numberOf", rule.numberOf()); //$NON-NLS-1$
                }
                items.add(item);
            });
            if (!items.isEmpty())
            {
                JsonObject object = new JsonObject();
                object.addProperty("name", fqn); //$NON-NLS-1$
                object.add("rules", items); //$NON-NLS-1$
                objects.add(object);
            }
        });
        JsonObject job = new JsonObject();
        job.addProperty("clearExchange", clearExchange); //$NON-NLS-1$
        job.add("objects", objects); //$NON-NLS-1$
        write(job);
    }

    /** Writes the job that only compares the control references. */
    void write(List<Control> control) throws IOException
    {
        JsonArray items = new JsonArray();
        control.forEach(item -> items.add(item.toJson()));
        JsonObject job = new JsonObject();
        job.add("control", items); //$NON-NLS-1$
        write(job);
    }

    /** Writes the job that only takes one reference of each object that has a rule with a text. */
    void writeCollect(AnonymizationRules rules) throws IOException
    {
        JsonArray objects = new JsonArray();
        rules.controlFields().forEach((fqn, keys) -> {
            JsonArray fields = new JsonArray();
            keys.forEach(fields::add);
            JsonObject object = new JsonObject();
            object.addProperty("object", fqn); //$NON-NLS-1$
            object.add("fields", fields); //$NON-NLS-1$
            objects.add(object);
        });
        JsonObject job = new JsonObject();
        job.add("collect", objects); //$NON-NLS-1$
        write(job);
    }

    private void write(JsonObject job) throws IOException
    {
        Files.writeString(directory.resolve(JOB), job.toString(), StandardCharsets.UTF_8);
    }

    /**
     * Waits for the client. It has no time limit: a large infobase takes long, and the first start waits for the user's
     * answer to the security warning of 1C. The user can stop it.
     */
    Result await(Client client, Consumer<Progress> progress, BooleanSupplier stop) throws IOException, InterruptedException
    {
        long endBy = 0;
        Progress last = null;
        try
        {
            while (client.alive())
            {
                Thread.sleep(POLL_MILLIS);
                Progress now = progress();
                if (now != null && !now.equals(last))
                {
                    last = now;
                    progress.accept(now);
                }
                boolean finished = Files.exists(directory.resolve(RESULT));
                if (stop.getAsBoolean() && !Files.exists(directory.resolve(STOP)))
                {
                    Files.createFile(directory.resolve(STOP));
                }
                // A client that has not begun waits for the user at a window, so it cannot see the request to stop.
                boolean ending = finished || last == null && stop.getAsBoolean();
                if (!ending)
                {
                    endBy = 0;
                }
                else if (endBy == 0)
                {
                    endBy = System.nanoTime() + endMillis * 1_000_000;
                }
                else if (System.nanoTime() - endBy > 0)
                {
                    client.kill();
                    break;
                }
            }
        }
        finally
        {
            if (client.alive())
            {
                client.kill();
            }
        }
        JsonObject result = read(RESULT);
        return result == null ? Result.of(stop.getAsBoolean() ? State.STOPPED : State.FAILED, "") : result(result); //$NON-NLS-1$
    }

    private Progress progress()
    {
        JsonObject json = read(PROGRESS);
        return json == null ? null : new Progress(json.get("done").getAsInt(), json.get("total").getAsInt(), //$NON-NLS-1$ //$NON-NLS-2$
            json.get("object").getAsString()); //$NON-NLS-1$
    }

    static Result result(JsonObject json)
    {
        State state = State.valueOf(json.get("state").getAsString().toUpperCase(Locale.ROOT)); //$NON-NLS-1$
        if (state == State.FAILED)
        {
            return Result.of(state, json.get("error").getAsString()); //$NON-NLS-1$
        }
        if (state == State.CHECKED)
        {
            return Result.of(state, json.get("differs").getAsString()); //$NON-NLS-1$
        }
        if (state == State.COLLECTED)
        {
            return new Result(state, 0, 0, List.of(), Control.read(json.get("control")), null); //$NON-NLS-1$
        }
        List<String> missing = new ArrayList<>();
        for (JsonElement item : json.getAsJsonArray("missing")) //$NON-NLS-1$
        {
            missing.add(item.getAsString());
        }
        return new Result(state, json.get("changed").getAsInt(), json.get("merged").getAsInt(), missing, //$NON-NLS-1$ //$NON-NLS-2$
            Control.read(json.get("control")), null); //$NON-NLS-1$
    }

    /** @return the file, or {@code null} when it is not there or not written to its end yet */
    private JsonObject read(String name)
    {
        Path file = directory.resolve(name);
        try
        {
            if (!Files.exists(file))
            {
                return null;
            }
            String text = Files.readString(file, StandardCharsets.UTF_8);
            return JsonParser.parseString(text.startsWith("\uFEFF") ? text.substring(1) : text).getAsJsonObject(); //$NON-NLS-1$
        }
        catch (IOException | RuntimeException e)
        {
            return null;
        }
    }

    @Override
    public void close()
    {
        for (String name : List.of(JOB, PROGRESS, RESULT, STOP, "")) //$NON-NLS-1$
        {
            try
            {
                Files.deleteIfExists(directory.resolve(name));
            }
            catch (IOException e)
            {
                Log.warning("Could not delete a file of the anonymization: " + e.getMessage()); //$NON-NLS-1$
            }
        }
    }
}
