/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.preferences;

import static org.junit.Assert.*;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

/**
 * Tests for {@link ToolGroup} enum.
 * Verifies tool grouping, membership, and lookup.
 */
public class ToolGroupTest
{
    // === Group definitions ===

    @Test
    public void testAllGroupsHaveTools()
    {
        for (ToolGroup group : ToolGroup.values())
        {
            assertFalse("Group " + group.getId() + " should have tools",
                group.getToolNames().isEmpty());
        }
    }

    @Test
    public void testAllGroupsHaveDisplayName()
    {
        for (ToolGroup group : ToolGroup.values())
        {
            assertNotNull("Group should have display name", group.getDisplayName());
            assertFalse("Display name should not be empty", group.getDisplayName().isEmpty());
        }
    }

    @Test
    public void testAllGroupsHaveDescription()
    {
        for (ToolGroup group : ToolGroup.values())
        {
            assertNotNull("Group should have description", group.getDescription());
            assertFalse("Description should not be empty", group.getDescription().isEmpty());
        }
    }

    @Test
    public void testAllGroupsHaveUniqueIds()
    {
        Set<String> ids = new HashSet<>();
        for (ToolGroup group : ToolGroup.values())
        {
            assertTrue("Duplicate group ID: " + group.getId(), ids.add(group.getId()));
        }
    }

    @Test
    public void testGroupCount()
    {
        assertEquals("Should have 10 tool groups", 10, ToolGroup.values().length);
    }

    // === Tool membership ===

    @Test
    public void testNoToolInMultipleGroups()
    {
        Set<String> allTools = new HashSet<>();
        for (ToolGroup group : ToolGroup.values())
        {
            for (String toolName : group.getToolNames())
            {
                assertTrue("Tool '" + toolName + "' is in multiple groups", allTools.add(toolName));
            }
        }
    }

    @Test
    public void testTotalToolCount()
    {
        int count = 0;
        for (ToolGroup group : ToolGroup.values())
        {
            count += group.getToolNames().size();
        }
        assertEquals("Total tool count should match getTotalToolCount()",
            count, ToolGroup.getTotalToolCount());
        assertTrue("Total tool count should be greater than zero", count > 0);
    }

    @Test
    public void testToolNamesAreUnmodifiable()
    {
        List<String> names = ToolGroup.PROJECTS.getToolNames();
        try
        {
            names.add("hacked"); //$NON-NLS-1$
            fail("Tool names list should be unmodifiable");
        }
        catch (UnsupportedOperationException e)
        {
            // Expected
        }
    }

    // === Reverse lookup ===

    @Test
    public void testGetGroupForToolFound()
    {
        assertEquals(ToolGroup.PROJECTS, ToolGroup.getGroupForTool("get_server_status"));
        assertEquals(ToolGroup.ERRORS, ToolGroup.getGroupForTool("get_project_errors"));
        assertEquals(ToolGroup.APPLICATIONS, ToolGroup.getGroupForTool("list_launch_configs"));
        assertEquals(ToolGroup.DEBUG, ToolGroup.getGroupForTool("set_breakpoint"));
        assertEquals(ToolGroup.CODE, ToolGroup.getGroupForTool("read_module_source"));
        assertEquals(ToolGroup.METADATA, ToolGroup.getGroupForTool("rename_metadata_object"));
        assertEquals(ToolGroup.FORMS, ToolGroup.getGroupForTool("dcs")); //$NON-NLS-1$
    }

    @Test
    public void testGetGroupForToolNotFound()
    {
        assertNull(ToolGroup.getGroupForTool("nonexistent_tool"));
    }

    @Test
    public void testGetGroupForToolNull()
    {
        assertNull(ToolGroup.getGroupForTool(null));
    }

    @Test
    public void testEveryToolHasReverseLookup()
    {
        for (ToolGroup group : ToolGroup.values())
        {
            for (String toolName : group.getToolNames())
            {
                assertEquals("Tool '" + toolName + "' reverse lookup should return its group",
                    group, ToolGroup.getGroupForTool(toolName));
            }
        }
    }

    // === Specific group content ===

