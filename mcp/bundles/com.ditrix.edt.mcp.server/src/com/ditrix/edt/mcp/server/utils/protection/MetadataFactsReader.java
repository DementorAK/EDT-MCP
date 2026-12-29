// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.utils.protection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.emf.common.util.EMap;
import org.eclipse.emf.ecore.EObject;
import org.eclipse.emf.ecore.EStructuralFeature;

import com._1c.g5.v8.dt.core.platform.IConfigurationProject;
import com._1c.g5.v8.dt.core.platform.IExtensionProject;
import com._1c.g5.v8.dt.core.platform.IV8Project;
import com._1c.g5.v8.dt.core.platform.IV8ProjectManager;
import com._1c.g5.v8.dt.mcore.TypeDescription;
import com._1c.g5.v8.dt.mcore.TypeItem;
import com._1c.g5.v8.dt.mcore.util.McoreUtil;
import com._1c.g5.v8.dt.metadata.mdclass.Catalog;
import com._1c.g5.v8.dt.metadata.mdclass.Configuration;
import com._1c.g5.v8.dt.metadata.mdclass.InformationRegister;
import com._1c.g5.v8.dt.metadata.mdclass.MdObject;
import com._1c.g5.v8.dt.metadata.mdclass.RegisterWriteMode;
import com.ditrix.edt.mcp.server.utils.BmModelResolver;
import com.ditrix.edt.mcp.server.utils.BmTransactions;
import com.ditrix.edt.mcp.server.utils.EdtAccess;
import com.ditrix.edt.mcp.server.utils.ExtensionOriginUtils;
import com.ditrix.edt.mcp.server.utils.MetadataLanguageUtils;
import com.ditrix.edt.mcp.server.utils.MetadataTypeUtils;
import com.ditrix.edt.mcp.server.utils.ProjectContext;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.FieldFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts.ObjectFacts;

