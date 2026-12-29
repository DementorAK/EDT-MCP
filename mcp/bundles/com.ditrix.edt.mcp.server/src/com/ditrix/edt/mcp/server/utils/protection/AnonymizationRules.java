// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.ditrix.edt.mcp.server.host.PluginState;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * How the infobases of one configuration are anonymized: what happens to each field the user decided on.
 *
 * <p>The rules belong to the configuration project, so its infobases share them. They are kept in the workspace, not in
 * the project, and only the preference page writes them.
 *
 * @param objects the rules by the full name of the object and the key of the field
 * @param subjects the full names of the catalogs that hold people and companies: only the user knows them
 */
public record AnonymizationRules(Map<String, Map<String, Rule>> objects, Set<String> subjects)
{
    /** The key of the standard description of a catalog. */
    public static final String DESCRIPTION = "Description"; //$NON-NLS-1$

    /** The key of the rule that covers the records of a register as a whole. */
    public static final String RECORDS = "*"; //$NON-NLS-1$

    /** The template character that stands for one digit of the number. */
    public static final char DIGIT = '#';

    private static final int VERSION = 1;
    private static final String KEY_VERSION = "version"; //$NON-NLS-1$
    private static final String KEY_OBJECTS = "objects"; //$NON-NLS-1$
    private static final String KEY_SUBJECTS = "subjects"; //$NON-NLS-1$
    private static final String KEY_ACTION = "action"; //$NON-NLS-1$
    private static final String KEY_TEMPLATE = "template"; //$NON-NLS-1$
    private static final String KEY_OWNER = "numberOf"; //$NON-NLS-1$

    /** What happens to a field. */
    public enum Action
    {
        /** The value stays; the user has looked at the field. */
        KEEP,
        /** The value becomes a text with a number. */
        TEMPLATE,
        /** The value becomes empty. */
        CLEAR,
        /** All records of the register are deleted. */
        DELETE;

        /** @return the word for the action in the saved rules and in the job of the data processor */
        public String token()
        {
            return name().toLowerCase(Locale.ROOT);
        }

        static Action of(String token)
        {
            return valueOf(token.toUpperCase(Locale.ROOT));
        }
    }

    /**
     * The rule for one field.
     *
     * @param template the new text, each {@link #DIGIT} being a digit of the number; {@code null} for other actions
     * @param numberOf the field whose object gives the number, or {@code null} for the number of the record itself
     */
    public record Rule(Action action, String template, String numberOf)
    {
        /** A rule without a template. */
        public static Rule of(Action action)
        {
            return new Rule(action, null, null);
        }
    }

    public AnonymizationRules
    {
        Map<String, Map<String, Rule>> copy = new TreeMap<>();
        objects.forEach((fqn, rules) -> {
            if (!rules.isEmpty())
            {
                copy.put(fqn, Collections.unmodifiableMap(new TreeMap<>(rules)));
            }
        });
        objects = Collections.unmodifiableMap(copy);
        subjects = Collections.unmodifiableSet(new TreeSet<>(subjects));
    }

    /**
     * @return the fields that show later whether an infobase is still the anonymized one: those with a new text outside
     *     tabular sections, by the object with references; the description comes first
     */
    public Map<String, List<String>> controlFields()
    {
        Map<String, List<String>> result = new TreeMap<>();
        objects.forEach((fqn, rules) -> {
            if (fqn.startsWith("Constant.") || fqn.contains("Register.")) //$NON-NLS-1$ //$NON-NLS-2$
            {
                return;
            }
            List<String> keys = new ArrayList<>();
            rules.forEach((key, rule) -> {
                if (rule.action() == Action.TEMPLATE && key.indexOf('.') < 0)
                {
                    keys.add(DESCRIPTION.equals(key) ? 0 : keys.size(), key);
                }
            });
            if (!keys.isEmpty())
            {
                result.put(fqn, keys);
            }
        });
        return result;
    }

