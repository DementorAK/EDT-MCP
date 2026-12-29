// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Rule;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.FieldFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.ObjectFacts;
import com.ditrix.edt.mcp.server.utils.protection.RuleDraft;

/** The rules of one configuration while the user edits them. */
final class RulesDialogModel
{
    /** Which fields the table shows. */
    enum View
    {
        /** Fields with a rule. */
        RULES,
        /** Fields without a rule next to a reference to a person or company. */
        RELATED,
        /** Every field that can hold text. */
        ALL
    }

    /** An object with the fields to show. */
    record ObjectRow(String fqn, List<FieldRow> fields)
    {
    }

    /**
     * A field.
     *
     * @param length the greatest length of its text, 0 when it is not limited
     * @param missing whether the rule is about a field the configuration does not have
     */
    record FieldRow(String fqn, String key, int length, boolean missing)
    {
    }

    /**
     * A catalog that can be marked as holding people or companies.
     *
     * @param uses how many objects refer to it
     */
    record CatalogRow(String fqn, String title, int uses)
    {
    }

    /** Why a rule cannot be set. */
    enum Problem
    {
        NONE, NO_DIGITS, TOO_LONG, NOT_A_REGISTER
    }

    private final Map<String, Map<String, Rule>> rules = new TreeMap<>();
    private final Map<String, ObjectFacts> objects = new TreeMap<>();
    private final Map<String, FieldFacts> fields = new HashMap<>();
    private final Set<String> subjects = new TreeSet<>();
    private final boolean saved;
    private MetadataFacts facts;
    private RuleDraft numbers;
    private RuleDraft.Result draft;
    private boolean changed;

    /** @param saved the saved rules, or {@code null} when the draft is to be the first version */
    RulesDialogModel(AnonymizationRules saved)
    {
        this.saved = saved != null;
        if (saved != null)
        {
            subjects.addAll(saved.subjects());
            saved.objects().forEach((fqn, object) -> rules.put(fqn, new TreeMap<>(object)));
        }
    }

    /** Takes the metadata; the first time the whole draft becomes the rules. */
    void setFacts(MetadataFacts facts)
    {
        objects.clear();
        fields.clear();
        for (ObjectFacts object : facts.objects())
        {
            objects.put(object.fqn(), object);
            object.fields().forEach(field -> fields.put(id(object.fqn(), field.key()), field));
        }
        this.facts = facts;
        numbers = new RuleDraft(subjects);
        draft = RuleDraft.of(facts, subjects);
        if (!saved)
        {
            addProposals();
        }
    }

    /** @return the catalogs, those most objects refer to first: people and companies are among them */
    List<CatalogRow> catalogs()
    {
        Map<String, Integer> uses = new HashMap<>();
        for (ObjectFacts object : facts.objects())
        {
            Set<String> types = new TreeSet<>(object.owners());
            object.fields().forEach(field -> types.addAll(field.types()));
            types.forEach(type -> uses.merge(type, 1, Integer::sum));
        }
        return facts.objects().stream().filter(object -> "Catalog".equals(object.kind())) //$NON-NLS-1$
            .map(object -> new CatalogRow(object.fqn(), object.title(),
                uses.getOrDefault(MetadataFacts.CATALOG_REFERENCE + object.name(), 0)))
            .sorted(Comparator.comparingInt(CatalogRow::uses).reversed().thenComparing(CatalogRow::fqn)).toList();
    }

    Set<String> subjects()
    {
        return Set.copyOf(subjects);
    }

    /**
     * Draws the draft again for other people and companies. Rules of the user stay, and so do those the new draft has too.
     *
     * @return how many rules were added
     */
    int setSubjects(Set<String> marked)
    {
        if (subjects.equals(marked))
        {
            return 0;
        }
        AnonymizationRules before = draft.rules();
        subjects.clear();
        subjects.addAll(marked);
        numbers = new RuleDraft(subjects);
        draft = RuleDraft.of(facts, subjects);
        before.objects().forEach((fqn, object) -> object.forEach((key, rule) -> {
            if (!rule.equals(draft.rules().rule(fqn, key)) && rules.containsKey(fqn))
            {
                rules.get(fqn).remove(key, rule);
            }
        }));
        changed = true;
        return addProposals();
    }

    boolean isReady()
    {
        return draft != null;
    }

