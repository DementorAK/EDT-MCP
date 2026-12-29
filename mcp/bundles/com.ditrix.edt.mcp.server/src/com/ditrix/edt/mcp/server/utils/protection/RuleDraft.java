// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Rule;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.FieldFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.ObjectFacts;

/**
 * Draws a first version of the rules from the catalogs the user has marked as people and companies. What belongs to them
 * is told by the types of the fields only and never by a name: configurations are written in many languages.
 *
 * <p>Every text gets a rule in a marked catalog, in a catalog subordinate to it and in an information register kept by a
 * reference to it. Other texts next to such a reference are only listed: most of them are not about the person.
 */
public final class RuleDraft
{
    /**
     * The proposal.
     *
     * @param rules the proposed rules
     * @param related text fields next to a reference to a person or company that got no rule, as {@code object.key}
     */
    public record Result(AnonymizationRules rules, Set<String> related)
    {
    }

    private static final String CATALOG = "Catalog"; //$NON-NLS-1$
    private static final String REGISTER = "Register"; //$NON-NLS-1$
    private static final int DIGITS = 5;

    /** The types of the references to the marked catalogs. */
    private final Set<String> references = new HashSet<>();
    private final Map<String, Map<String, Rule>> rules = new TreeMap<>();
    private final Set<String> related = new TreeSet<>();

    /** @param subjects the full names of the catalogs that hold people and companies */
    public RuleDraft(Collection<String> subjects)
    {
        subjects.forEach(fqn -> references.add(MetadataFacts.CATALOG_REFERENCE + fqn.substring(fqn.indexOf('.') + 1)));
    }

    /** @return the rules proposed for the configuration */
    public static Result of(MetadataFacts facts, Collection<String> subjects)
    {
        RuleDraft draft = new RuleDraft(subjects);
        facts.objects().forEach(draft::propose);
        return new Result(new AnonymizationRules(draft.rules, Set.copyOf(subjects)), draft.related);
    }

    private void propose(ObjectFacts object)
    {
        List<FieldFacts> texts = object.fields().stream().filter(FieldFacts::text).toList();
        if (belongs(object))
        {
            if (object.descriptionLength() > 0)
            {
                put(object, AnonymizationRules.DESCRIPTION, rule(object.title(), object.descriptionLength(), true, null));
            }
            texts.forEach(field -> propose(object, field));
            return;
        }
        boolean keptBySubject = object.independent() && object.fields().stream()
            .anyMatch(field -> MetadataFacts.DIMENSION.equals(field.role()) && isSubject(field));
        // A new text in the key needs the number of the person: with a number of its own the record would lose its place.
        boolean keyed = numberOf(object, null) == null
            && texts.stream().anyMatch(field -> MetadataFacts.DIMENSION.equals(field.role()));
        for (FieldFacts field : texts)
        {
            if (keptBySubject && !keyed)
            {
                propose(object, field);
            }
            else if (object.fields().stream()
                .anyMatch(other -> Objects.equals(other.section(), field.section()) && mentionsSubject(other)))
            {
                related.add(object.fqn() + '.' + field.key());
            }
        }
    }

    private void propose(ObjectFacts object, FieldFacts field)
    {
        put(object, field.key(), rule(field.title(), field.length(),
            field.types().size() == 1 && !MetadataFacts.DIMENSION.equals(field.role()), numberOf(object, field)));
    }

    private void put(ObjectFacts object, String key, Rule rule)
    {
        rules.computeIfAbsent(object.fqn(), fqn -> new TreeMap<>()).put(key, rule);
    }

    /**
     * A text without a limit can hold anything, and a very short one has no room for a number, so they are cleared. A key
     * stays filled, and so does a field that can hold a reference instead of a text: clearing would remove that too.
     */
    private static Rule rule(String title, int length, boolean clearable, String numberOf)
    {
        return clearable && length < DIGITS ? Rule.of(Action.CLEAR)
            : new Rule(Action.TEMPLATE, template(title, length), numberOf);
    }

    /** @return the default template for a field with this title, or for the description of an object with it */
    public static String template(String title, int length)
    {
        int room = length == 0 ? title.length() : length - DIGITS - 1;
        return room <= 0 ? digits(length) : title.substring(0, Math.min(room, title.length())).strip() + ' ' + digits(DIGITS);
    }

    private static String digits(int count)
    {
        return String.valueOf(AnonymizationRules.DIGIT).repeat(Math.min(count, DIGITS));
    }

    /**
     * Whose number a field takes, so that a person keeps one number everywhere; {@code field} is null for the description
     * or for the object as a whole. Two references leave it open whom the text is about, so then there is none.
     */
    public String numberOf(ObjectFacts object, FieldFacts field)
    {
        if (object == null || belongs(object))
        {
            return null;
        }
        String section = field == null ? null : field.section();
        boolean register = object.kind().endsWith(REGISTER);
        List<String> keys = object.fields().stream()
            .filter(other -> Objects.equals(section, other.section()) && isSubject(other)
                && (!register || MetadataFacts.DIMENSION.equals(other.role())))
            .map(FieldFacts::key).toList();
        return keys.size() == 1 ? keys.get(0) : null;
    }

    /** Whether the object is a marked catalog or is subordinate to one. */
    private boolean belongs(ObjectFacts object)
    {
        return CATALOG.equals(object.kind()) && (references.contains(MetadataFacts.CATALOG_REFERENCE + object.name())
            || object.owners().stream().anyMatch(references::contains));
    }

    private boolean isSubject(FieldFacts field)
    {
        return !field.types().isEmpty() && references.containsAll(field.types());
    }

    private boolean mentionsSubject(FieldFacts field)
    {
        return field.types().stream().anyMatch(references::contains);
    }
}
