/**
 * MCP Server for EDT
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.tools.registry;

import java.util.List;

import com.ditrix.edt.mcp.server.tools.IMcpTool;
import com.ditrix.edt.mcp.server.tools.impl.CloneMetadataTool;
import com.ditrix.edt.mcp.server.tools.impl.AdoptMetadataObjectTool;
import com.ditrix.edt.mcp.server.tools.impl.SetExtensionObjectMappingTool;
import com.ditrix.edt.mcp.server.tools.compare.CompareConfigurationsTool;
import com.ditrix.edt.mcp.server.tools.impl.CreateMetadataTool;
import com.ditrix.edt.mcp.server.tools.impl.SortMetadataTool;
import com.ditrix.edt.mcp.server.tools.impl.ApplyMetadataChangesTool;
import com.ditrix.edt.mcp.server.tools.impl.DeleteMetadataTool;
import com.ditrix.edt.mcp.server.tools.impl.GetComparisonNodeTool;
import com.ditrix.edt.mcp.server.tools.compare.MergeRulesTool;
import com.ditrix.edt.mcp.server.tools.impl.RenameMetadataObjectTool;
import com.ditrix.edt.mcp.server.tools.impl.ModifyMetadataTool;
import com.ditrix.edt.mcp.server.tools.impl.TemplateContentTool;

/** Metadata tools in their public listing order. */
final class MetadataToolCatalogue
{
    private MetadataToolCatalogue() { }

    static void appendTo(List<IMcpTool> catalogue)
    {
        // Metadata refactoring tools (form members are created/edited/removed by their FQNs via
        // create/modify/delete_metadata; the former add_form_*/set_form_item_property/delete_form_item/
        // get_form_structure tools were folded into those + get_metadata_details and removed in F4b).
        catalogue.add(new RenameMetadataObjectTool());
        catalogue.add(new DeleteMetadataTool());
        catalogue.add(new CreateMetadataTool());
        catalogue.add(new SortMetadataTool());
        catalogue.add(new ModifyMetadataTool());
        catalogue.add(new ApplyMetadataChangesTool());
        catalogue.add(new TemplateContentTool());
        catalogue.add(new AdoptMetadataObjectTool());
        catalogue.add(new CloneMetadataTool());
        catalogue.add(new SetExtensionObjectMappingTool());

        // Three-way configuration comparison (read-only: nothing is ever merged).
        catalogue.add(new CompareConfigurationsTool());
        catalogue.add(new GetComparisonNodeTool());
        catalogue.add(new MergeRulesTool());
    }
}