    boolean isChanged()
    {
        return changed;
    }

    /**
     * Adds the proposed rules for fields nobody has decided on; decisions of the user stay.
     *
     * @return how many were added
     */
    int addProposals()
    {
        int added = 0;
        for (Map.Entry<String, Map<String, Rule>> object : draft.rules().objects().entrySet())
        {
            Map<String, Rule> known = rules.computeIfAbsent(object.getKey(), fqn -> new TreeMap<>());
            if (known.containsKey(AnonymizationRules.RECORDS)
                || object.getValue().containsKey(AnonymizationRules.RECORDS) && !known.isEmpty())
            {
                continue;
            }
            for (Map.Entry<String, Rule> field : object.getValue().entrySet())
            {
                if (known.putIfAbsent(field.getKey(), field.getValue()) == null)
                {
                    added++;
                }
            }
        }
        changed |= added > 0;
        return added;
    }

    Rule rule(FieldRow row)
    {
        return rules.getOrDefault(row.fqn(), Map.of()).get(row.key());
    }

    /** @return the objects with their fields that match the view and the filter, by name */
    List<ObjectRow> rows(View view, String filter)
    {
        String text = filter.strip().toLowerCase(Locale.ROOT);
        Set<String> names = new TreeSet<>(rules.keySet());
        names.addAll(objects.keySet());
        List<ObjectRow> result = new ArrayList<>();
        for (String fqn : names)
        {
            boolean objectMatches = fqn.toLowerCase(Locale.ROOT).contains(text);
            List<FieldRow> shown = new ArrayList<>();
            for (String key : keys(fqn, view))
            {
                if (objectMatches || key.toLowerCase(Locale.ROOT).contains(text))
                {
                    shown.add(row(fqn, key));
                }
            }
            if (!shown.isEmpty())
            {
                result.add(new ObjectRow(fqn, shown));
            }
        }
        return result;
    }

    private Set<String> keys(String fqn, View view)
    {
        Map<String, Rule> decided = rules.getOrDefault(fqn, Map.of());
        Set<String> keys = new TreeSet<>();
        if (view != View.RELATED)
        {
            keys.addAll(decided.keySet());
        }
        ObjectFacts object = objects.get(fqn);
        if (view == View.RULES || object == null)
        {
            return keys;
        }
        for (FieldFacts field : object.fields())
        {
            if (view == View.ALL ? field.text() : isOpen(fqn, field.key()))
            {
                keys.add(field.key());
            }
        }
        if (view == View.ALL && object.descriptionLength() > 0)
        {
            keys.add(AnonymizationRules.DESCRIPTION);
        }
        return keys;
    }

    /** Whether the field is next to a person or company and nothing covers it. */
    private boolean isOpen(String fqn, String key)
    {
        Map<String, Rule> decided = rules.getOrDefault(fqn, Map.of());
        return draft.related().contains(id(fqn, key)) && !decided.containsKey(key)
            && !decided.containsKey(AnonymizationRules.RECORDS);
    }

    private FieldRow row(String fqn, String key)
    {
        ObjectFacts object = objects.get(fqn);
        FieldFacts field = fields.get(id(fqn, key));
        if (AnonymizationRules.RECORDS.equals(key))
        {
            return new FieldRow(fqn, key, 0, isReady() && object == null);
        }
        if (AnonymizationRules.DESCRIPTION.equals(key) && object != null && object.descriptionLength() > 0)
        {
            return new FieldRow(fqn, key, object.descriptionLength(), false);
        }
        return new FieldRow(fqn, key, field == null ? 0 : field.length(), isReady() && field == null);
    }

    /**
     * Gives the fields one rule.
     *
     * @param action the action, or {@code null} to take the rule away
     * @param template the text for {@link Action#TEMPLATE}; when blank, each field gets its own default
     * @param numberOf the field that gives the number, empty for the number of the record itself, or {@code null} to
     *     choose it by the types
     * @return what is wrong; then nothing has changed
     */
    Problem set(Collection<FieldRow> rows, Action action, String template, String numberOf)
    {
        boolean own = template == null || template.isBlank();
        if (action == Action.TEMPLATE && !own)
        {
            if (template.indexOf(AnonymizationRules.DIGIT) < 0)
            {
                return Problem.NO_DIGITS;
            }
            if (rows.stream().anyMatch(row -> row.length() > 0 && template.length() > row.length()))
            {
                return Problem.TOO_LONG;
            }
        }
        for (FieldRow row : rows)
        {
            if (AnonymizationRules.RECORDS.equals(row.key()) && action != null && action != Action.KEEP)
            {
                continue;
            }
            put(row.fqn(), row.key(), action == null ? null
                : action == Action.TEMPLATE ? new Rule(action, own ? defaultTemplate(row) : template,
                    numberOf == null ? numberOf(row) : numberOf.isEmpty() ? null : numberOf)
                    : Rule.of(action));
        }
        return Problem.NONE;
    }

