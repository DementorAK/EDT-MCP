// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.jface.preference.IPreferenceStore;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.host.PluginContext;
import com.ditrix.edt.mcp.server.host.PluginState;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/**
 * Which infobases may show their data to an MCP client: the user's choice from the Protection tab of the preferences.
 *
 * <p>With the mode on, an infobase is readable when the user unticked it or marked it as anonymized. An infobase the
 * settings do not know, or one that could not be determined, is closed: a new infobase must not leak before the user
 * has seen it. Only the preference page writes these settings; no tool does.
 */
public record InfobaseProtection(boolean enabled, Map<String, Entry> entries)
{
    /** The mode as a whole; off until the user turns it on. */
    public static final String PREF_ENABLED = "mcpInfobaseProtection"; //$NON-NLS-1$

    /** The infobases the user has decided on, as a JSON object keyed by {@link InfobaseAddress}. */
    public static final String PREF_INFOBASES = "mcpProtectedInfobases"; //$NON-NLS-1$

    private static final String KEY_NAME = "name"; //$NON-NLS-1$
    private static final String KEY_CHECKED = "protected"; //$NON-NLS-1$
    private static final String KEY_ANONYMIZED_AT = "anonymizedAt"; //$NON-NLS-1$
    private static final String KEY_CONTROL = "control"; //$NON-NLS-1$
    private static final String KEY_LOG_START = "logStart"; //$NON-NLS-1$
    private static final String KEY_REPLACED = "replaced"; //$NON-NLS-1$

    /** What an MCP client may read of one infobase. */
    public enum Access
    {
        /** The mode is off, or the user excluded this infobase from it. */
        OPEN("open"), //$NON-NLS-1$
        /** Protected, and the user marked it as anonymized. */
        ANONYMIZED("anonymized"), //$NON-NLS-1$
        /** Protected and not anonymized: its data stays closed. */
        BLOCKED("blocked"); //$NON-NLS-1$

        private final String token;

        Access(String token)
        {
            this.token = token;
        }

        /** @return the value an MCP client sees */
        public String token()
        {
            return token;
        }
    }

    /**
     * A reference whose field got a new text: an infobase that shows another text there is not the anonymized one.
     *
     * @param object the full name of the object
     * @param ref the unique identifier of the reference
     * @param field the field
     * @param value its text after the anonymization
     */
    public record Control(String object, String ref, String field, String value)
    {
        /** @return the control as the data processor writes it */
        public JsonObject toJson()
        {
            JsonObject json = new JsonObject();
            json.addProperty("object", object); //$NON-NLS-1$
            json.addProperty("ref", ref); //$NON-NLS-1$
            json.addProperty("field", field); //$NON-NLS-1$
            json.addProperty("value", value); //$NON-NLS-1$
            return json;
        }

        /** @return the controls of an array, or none when there is no array */
        public static List<Control> read(JsonElement array)
        {
            List<Control> result = new ArrayList<>();
            if (array != null)
            {
                for (JsonElement item : array.getAsJsonArray())
                {
                    JsonObject json = item.getAsJsonObject();
                    result.add(new Control(json.get("object").getAsString(), json.get("ref").getAsString(), //$NON-NLS-1$ //$NON-NLS-2$
                        json.get("field").getAsString(), json.get("value").getAsString())); //$NON-NLS-1$ //$NON-NLS-2$
                }
            }
            return result;
        }
    }

    /**
     * The user's decision on one infobase.
     *
     * @param name the name shown in the table
     * @param checked whether the infobase is protected
     * @param mark the mark, or {@code null} when it is not anonymized
     * @param replaced whether it had a mark and lost it, because other data was found in it
     */
    public record Entry(String name, boolean checked, Mark mark, boolean replaced)
    {
        /** An infobase that has not lost its mark. */
        public Entry(String name, boolean checked, Mark mark)
        {
            this(name, checked, mark, false);
        }

        /** @return whether the infobase is marked as anonymized */
        public boolean anonymized()
        {
            return mark != null;
        }
    }

    /**
     * The mark of an anonymized infobase, with what shows later that it is still the same one.
     *
     * @param time ISO time of the mark
     * @param control one reference of each type AIDA MCP has anonymized; none when the user set the mark by hand
     * @param logStart time of the oldest record in the event log then, as {@code YYYYMMDDhhmmss}, or {@code null} when it
     *     cannot be read, as for an infobase on a server
     */
    public record Mark(String time, List<Control> control, Long logStart)
    {
        public Mark
        {
            control = List.copyOf(control);
        }
    }

