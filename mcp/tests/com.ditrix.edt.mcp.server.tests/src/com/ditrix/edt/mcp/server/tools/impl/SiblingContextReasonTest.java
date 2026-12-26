/**
 * MCP Server for EDT - Tests
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.runtime.IStatus;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com._1c.g5.v8.bm.core.IBmTransaction;
import com._1c.g5.v8.dt.core.platform.IBmModelManager;
import com._1c.g5.v8.dt.core.platform.IConfigurationProvider;
import com._1c.g5.v8.dt.core.platform.IDtProject;
import com._1c.g5.v8.dt.core.platform.IDtProjectManager;
import com._1c.g5.v8.dt.metadata.mdclass.MdClassFactory;
import com._1c.g5.v8.dt.validation.marker.IMarkerManager;
import com.ditrix.edt.mcp.server.Activator;
import com.ditrix.edt.mcp.server.PluginLog;
import com.ditrix.edt.mcp.server.utils.AdoptedModuleStateTestFixtures;
import com.ditrix.edt.mcp.server.utils.BackgroundJobAdmission;
import com.ditrix.edt.mcp.server.utils.ProjectContext;
import com.e1c.g5.v8.dt.check.ICheckScheduler;
import com.e1c.g5.v8.dt.check.qfix.IFixManager;
import com.e1c.g5.v8.dt.check.settings.ICheckRepository;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Drives each sibling's actual refusal branch with a resolved project and mocked EDT services. */
public class SiblingContextReasonTest
{
    private static final String CONFIGURATION_NATURE = "com._1c.g5.v8.dt.core.V8ConfigurationNature";
    private Field plugin;
    private Object previousPlugin;
    private Activator activator;
    private IProject project;
    private IProjectDescription description;
    private ProjectContext context;

    @Before
    public void setUp() throws Exception
    {
        plugin = Activator.class.getDeclaredField("plugin");
        plugin.setAccessible(true);
        previousPlugin = plugin.get(null);
        activator = mock(Activator.class);
        plugin.set(null, activator);
        project = mock(IProject.class);
        description = mock(IProjectDescription.class);
        when(project.getName()).thenReturn("Demo");
        when(project.exists()).thenReturn(true);
        when(project.isOpen()).thenReturn(true);
        when(project.getDescription()).thenReturn(description);
        when(description.getNatureIds()).thenReturn(new String[] { CONFIGURATION_NATURE });
        when(project.hasNature(CONFIGURATION_NATURE)).thenReturn(true);
        when(activator.getDtProjectManager()).thenReturn(mock(IDtProjectManager.class));
        when(activator.getBmModelManager()).thenReturn(mock(IBmModelManager.class));
        when(activator.getCheckScheduler()).thenReturn(mock(ICheckScheduler.class));
        when(activator.getMarkerManager()).thenReturn(mock(IMarkerManager.class));
        when(activator.getFixManager()).thenReturn(mock(IFixManager.class));
        when(activator.getCheckRepository()).thenReturn(mock(ICheckRepository.class));
        Constructor<ProjectContext> constructor =
            ProjectContext.class.getDeclaredConstructor(String.class, IProject.class);
        constructor.setAccessible(true);
        context = constructor.newInstance("Demo", project);
    }

    @After
    public void tearDown() throws Exception
    {
        plugin.set(null, previousPlugin);
    }

    @Test
    public void revalidateObjectsWiresTheSharedContextReason() throws Exception
    {
        assertContextReason(revalidationError(), "Not an EDT project: Demo.");
        makePlain();
        assertEquals("Not an EDT project: Demo", error(revalidationError()));
    }

    @Test
    public void applyQuickFixWiresTheSharedContextReason() throws Exception
    {
        QuickFixProbe tool = new QuickFixProbe(project);
        String prefix = "Project 'Demo' is not an EDT project (no IDtProject); "
            + "quick-fixes apply to configuration/extension projects.";
        assertContextReason(tool.run(), prefix);
        makePlain();
        assertEquals(prefix, error(tool.run()));
    }

    private void makePlain() throws Exception
    {
        when(description.getNatureIds()).thenReturn(new String[0]);
    }

    private String revalidationError() throws Exception
    {
        Method resolver = RevalidateObjectsTool.class.getDeclaredMethod("resolveServices", IProject.class,
            String.class);
        resolver.setAccessible(true);
        Object services = resolver.invoke(null, project, "Demo");
        Field failure = services.getClass().getDeclaredField("error");
        failure.setAccessible(true);
        return (String)failure.get(services);
    }

    private static String error(String json)
    {
        JsonObject result = JsonParser.parseString(json).getAsJsonObject();
        assertFalse(json, result.get("success").getAsBoolean());
        return result.get("error").getAsString();
    }

    private static void assertContextReason(String json, String prefix)
    {
        String message = error(json);
        assertTrue(message, message.startsWith(prefix + " EDT"));
        assertTrue(message, message.toLowerCase().contains("context"));
        assertTrue(message, message.contains("close and reopen") || message.contains("poll list_projects"));
    }

    /** Uses the inherited resolver seam so the quick-fix refusal itself runs unchanged, without UI work. */
    private static final class QuickFixProbe extends ApplyQuickFixTool
    {
        private final ProjectContext resolved;

        QuickFixProbe(IProject project) throws Exception
        {
            Constructor<ProjectContext> constructor = ProjectContext.class.getDeclaredConstructor();
            constructor.setAccessible(true);
            resolved = constructor.newInstance();
            resolved.project = project;
        }

        @Override
        protected ProjectContext resolveProjectAndConfig(String projectName)
        {
            return resolved;
        }

        String run()
        {
            return executeOnUiThread(Map.of("projectName", "Demo", "checkId", "test-check"));
        }
    }
}