/** Reads {@link MetadataFacts} from the open projects: a configuration together with its extensions. */
public final class MetadataFactsReader
{
    private static final List<String> KINDS = List.of("Catalog", "Document", "InformationRegister", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
        "AccumulationRegister", "AccountingRegister", "CalculationRegister", "ChartOfCharacteristicTypes", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
        "ExchangePlan", "BusinessProcess", "Task", "Constant"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
    private static final List<String> FIELDS = List.of(MetadataFacts.DIMENSION, "resources", "attributes", //$NON-NLS-1$ //$NON-NLS-2$
        "addressingAttributes"); //$NON-NLS-1$
    private static final String DEFINED_TYPE = "DefinedType."; //$NON-NLS-1$

    /** What the objects of one project need while they are read. */
    private record Scope(String language, Map<String, TypeDescription> definedTypes)
    {
    }

    private MetadataFactsReader()
    {
    }

    /** @return the names of the open configuration projects */
    public static List<String> configurations()
    {
        List<String> result = new ArrayList<>();
        for (IV8Project project : projects())
        {
            if (project instanceof IConfigurationProject)
            {
                result.add(project.getProject().getName());
            }
        }
        result.sort(String::compareToIgnoreCase);
        return result;
    }

    /** @return the configuration project whose rules apply to an infobase of this project, or {@code null} */
    public static String configurationOf(String project)
    {
        if (configurations().contains(project))
        {
            return project;
        }
        IProject base = ExtensionOriginUtils.resolveBaseProject(ProjectContext.of(project).project());
        return base == null ? null : base.getName();
    }

    private static List<IV8Project> projects()
    {
        IV8ProjectManager manager = EdtAccess.projects().getV8ProjectManager();
        List<IV8Project> result = new ArrayList<>();
        if (manager != null)
        {
            for (IV8Project project : manager.getProjects())
            {
                if (project.getProject() != null && project.getProject().isAccessible())
                {
                    result.add(project);
                }
            }
        }
        return result;
    }

    /**
     * Reads a large configuration for several seconds, so never call this on the UI thread.
     *
     * @throws IllegalStateException when a project is not ready: rules drawn from a part would look complete
     */
    public static MetadataFacts read(String project, IProgressMonitor monitor)
    {
        Map<String, ObjectFacts> objects = new TreeMap<>();
        add(project, objects, monitor);
        for (IV8Project other : projects())
        {
            String name = other.getProject().getName();
            if (other instanceof IExtensionProject && project.equals(configurationOf(name)))
            {
                add(name, objects, monitor);
            }
        }
        return new MetadataFacts(project, List.copyOf(objects.values()));
    }

    private static void add(String project, Map<String, ObjectFacts> objects, IProgressMonitor monitor)
    {
        ProjectContext.ConfigurationResult resolved = ProjectContext.resolveConfiguration(project);
        BmModelResolver.Resolution model = resolved.ok()
            ? BmModelResolver.resolve(resolved.project(), EdtAccess.projects().getBmModelManager()) : null;
        if (model == null || model.getModel() == null || resolved.configuration() == null)
        {
            throw new IllegalStateException(project);
        }
        Configuration source = resolved.configuration();
        for (String kind : KINDS)
        {
            if (monitor.isCanceled())
            {
                throw new OperationCanceledException();
            }
            List<ObjectFacts> read = BmTransactions.read(model.getModel(), "ReadAnonymizationFacts", (tx, pm) -> { //$NON-NLS-1$
                Configuration configuration = tx.toTransactionObject(source);
                return readKind(configuration, kind);
            });
            read.forEach(object -> objects.merge(object.fqn(), object, MetadataFactsReader::merge));
        }
    }

    /** An extension repeats the object it adopts and adds its own fields. */
    private static ObjectFacts merge(ObjectFacts base, ObjectFacts extension)
    {
        Set<String> known = new HashSet<>();
        base.fields().forEach(field -> known.add(field.key()));
        List<FieldFacts> fields = new ArrayList<>(base.fields());
        extension.fields().stream().filter(field -> known.add(field.key())).forEach(fields::add);
        return new ObjectFacts(base.fqn(), base.title(), base.descriptionLength(), base.independent(), base.owners(), fields);
    }

    private static List<ObjectFacts> readKind(Configuration configuration, String kind)
    {
        Map<String, TypeDescription> definedTypes = new HashMap<>();
        configuration.getDefinedTypes().forEach(type -> definedTypes.put(DEFINED_TYPE + type.getName(), type.getType()));
        Scope scope = new Scope(MetadataLanguageUtils.resolveLanguageCode(configuration, null), definedTypes);
        List<ObjectFacts> result = new ArrayList<>();
        List<? extends MdObject> objects = MetadataTypeUtils.getObjects(configuration, kind);
        for (MdObject object : objects == null ? List.<MdObject> of() : objects)
        {
            List<FieldFacts> fields = new ArrayList<>();
            addFields(object, null, scope, fields);
            for (Object section : list(object, "tabularSections")) //$NON-NLS-1$
            {
                addFields((MdObject)section, ((MdObject)section).getName(), scope, fields);
            }
            if (value(object, "type") instanceof TypeDescription type) //$NON-NLS-1$
            {
                fields.add(field(object, null, "type", type, scope)); //$NON-NLS-1$
            }
            Object length = value(object, "descriptionLength"); //$NON-NLS-1$
            boolean independent = object instanceof InformationRegister register
                && register.getWriteMode() != RegisterWriteMode.RECORDER_SUBORDINATE;
            result.add(new ObjectFacts(kind + '.' + object.getName(), title(object, scope),
                length instanceof Integer number ? number : 0, independent, owners(object), fields));
        }
        return result;
    }

    private static Set<String> owners(MdObject object)
    {
        Set<String> result = new TreeSet<>();
        for (Object owner : list(object, "owners")) //$NON-NLS-1$
        {
            if (owner instanceof Catalog catalog)
            {
                result.add(MetadataFacts.CATALOG_REFERENCE + catalog.getName());
            }
        }
        return result;
    }

    private static void addFields(MdObject owner, String section, Scope scope, List<FieldFacts> fields)
    {
        for (String role : FIELDS)
        {
            for (Object item : list(owner, role))
            {
                if (item instanceof MdObject member && value(member, "type") instanceof TypeDescription type) //$NON-NLS-1$
                {
                    fields.add(field(member, section, role, type, scope));
                }
            }
        }
    }

    private static FieldFacts field(MdObject member, String section, String role, TypeDescription type, Scope scope)
    {
        Set<String> types = new TreeSet<>();
        int length = collect(type, scope, types, 0);
        String title = synonym(member.getSynonym(), scope);
        return new FieldFacts(section, member.getName(), role, title.isEmpty() ? member.getName() : title, types, length);
    }

    /** @return the greatest string length, 0 when a string is not limited or there is none */
    private static int collect(TypeDescription description, Scope scope, Set<String> types, int depth)
    {
        int length = description.getStringQualifiers() == null ? 0 : description.getStringQualifiers().getLength();
        for (TypeItem item : description.getTypes())
        {
            String name = McoreUtil.getTypeName(item);
            TypeDescription defined = name == null ? null : scope.definedTypes().get(name);
            if (defined != null && depth < 4)
            {
                length = Math.max(length, collect(defined, scope, types, depth + 1));
            }
            else if (name != null)
            {
                types.add(name);
            }
        }
        return length;
    }

    private static String title(MdObject object, Scope scope)
    {
        if (value(object, "objectPresentation") instanceof EMap<?, ?> presentation) //$NON-NLS-1$
        {
            @SuppressWarnings("unchecked")
            String text = synonym((EMap<String, String>)presentation, scope);
            if (!text.isEmpty())
            {
                return text;
            }
        }
        String synonym = synonym(object.getSynonym(), scope);
        return synonym.isEmpty() ? object.getName() : synonym;
    }

    private static String synonym(EMap<String, String> texts, Scope scope)
    {
        String text = texts == null ? null
            : MetadataLanguageUtils.getSynonymForLanguage(texts.map(), scope.language());
        return text == null ? "" : text; //$NON-NLS-1$
    }

    private static List<?> list(EObject object, String feature)
    {
        return value(object, feature) instanceof List<?> items ? items : List.of();
    }

    private static Object value(EObject object, String name)
    {
        EStructuralFeature feature = object.eClass().getEStructuralFeature(name);
        return feature == null ? null : object.eGet(feature);
    }
}