    /** @return the rule, or {@code null} when nothing is decided for the field */
    public Rule rule(String fqn, String key)
    {
        return objects.getOrDefault(fqn, Map.of()).get(key);
    }

    /**
     * @param project the configuration project
     * @return its saved rules, or {@code null} when none were saved
     * @throws IOException when the file cannot be read or is damaged
     */
    public static AnonymizationRules load(String project) throws IOException
    {
        return load(directory(), project);
    }

    /** Saves the rules; called by the preference page only. */
    public void save(String project) throws IOException
    {
        save(directory(), project);
    }

    static AnonymizationRules load(Path directory, String project) throws IOException
    {
        Path file = file(directory, project);
        if (!Files.exists(file))
        {
            return null;
        }
        try
        {
            return fromJson(Files.readString(file, StandardCharsets.UTF_8));
        }
        catch (RuntimeException e)
        {
            throw new IOException(file + ": " + e.getMessage(), e); //$NON-NLS-1$
        }
    }

    void save(Path directory, String project) throws IOException
    {
        Files.createDirectories(directory);
        Path file = file(directory, project);
        Path next = file.resolveSibling(file.getFileName() + ".new"); //$NON-NLS-1$
        Files.writeString(next, toJson(), StandardCharsets.UTF_8);
        Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private static Path directory()
    {
        return PluginState.current().getStateLocation().toFile().toPath().resolve("anonymization"); //$NON-NLS-1$
    }

    private static Path file(Path directory, String project)
    {
        return directory.resolve(project + ".json"); //$NON-NLS-1$
    }

    static AnonymizationRules fromJson(String json)
    {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        if (root.get(KEY_VERSION).getAsInt() != VERSION)
        {
            throw new IllegalArgumentException("unknown version " + root.get(KEY_VERSION)); //$NON-NLS-1$
        }
        Map<String, Map<String, Rule>> objects = new TreeMap<>();
        for (Map.Entry<String, JsonElement> object : root.getAsJsonObject(KEY_OBJECTS).entrySet())
        {
            Map<String, Rule> rules = new TreeMap<>();
            for (Map.Entry<String, JsonElement> field : object.getValue().getAsJsonObject().entrySet())
            {
                JsonObject value = field.getValue().getAsJsonObject();
                rules.put(field.getKey(), new Rule(Action.of(value.get(KEY_ACTION).getAsString()),
                    text(value, KEY_TEMPLATE), text(value, KEY_OWNER)));
            }
            objects.put(object.getKey(), rules);
        }
        Set<String> subjects = new TreeSet<>();
        if (root.has(KEY_SUBJECTS))
        {
            root.getAsJsonArray(KEY_SUBJECTS).forEach(item -> subjects.add(item.getAsString()));
        }
        return new AnonymizationRules(objects, subjects);
    }

    private static String text(JsonObject value, String key)
    {
        JsonElement element = value.get(key);
        return element == null ? null : element.getAsString();
    }

    String toJson()
    {
        JsonObject all = new JsonObject();
        objects.forEach((fqn, rules) -> {
            JsonObject object = new JsonObject();
            rules.forEach((key, rule) -> {
                JsonObject value = new JsonObject();
                value.addProperty(KEY_ACTION, rule.action().token());
                if (rule.template() != null)
                {
                    value.addProperty(KEY_TEMPLATE, rule.template());
                }
                if (rule.numberOf() != null)
                {
                    value.addProperty(KEY_OWNER, rule.numberOf());
                }
                object.add(key, value);
            });
            all.add(fqn, object);
        });
        JsonObject root = new JsonObject();
        root.addProperty(KEY_VERSION, VERSION);
        JsonArray marked = new JsonArray();
        subjects.forEach(marked::add);
        root.add(KEY_SUBJECTS, marked);
        root.add(KEY_OBJECTS, all);
        return new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(root);
    }
}
