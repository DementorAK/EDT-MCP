// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
 * Proposes rules of anonymization from the names and types in a configuration.
 *
 * <p>It starts from the catalogs of people and companies and follows the references to them, because registers and
 * documents repeat their names and numbers. A name only hints at what a field holds, so this is a draft for the user:
 * fields that look alike but got no rule are listed too.
 */
public final class RuleDraft
{
    /**
     * The proposal.
     *
     * @param rules the proposed rules
     * @param similar fields that may hold personal data and got no rule, as {@code object.key}
     */
    public record Result(AnonymizationRules rules, Set<String> similar)
    {
    }

    private enum Content
    {
        PERSON, NAME, NUMBER, CONTACT, SUMMARY, HASH, SIMILAR, OTHER
    }

    private static final String CATALOG = "Catalog"; //$NON-NLS-1$
    private static final String CONSTANT = "Constant"; //$NON-NLS-1$
    private static final String REFERENCE = "CatalogRef."; //$NON-NLS-1$
    private static final int DIGITS = 5;
    private static final int NUMBER_WIDTH = 12;
    private static final int LONGEST_NUMBER = 20;

    private static final Set<String> PEOPLE = Set.of("физическиелица", "физлица", "individuals", "persons"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final Set<String> PERSON_FIELDS = Set.of("физическоелицо", "физлицо", "individual", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        "person"); //$NON-NLS-1$
    private static final List<String> EMPLOYEES = List.of("сотрудник", "работник", "employee"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    private static final Set<String> SUBJECTS = Set.of("контрагенты", "организации", "партнеры", "сотрудники", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        "клиенты", "покупатели", "поставщики", "кандидаты", "counterparties", "companies", "organizations", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$
        "partners", "employees", "customers", "vendors", "suppliers"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    private static final List<String> SUBJECT_STARTS = List.of("контактныелица", "банковскиесчета", //$NON-NLS-1$ //$NON-NLS-2$
        "договорыконтрагентов", "родственники", "contactpersons", "bankaccounts", "counterpartycontracts"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    private static final List<String> DECLENSIONS = List.of("склонени", "declension"); //$NON-NLS-1$ //$NON-NLS-2$
    private static final List<String> FILES = List.of("присоединенные", "файл", "attached", "file"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final Set<String> USERS = Set.of("пользователи", "внешниепользователи", "users", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        "externalusers"); //$NON-NLS-1$

    private static final Set<String> PUBLIC_CATALOGS = Set.of("налоговыеорганы", "военкоматы", //$NON-NLS-1$ //$NON-NLS-2$
        "медицинскиеорганизации", "чатботы"); //$NON-NLS-1$ //$NON-NLS-2$
    private static final List<String> PUBLIC_CONTENT = List.of("банки", "классификатор", "сервер", "ресурс", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        "курс", "ссылки", "banks", "classifier", "server"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
    private static final Set<String> PERSON_CODES = Set.of("снилс", "страховой", "snils", "ssn"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final List<String> SIGNERS = List.of("руководител", "бухгалтер", "ответственн", "исполнител", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        "подпис", "представител", "кассир", "составител", "head", "accountant", "responsible", "signatory"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$

    private static final Set<String> CODES = Set.of("инн", "кпп", "снилс", "бин", "иин", "еин", "син", "огрн", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$
        "огрнип", "окпо", "inn", "kpp", "snils", "tin", "itn", "ssn", "iban"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$
    private static final List<String> SURNAMES = List.of("фамили", "отчеств", "surname", "patronymic"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final List<String> SURNAME_PHRASES = List.of("lastname", "middlename"); //$NON-NLS-1$ //$NON-NLS-2$
    private static final List<String> PHONES = List.of("телефон", "факс", "phone", "fax"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final List<String> TECHNICAL = List.of("сервер", "ресурс", "хранилищ", "веб", "сообщени", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        "обмен", "публик", "сервис", "ошиб", "страниц", "приложени", "результат", "программ", "классификатор", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$
        "восстановлен", "маска", "каталог", "настро", "адресат", "выгруз", "кабинет", "сайт", "авториз", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$
        "перенаправ", "ключ", "запрос", "устройств", "server", "resource", "storage", "web", "service", "page", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$ //$NON-NLS-10$
        "error", "mask"); //$NON-NLS-1$ //$NON-NLS-2$
    private static final List<String> NAMES = List.of("наименован"); //$NON-NLS-1$
    private static final List<String> NOT_OWN_NAMES = List.of("документ", "приказ", "отчет", "программ", "банк", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$
        "органа", "ифнс", "окопф", "окфс"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final List<String> COMMENTS = List.of("комментари", "примечани", "comment", "note"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final List<String> HINTS = List.of("комментари", "примечани", "представлени", "наименован", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        "родственник", "доверител", "представител", "пояснени", "паспорт", "адрес", "comment", "note", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$
        "presentation", "description", "passport", "address"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final List<String> TECHNICAL_HINTS = List.of("программн", "полей", "параметр", "отбор", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        "период", "модул"); //$NON-NLS-1$ //$NON-NLS-2$

    private final Set<String> people = new HashSet<>();
    private final Set<String> subjects = new HashSet<>();
    private final Map<String, Map<String, Rule>> rules = new TreeMap<>();
    private final Set<String> similar = new TreeSet<>();

    private RuleDraft()
    {
    }

    /** @return the rules proposed for the configuration */
    public static Result of(MetadataFacts facts)
    {
        RuleDraft draft = numbers(facts);
        facts.objects().forEach(draft::propose);
        return new Result(new AnonymizationRules(draft.rules), draft.similar);
    }

    /** A list everybody can read, such as the banks or the tax offices. */
    private static boolean isPublic(ObjectFacts object)
    {
        return CATALOG.equals(object.kind())
            && (PUBLIC_CATALOGS.contains(lower(object.name())) || has(words(object.name()), PUBLIC_CONTENT));
    }

    private void findSubject(ObjectFacts object)
    {
        String name = lower(object.name());
        if (!CATALOG.equals(object.kind()) || USERS.contains(name) || isPublic(object))
        {
            return;
        }
        if (PEOPLE.contains(name))
        {
            people.add(REFERENCE + object.name());
        }
        boolean known = PEOPLE.contains(name) || SUBJECTS.contains(name) || SUBJECT_STARTS.stream().anyMatch(name::startsWith);
        List<String> words = words(object.name());
        if (!has(words, FILES) && (known || object.descriptionLength() > 0 && object.fields().stream()
            .anyMatch(field -> field.section() == null && field.text() && CODES.contains(lower(field.name())))))
        {
            subjects.add(REFERENCE + object.name());
        }
    }

    private void propose(ObjectFacts object)
    {
        if (CATALOG.equals(object.kind()) && USERS.contains(lower(object.name())))
        {
            return;
        }
        boolean register = object.kind().endsWith("Register"); //$NON-NLS-1$
        boolean own = subjects.contains(REFERENCE + object.name()) && CATALOG.equals(object.kind());
        if (own && object.descriptionLength() > 0)
        {
            put(object, AnonymizationRules.DESCRIPTION,
                new Rule(Action.TEMPLATE, label(object.title(), object.descriptionLength()), owner(object, null)));
        }
        List<FieldFacts> found = new ArrayList<>();
        List<Content> contents = new ArrayList<>();
        boolean keyed = false;
        for (FieldFacts field : object.fields())
        {
            Content content = content(object, field, own);
            if (content == Content.SIMILAR)
            {
                similar.add(object.fqn() + '.' + field.key());
            }
            else if (content != Content.OTHER)
            {
                found.add(field);
                contents.add(content);
                keyed |= MetadataFacts.DIMENSION.equals(field.role());
            }
        }
        if (register && object.independent() && has(words(object.name()), DECLENSIONS))
        {
            put(object, AnonymizationRules.RECORDS, Rule.of(Action.DELETE));
            return;
        }
        if (contents.stream().allMatch(content -> content == Content.HASH))
        {
            return;
        }
        if (register && keyed && (contents.contains(Content.HASH) || owner(object, null) == null))
        {
            boolean contactsOnly = contents.stream().allMatch(content -> content == Content.CONTACT);
            // The old value is part of the key: a new one would not match what the application computes.
            if (object.independent() && !contactsOnly)
            {
                put(object, AnonymizationRules.RECORDS, Rule.of(Action.DELETE));
            }
            else
            {
                found.forEach(field -> similar.add(object.fqn() + '.' + field.key()));
            }
            return;
        }
        for (int i = 0; i < found.size(); i++)
        {
            put(object, found.get(i).key(), rule(object, found.get(i), contents.get(i)));
        }
    }

    private void put(ObjectFacts object, String key, Rule rule)
    {
        rules.computeIfAbsent(object.fqn(), fqn -> new TreeMap<>()).put(key, rule);
    }

    private Rule rule(ObjectFacts object, FieldFacts field, Content content)
    {
        boolean key = MetadataFacts.DIMENSION.equals(field.role());
        if (content == Content.NUMBER)
        {
            int width = field.length() == 0 ? NUMBER_WIDTH : Math.min(field.length(), LONGEST_NUMBER);
            return width < DIGITS && !key ? Rule.of(Action.CLEAR)
                : new Rule(Action.TEMPLATE, digits(width), owner(object, field.section()));
        }
        if (!key && (content == Content.CONTACT || content == Content.SUMMARY))
        {
            return Rule.of(Action.CLEAR);
        }
        return new Rule(Action.TEMPLATE, label(field.title(), field.length()), owner(object, field.section()));
    }

    /** @return the default template for a field with this title, or for the description of an object with it */
    public static String template(String title, int length)
    {
        return label(title, length);
    }

    /** Whose number a field takes when the user gives it a rule by hand; {@code field} is null for the description. */
    public String numberOf(ObjectFacts object, FieldFacts field)
    {
        return object == null ? null : owner(object, field == null ? null : field.section());
    }

    /** @return the draft as a source of {@link #numberOf(ObjectFacts, FieldFacts)} */
    public static RuleDraft numbers(MetadataFacts facts)
    {
        RuleDraft draft = new RuleDraft();
        facts.objects().forEach(draft::findSubject);
        return draft;
    }

    private static String label(String title, int length)
    {
        int room = length == 0 ? title.length() : length - DIGITS - 1;
        return room <= 0 ? digits(length) : title.substring(0, Math.min(room, title.length())).strip() + ' ' + digits(DIGITS);
    }

    private static String digits(int count)
    {
        return String.valueOf(AnonymizationRules.DIGIT).repeat(count);
    }

    /**
     * The reference whose object gives the number, so that a person keeps one number everywhere. Of the catalogs only
     * employees take it from the person: two companies led by one person must stay different. The header of a document
     * names several companies, so only a person counts there. Records about people do not take the number of a company:
     * all its people would become one.
     */
    private String owner(ObjectFacts object, String section)
    {
        String other = null;
        boolean aboutPeople = object.fields().stream().filter(field -> Objects.equals(section, field.section()))
            .anyMatch(field -> isSurname(words(field.name()), lower(field.name())) || words(field.name()).contains("фио") //$NON-NLS-1$
                || words(field.name()).stream().anyMatch(PERSON_CODES::contains));
        for (FieldFacts field : object.fields())
        {
            boolean inScope = section == null ? field.section() == null : section.equals(field.section());
            if (!inScope || object.kind().endsWith("Register") && !MetadataFacts.DIMENSION.equals(field.role())) //$NON-NLS-1$
            {
                continue;
            }
            if (CATALOG.equals(object.kind()) && section == null)
            {
                if (has(words(object.name()), EMPLOYEES) && refersTo(field, people) && PERSON_FIELDS.contains(lower(field.name())))
                {
                    return field.key();
                }
                continue;
            }
            if (refersTo(field, people) && !has(words(field.name()), SIGNERS))
            {
                return field.key();
            }
            boolean header = section == null && !object.kind().endsWith("Register"); //$NON-NLS-1$
            if (other == null && !header && !aboutPeople && refersTo(field, subjects))
            {
                other = field.key();
            }
        }
        return other;
    }

    private static boolean refersTo(FieldFacts field, Set<String> types)
    {
        return field.types().stream().anyMatch(types::contains);
    }

    private Content content(ObjectFacts object, FieldFacts field, boolean own)
    {
        List<String> words = words(field.name());
        String whole = lower(field.name());
        if (!field.text())
        {
            return field.types().contains("Date") && (has(words, List.of("рожден")) || whole.contains("birth")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
                ? Content.SIMILAR : Content.OTHER;
        }
        Content content = textContent(object, field, own, words, whole);
        boolean obsolete = obsolete(field.name()) || field.section() != null && obsolete(field.section());
        if (content == Content.OTHER)
        {
            return has(words, HINTS) && !has(words, TECHNICAL_HINTS) && !has(words, TECHNICAL) ? Content.SIMILAR : content;
        }
        return obsolete || isPublic(object) || CONSTANT.equals(object.kind()) && content == Content.CONTACT ? Content.SIMILAR : content;
    }

    /** The standard libraries name a field they no longer use this way. */
    private static boolean obsolete(String name)
    {
        String first = words(name).get(0);
        return "удалить".equals(first) || "delete".equals(first); //$NON-NLS-1$ //$NON-NLS-2$
    }

    private Content textContent(ObjectFacts object, FieldFacts field, boolean own, List<String> words, String whole)
    {
        String section = field.section() == null ? "" : lower(field.section()); //$NON-NLS-1$
        if (section.contains("контактнаяинформация") || section.contains("contactinformation")) //$NON-NLS-1$ //$NON-NLS-2$
        {
            return Content.CONTACT;
        }
        if (MetadataFacts.DIMENSION.equals(field.role()) && (has(words, List.of("хеш", "hash")))) //$NON-NLS-1$ //$NON-NLS-2$
        {
            return Content.HASH;
        }
        if (isNumber(object, field, words))
        {
            return Content.NUMBER;
        }
        if (isPersonName(object, field, words, whole))
        {
            return Content.PERSON;
        }
        if (whole.startsWith("краткийсостав") && !has(words, List.of("вид", "подразделени"))) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        {
            return Content.SUMMARY;
        }
        if (isContact(words, whole))
        {
            return Content.CONTACT;
        }
        if (own && field.section() == null)
        {
            if (has(words, NAMES) && !has(words, NOT_OWN_NAMES) || whole.contains("fullname")) //$NON-NLS-1$
            {
                return Content.NAME;
            }
            if (has(words, COMMENTS))
            {
                return Content.CONTACT;
            }
        }
        return Content.OTHER;
    }

    private static boolean isNumber(ObjectFacts object, FieldFacts field, List<String> words)
    {
        if (words.stream().anyMatch(CODES::contains) || words.contains("страховой") && words.contains("номер")) //$NON-NLS-1$ //$NON-NLS-2$
        {
            return true;
        }
        if (words.contains("номер") && (words.contains("счета") && !has(words, List.of("фактур", "корр")) //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            || has(words, List.of("полис")))) //$NON-NLS-1$
        {
            return true;
        }
        return paired(object, field, words, "серия", "номер") || paired(object, field, words, "series", "number"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    }

    /** A series next to a number is an identity document; a number alone is any document. */
    private static boolean paired(ObjectFacts object, FieldFacts field, List<String> words, String series, String number)
    {
        String whole = lower(field.name());
        String pair = words.contains(series) ? whole.replace(series, number)
            : words.contains(number) ? whole.replace(number, series) : null;
        return pair != null && object.fields().stream()
            .anyMatch(other -> Objects.equals(other.section(), field.section()) && lower(other.name()).equals(pair));
    }

    private static boolean isPersonName(ObjectFacts object, FieldFacts field, List<String> words, String whole)
    {
        if (isSurname(words, whole) || words.contains("фио") || whole.contains("комувыдан")) //$NON-NLS-1$ //$NON-NLS-2$
        {
            return true;
        }
        // A given name is told from the name of a file or a method by the surname next to it.
        String surname = words.contains("имя") ? whole.replace("имя", "фамилия") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            : whole.contains("firstname") ? whole.replace("firstname", "lastname") : null; //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        return surname != null && object.fields().stream()
            .anyMatch(other -> Objects.equals(other.section(), field.section()) && lower(other.name()).equals(surname));
    }

    private static boolean isSurname(List<String> words, String whole)
    {
        return has(words, SURNAMES) || SURNAME_PHRASES.stream().anyMatch(whole::contains);
    }

    private static boolean isContact(List<String> words, String whole)
    {
        if (has(words, TECHNICAL))
        {
            return false;
        }
        boolean address = has(words, List.of("адрес", "address")); //$NON-NLS-1$ //$NON-NLS-2$
        return has(words, PHONES) || address || whole.contains("email") || whole.contains("электроннаяпочта") //$NON-NLS-1$ //$NON-NLS-2$
            || whole.contains("месторождения") || whole.contains("placeofbirth") || whole.contains("birthplace") //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            || whole.contains("кемвыдан"); //$NON-NLS-1$
    }

    private static boolean has(List<String> words, List<String> starts)
    {
        return words.stream().anyMatch(word -> starts.stream().anyMatch(word::startsWith));
    }

    private static String lower(String text)
    {
        return text.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    /** Splits a name into lower-case words: {@code ИННПлательщика} gives {@code инн} and {@code плательщика}. */
    static List<String> words(String name)
    {
        List<String> result = new ArrayList<>();
        int start = 0;
        for (int i = 1; i <= name.length(); i++)
        {
            if (i == name.length() || boundary(name, i))
            {
                String word = lower(name.substring(start, i)).replace("_", ""); //$NON-NLS-1$ //$NON-NLS-2$
                if (!word.isEmpty())
                {
                    result.add(word);
                }
                start = i;
            }
        }
        return result.isEmpty() ? List.of(lower(name)) : result;
    }

    private static boolean boundary(String name, int i)
    {
        char previous = name.charAt(i - 1);
        char current = name.charAt(i);
        if (previous == '_' || Character.isDigit(previous) != Character.isDigit(current))
        {
            return true;
        }
        return Character.isUpperCase(current) && (!Character.isUpperCase(previous)
            || i + 1 < name.length() && Character.isLowerCase(name.charAt(i + 1)));
    }
}
