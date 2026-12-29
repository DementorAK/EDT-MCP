// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import org.eclipse.jface.preference.IPreferenceStore;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.host.PluginContext;
import com.ditrix.edt.mcp.server.host.PluginState;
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
     * The user's decision on one infobase.
     *
     * @param name the name shown in the table
     * @param checked whether the infobase is protected
     * @param anonymizedAt ISO time of the mark, or {@code null} when it is not anonymized
     */
    public record Entry(String name, boolean checked, String anonymizedAt)
    {
        /** @return whether the user marked the infobase as anonymized */
        public boolean anonymized()
        {
            return anonymizedAt != null;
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
                result.put(item.getKey(), new Entry(value.get(KEY_NAME).getAsString(),
                    value.get(KEY_CHECKED).getAsBoolean(), anonymized == null ? null : anonymized.getAsString()));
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
                value.addProperty(KEY_ANONYMIZED_AT, entry.anonymizedAt());
            }
            result.add(address, value);
        });
        return result.toString();
    }
}