    /** The sections and their tools as docs/plan-1.2.md lists them; the ID is stored in presets and environments. */
    @Test
    public void testSectionsHoldTheirTools()
    {
        assertSection(ToolGroup.PROJECTS, "projects", "Projects & Server", "list_projects", "create_project",
            "delete_project", "set_extension_base_project", "import_project", "export_configuration_to_xml",
            "build_external_objects", "clean_project", "revalidate_objects", "resync_to_disk", "get_job_status",
            "cancel_job", "get_server_status", "get_tool_guide", "toolsets", "edt_dialog", "get_mcp_history",
            "get_bm_activity");
        assertSection(ToolGroup.ERRORS, "errors", "Errors & Checks", "get_project_errors", "get_check_description",
            "project_checks", "apply_quick_fix");
        assertSection(ToolGroup.CODE, "code", "Code", "list_modules", "get_module_structure", "read_module_source",
            "write_module_source", "move_methods", "validate_query", "search_in_code", "go_to_definition",
            "get_symbol_info", "get_method_call_hierarchy", "open_editor", "get_content_assist",
            "get_platform_documentation", "get_markers", "set_markers");
        assertSection(ToolGroup.METADATA, "metadata", "Metadata", "get_metadata_objects", "get_metadata_details",
            "get_configuration_properties", "get_subsystems", "get_common_pictures", "find_references",
            "create_metadata", "modify_metadata", "delete_metadata", "rename_metadata_object", "clone_metadata",
            "sort_metadata", "apply_metadata_changes", "adopt_metadata_object", "set_extension_object_mapping",
            "business_process_route_map");
        assertSection(ToolGroup.FORMS, "forms", "Forms, Templates & DCS", "get_form_layout_snapshot",
            "get_form_screenshot", "validate_form_model", "get_template_screenshot", "template_content", "dcs");
        assertSection(ToolGroup.DEBUG, "debug", "Testing & Debugging", "get_client_ui", "client_ui_action",
            "get_client_screenshot", "set_breakpoint", "set_error_breakpoint", "remove_breakpoint",
            "list_breakpoints", "debug_status", "wait_for_break", "debug_pause", "step", "resume", "get_variables",
            "set_variable", "evaluate_expression");
        assertSection(ToolGroup.PERFORMANCE, "performance", "Performance & Logs", "profiling",
            "get_profiling_results", "manage_profiling_results", "get_event_log", "get_tech_log", "manage_tech_log");
        assertSection(ToolGroup.COMPARISON, "comparison", "Comparison", "compare_configurations",
            "get_comparison_node", "merge_rules");
        assertSection(ToolGroup.GIT, "git", "Git", "git", "list_git_branches", "switch_git_branch",
            "create_git_branch", "set_branch_infobase");
    }

    private static void assertSection(ToolGroup group, String id, String name, String... tools)
    {
        assertEquals(id, group.getId());
        assertEquals(name, group.getDisplayName());
        assertEquals(Set.of(tools), Set.copyOf(group.getToolNames()));
    }

    @Test
    public void testApplicationsGroupHoldsOnlyLaunchConfigurationsApplicationsAndInfobases()
    {
        assertEquals(Set.of("list_launch_configs", "create_launch_config", "delete_launch_config", "launch", "terminate_launch",
            "get_applications", "standalone_server", "create_infobase", "delete_infobase", "update_database",
            "infobase_sessions", "infobase_extensions", "set_infobase_credentials", "export_configuration_to_file"),
            Set.copyOf(ToolGroup.APPLICATIONS.getToolNames()));
    }

    @Test
    public void testApplicationsGroupIncludesTerminateLaunch()
    {
        List<String> tools = ToolGroup.APPLICATIONS.getToolNames();
        assertTrue("terminate_launch must be registered in APPLICATIONS group",
            tools.contains("terminate_launch"));
        // Reverse lookup must agree
        assertEquals(ToolGroup.APPLICATIONS, ToolGroup.getGroupForTool("terminate_launch"));
    }

    @Test
    public void testApplicationsGroupIncludesLaunchConfigTools()
    {
        List<String> tools = ToolGroup.APPLICATIONS.getToolNames();
        assertTrue("create_launch_config must be registered in APPLICATIONS group",
            tools.contains("create_launch_config"));
        assertTrue("delete_launch_config must be registered in APPLICATIONS group",
            tools.contains("delete_launch_config"));
        assertEquals(ToolGroup.APPLICATIONS, ToolGroup.getGroupForTool("create_launch_config"));
        assertEquals(ToolGroup.APPLICATIONS, ToolGroup.getGroupForTool("delete_launch_config"));
    }

    @Test
    public void testApplicationsGroupIncludesInfobaseSessions()
    {
        assertTrue(ToolGroup.APPLICATIONS.getToolNames().contains("infobase_sessions")); //$NON-NLS-1$
        assertEquals(ToolGroup.APPLICATIONS,
            ToolGroup.getGroupForTool("infobase_sessions")); //$NON-NLS-1$
    }

}
