// SPDX-License-Identifier: AGPL-3.0-or-later
package com.ditrix.edt.mcp.server.utils.clientui;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import com.ditrix.edt.mcp.server.utils.clientwindow.IsolatedClientLauncher.OwnedClient;
import com.ditrix.edt.mcp.server.utils.clientwindow.WindowController;

/** Speaks the protocol of testmanager/Ext/ManagedApplicationModule.bsl from a thread instead of a 1C process. */
final class FakeManager implements OwnedClient
{
    final List<JsonObject> commands = new CopyOnWriteArrayList<>();
    private final Function<JsonObject, String> answers;
    private final Thread thread;
    private volatile boolean alive = true;

    /** @param answers the answer without its id, or null to stop answering */
    FakeManager(List<String> commandLine, Function<JsonObject, String> answers) throws Exception
    {
        this.answers = answers;
        String last = commandLine.get(commandLine.size() - 1);
        List<String> parameters = Files.readAllLines(Path.of(last.substring("/C".length())));
        thread = new Thread(() -> work("http://127.0.0.1:" + parameters.get(0), parameters.get(1)), "fake test manager");
        thread.setDaemon(true);
        thread.start();
    }

    private void work(String url, String token)
    {
        HttpClient http = HttpClient.newHttpClient();
        try
        {
            while (alive)
            {
                HttpResponse<String> next = http.send(request(url + "/next", token).build(), HttpResponse.BodyHandlers.ofString());
                if (next.statusCode() != 200) { continue; }
                JsonObject command = JsonParser.parseString(next.body()).getAsJsonObject();
                commands.add(command);
                boolean stop = "stop".equals(command.get("op").getAsString());
                String answer = stop ? "{\"ok\":true,\"result\":{}}" : answers.apply(command);
                if (answer == null) { return; }
                JsonObject result = JsonParser.parseString(answer).getAsJsonObject();
                result.add("id", command.get("id"));
                http.send(request(url + "/result", token).POST(HttpRequest.BodyPublishers.ofString(result.toString())).build(),
                    HttpResponse.BodyHandlers.discarding());
                if (stop) { alive = false; }
            }
        }
        catch (Exception e)
        {
            alive = false;
        }
    }

    static HttpRequest.Builder request(String url, String token)
    {
        return HttpRequest.newBuilder(URI.create(url)).header("Authorization", "Bearer " + token);
    }

    List<String> operations()
    {
        return commands.stream().map(command -> command.get("op").getAsString()).toList();
    }

    @Override public long pid() { return 0; }
    @Override public boolean alive() { return alive; }
    @Override public int exitCode() { return 0; }
    @Override public List<WindowController.Window> windows() { return List.of(); }

    @Override public void close()
    {
        alive = false;
        thread.interrupt();
    }
}