    /** Has all records of the registers deleted; that replaces the rules for their fields. */
    Problem deleteRecords(Collection<String> registers)
    {
        if (registers.stream().anyMatch(fqn -> !objects.containsKey(fqn) || !objects.get(fqn).independent()))
        {
            return Problem.NOT_A_REGISTER;
        }
        registers.forEach(fqn -> {
            rules.put(fqn, new TreeMap<>());
            put(fqn, AnonymizationRules.RECORDS, Rule.of(Action.DELETE));
        });
        return Problem.NONE;
    }

    private void put(String fqn, String key, Rule rule)
    {
        Map<String, Rule> object = rules.computeIfAbsent(fqn, name -> new TreeMap<>());
        if (rule == null)
        {
            object.remove(key);
        }
        else
        {
            if (!AnonymizationRules.RECORDS.equals(key))
            {
                object.remove(AnonymizationRules.RECORDS);
            }
            object.put(key, rule);
        }
        changed = true;
    }

    /** @return the fields that can give the number to all these fields; none when they are of different objects */
    List<String> numberFields(Collection<FieldRow> rows)
    {
        Set<String> places = new TreeSet<>();
        for (FieldRow row : rows)
        {
            int point = row.key().indexOf('.');
            places.add(row.fqn() + ' ' + (point < 0 ? "" : row.key().substring(0, point))); //$NON-NLS-1$
        }
        ObjectFacts object = places.size() == 1 ? objects.get(rows.iterator().next().fqn()) : null;
        if (object == null)
        {
            return List.of();
        }
        String place = places.iterator().next();
        String section = place.substring(place.indexOf(' ') + 1);
        return object.fields().stream().filter(field -> (field.section() == null || field.section().equals(section))
            && field.types().stream().anyMatch(type -> type.contains("Ref."))).map(FieldFacts::key).sorted().toList(); //$NON-NLS-1$
    }

    /** The field that gives the number by the types, so that a person keeps one number everywhere. */
    private String numberOf(FieldRow row)
    {
        return numbers.numberOf(objects.get(row.fqn()), fields.get(id(row.fqn(), row.key())));
    }

    private String defaultTemplate(FieldRow row)
    {
        Rule proposed = draft.rules().rule(row.fqn(), row.key());
        if (proposed != null && proposed.action() == Action.TEMPLATE)
        {
            return proposed.template();
        }
        FieldFacts field = fields.get(id(row.fqn(), row.key()));
        ObjectFacts object = objects.get(row.fqn());
        return field != null ? RuleDraft.template(field.title(), field.length())
            : RuleDraft.template(object == null ? row.key() : object.title(), row.length());
    }

    /** @return how many fields have a rule that changes them */
    int ruleCount()
    {
        return (int)rules.values().stream().flatMap(object -> object.values().stream())
            .filter(rule -> rule.action() != Action.KEEP).count();
    }

    /** @return how many objects have such a rule */
    int objectCount()
    {
        return (int)rules.values().stream()
            .filter(object -> object.values().stream().anyMatch(rule -> rule.action() != Action.KEEP)).count();
    }

    /** @return how many fields are next to a person or company and have no rule */
    int relatedCount()
    {
        return rows(View.RELATED, "").stream().mapToInt(object -> object.fields().size()).sum(); //$NON-NLS-1$
    }

    /** @return how many rules are about fields the configuration does not have */
    int missingCount()
    {
        return (int)rows(View.RULES, "").stream().flatMap(object -> object.fields().stream()) //$NON-NLS-1$
            .filter(FieldRow::missing).count();
    }

    AnonymizationRules toRules()
    {
        return new AnonymizationRules(rules, subjects);
    }

    private static String id(String fqn, String key)
    {
        return fqn + '.' + key;
    }
}