    public InfobaseProtection
    {
        entries = Collections.unmodifiableMap(new TreeMap<>(entries));
    }

    /** @return the current settings; the mode is off when there is no preference store */
    public static InfobaseProtection current()
    {
        PluginContext context = PluginState.current();
        IPreferenceStore store = context == null ? null : context.getPreferenceStore();
        return store == null ? new InfobaseProtection(false, Map.of())
            : new InfobaseProtection(store.getBoolean(PREF_ENABLED), parse(store.getString(PREF_INFOBASES)));
    }

    /**
     * Marks an infobase as anonymized at once: its data has changed already, whatever the user does with the page.
     */
    public static synchronized void saveMark(IPreferenceStore store, String address, Entry entry)
    {
        Map<String, Entry> entries = new TreeMap<>(parse(store.getString(PREF_INFOBASES)));
        entries.put(address, entry);
        new InfobaseProtection(store.getBoolean(PREF_ENABLED), entries).save(store);
    }

    /** Takes the mark away because the infobase has other data now, unless the user has changed it meanwhile. */
    static synchronized void saveReplaced(IPreferenceStore store, String address, Mark mark)
    {
        Map<String, Entry> entries = new TreeMap<>(parse(store.getString(PREF_INFOBASES)));
        Entry entry = entries.get(address);
        if (entry != null && mark.equals(entry.mark()))
        {
            entries.put(address, new Entry(entry.name(), entry.checked(), null, true));
            new InfobaseProtection(store.getBoolean(PREF_ENABLED), entries).save(store);
        }
    }

    /** Writes the settings; called by the preference page only. */
    public void save(IPreferenceStore store)
    {
        store.setValue(PREF_INFOBASES, toJson());
        store.setValue(PREF_ENABLED, enabled);
    }

    /**
     * @param address the infobase's {@link InfobaseAddress}, or {@code null} when it could not be determined
     * @return what may be read of it
     */
    public Access accessTo(String address)
    {
        if (!enabled)
        {
            return Access.OPEN;
        }
        Entry entry = address == null ? null : entries.get(address);
        if (entry == null)
        {
            return Access.BLOCKED;
        }
        if (!entry.checked())
        {
            return Access.OPEN;
        }
        return entry.anonymized() ? Access.ANONYMIZED : Access.BLOCKED;
    }

    /** Unreadable settings give no entries, so with the mode on every infobase stays closed. */
    static Map<String, Entry> parse(String json)
    {
        Map<String, Entry> result = new TreeMap<>();
        if (json == null || json.isBlank())
        {
            return result;
        }
        try
        {
            for (Map.Entry<String, JsonElement> item : JsonParser.parseString(json).getAsJsonObject().entrySet())
            {
                JsonObject value = item.getValue().getAsJsonObject();
                JsonElement anonymized = value.get(KEY_ANONYMIZED_AT);
                JsonElement logStart = value.get(KEY_LOG_START);
                result.put(item.getKey(), new Entry(value.get(KEY_NAME).getAsString(),
                    value.get(KEY_CHECKED).getAsBoolean(), anonymized == null ? null : new Mark(anonymized.getAsString(),
                        Control.read(value.get(KEY_CONTROL)), logStart == null ? null : logStart.getAsLong()),
                    value.has(KEY_REPLACED)));
            }
            return result;
        }
        catch (RuntimeException e)
        {
            Log.warning("The infobase protection settings are unreadable, so protected mode closes every infobase: " //$NON-NLS-1$
                + e.getMessage());
            return new TreeMap<>();
        }
    }

    String toJson()
    {
        JsonObject result = new JsonObject();
        entries.forEach((address, entry) -> {
            JsonObject value = new JsonObject();
            value.addProperty(KEY_NAME, entry.name());
            value.addProperty(KEY_CHECKED, entry.checked());
            if (entry.anonymized())
            {
                value.addProperty(KEY_ANONYMIZED_AT, entry.mark().time());
                if (!entry.mark().control().isEmpty())
                {
                    JsonArray control = new JsonArray();
                    entry.mark().control().forEach(item -> control.add(item.toJson()));
                    value.add(KEY_CONTROL, control);
                }
                if (entry.mark().logStart() != null)
                {
                    value.addProperty(KEY_LOG_START, entry.mark().logStart());
                }
            }
            if (entry.replaced())
            {
                value.addProperty(KEY_REPLACED, true);
            }
            result.add(address, value);
        });
        return result.toString();
    }
}
