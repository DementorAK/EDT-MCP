// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.ditrix.edt.mcp.server.utils.protection.ConnectedInfobases;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Access;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Entry;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Mark;

/** The choices on the Protection tab before Apply: the saved ones, completed with the infobases EDT knows now. */
final class ProtectionTabModel
{
    /** One row of the table. */
    record Row(String address, String name, List<String> projects, boolean checked, Mark mark, boolean replaced)
    {
    }

    private final Map<String, Row> rows = new LinkedHashMap<>();
    private final Map<String, Entry> saved;
    private final boolean savedEnabled;
    private boolean enabled;

    ProtectionTabModel(InfobaseProtection saved)
    {
        this.saved = saved.entries();
        savedEnabled = saved.enabled();
        enabled = saved.enabled();
        saved.entries().forEach((address, entry) -> rows.put(address,
            new Row(address, entry.name(), List.of(), entry.checked(), entry.mark(), entry.replaced())));
    }

    /**
     * Adds the infobases that were found. One that is not saved yet is ticked when protection was already on, because it
     * is new; when protection is only being turned on, the user ticks what to protect.
     */
    void add(List<ConnectedInfobases.Infobase> found)
    {
        for (ConnectedInfobases.Infobase infobase : found)
        {
            Row known = rows.get(infobase.address());
            rows.put(infobase.address(), new Row(infobase.address(), infobase.name(), infobase.projects(),
                known == null ? savedEnabled : known.checked(), known == null ? null : known.mark(),
                known != null && known.replaced()));
        }
    }

    /** Connected infobases first; those of closed projects keep their settings below. */
    List<Row> rows()
    {
        List<Row> result = new ArrayList<>(rows.values());
        result.sort((a, b) -> a.projects().isEmpty() != b.projects().isEmpty() ? (a.projects().isEmpty() ? 1 : -1)
            : a.name().compareToIgnoreCase(b.name()));
        return result;
    }

    boolean isEnabled()
    {
        return enabled;
    }

    void setEnabled(boolean value)
    {
        enabled = value;
    }

    void setChecked(String address, boolean checked)
    {
        rows.computeIfPresent(address, (key, row) ->
            new Row(key, row.name(), row.projects(), checked, row.mark(), row.replaced()));
    }

    /** Sets the mark, or takes it away when it is {@code null}. */
    void setMark(String address, Mark mark)
    {
        rows.computeIfPresent(address, (key, row) ->
            new Row(key, row.name(), row.projects(), row.checked(), mark, false));
    }

    /** What the row will mean once protection is on, so that the table reads the same before Apply. */
    static Access access(Row row)
    {
        if (!row.checked())
        {
            return Access.OPEN;
        }
        return row.mark() == null ? Access.BLOCKED : Access.ANONYMIZED;
    }

    /**
     * @param current the settings now: a mark can be lost while the page is open, and an unchanged row must not bring it
     *     back
     */
    InfobaseProtection toProtection(InfobaseProtection current)
    {
        Map<String, Entry> entries = new LinkedHashMap<>();
        rows.forEach((address, row) -> {
            Entry before = saved.get(address);
            Entry now = current.entries().get(address);
            boolean kept = before != null && now != null && Objects.equals(before.mark(), row.mark());
            entries.put(address, new Entry(row.name(), row.checked(), kept ? now.mark() : row.mark(),
                kept ? now.replaced() : row.replaced()));
        });
        return new InfobaseProtection(enabled, entries);
    }
}
