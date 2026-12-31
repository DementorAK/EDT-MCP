// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;

import com.ditrix.edt.mcp.server.preferences.RulesDialogModel.CatalogRow;
import com.ditrix.edt.mcp.server.utils.EdtDialogs;

/** Where the user marks the catalogs that hold people and companies: no name tells it in every language. */
final class SubjectsDialog extends Dialog
{
    private final List<CatalogRow> catalogs;
    private final Set<String> marked;
    private Text filterText;
    private Table table;

    /** @param marked the full names of the catalogs marked before */
    SubjectsDialog(Shell parent, List<CatalogRow> catalogs, Set<String> marked)
    {
        super(parent);
        this.catalogs = catalogs;
        this.marked = new TreeSet<>(marked);
        setShellStyle(getShellStyle() | SWT.RESIZE);
    }

    Set<String> marked()
    {
        return marked;
    }

    @Override
    protected void configureShell(Shell shell)
    {
        super.configureShell(shell);
        shell.setText(Messages.SubjectsDialog_Title);
        // Only the user decides what is hidden from the AI.
        EdtDialogs.protect(shell);
    }

    @Override
    protected Point getInitialSize()
    {
        return new Point(700, 600);
    }

    @Override
    protected Control createDialogArea(Composite parent)
    {
        Composite area = (Composite)super.createDialogArea(parent);
        Label description = new Label(area, SWT.WRAP);
        description.setText(Messages.SubjectsDialog_Description);
        GridData wide = new GridData(SWT.FILL, SWT.CENTER, true, false);
        wide.widthHint = 600;
        description.setLayoutData(wide);
        filterText = new Text(area, SWT.SEARCH | SWT.ICON_SEARCH | SWT.ICON_CANCEL);
        filterText.setMessage(Messages.SubjectsDialog_Filter);
        filterText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        filterText.addModifyListener(event -> refresh());
        table = new Table(area, SWT.CHECK | SWT.BORDER | SWT.FULL_SELECTION);
        table.setHeaderVisible(true);
        table.setLinesVisible(true);
        table.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        createColumn(Messages.SubjectsDialog_ColumnCatalog, 270, SWT.LEFT);
        createColumn(Messages.SubjectsDialog_ColumnTitle, 250, SWT.LEFT);
        createColumn(Messages.SubjectsDialog_ColumnUses, 100, SWT.RIGHT);
        table.addListener(SWT.Selection, event -> {
            if (event.detail == SWT.CHECK)
            {
                String fqn = (String)event.item.getData();
                if (((TableItem)event.item).getChecked())
                {
                    marked.add(fqn);
                }
                else
                {
                    marked.remove(fqn);
                }
            }
        });
        refresh();
        return area;
    }

    private void createColumn(String title, int width, int style)
    {
        TableColumn column = new TableColumn(table, style);
        column.setText(title);
        column.setWidth(width);
    }

    /** The marked catalogs stay at the top, so that the choice is seen as a whole when the window opens. */
    private void refresh()
    {
        String text = filterText.getText().strip().toLowerCase(Locale.ROOT);
        table.setRedraw(false);
        table.removeAll();
        catalogs.stream().filter(catalog -> marked.contains(catalog.fqn())).forEach(catalog -> add(catalog, text));
        catalogs.stream().filter(catalog -> !marked.contains(catalog.fqn())).forEach(catalog -> add(catalog, text));
        table.setRedraw(true);
    }

    private void add(CatalogRow catalog, String text)
    {
        String name = catalog.fqn().substring(catalog.fqn().indexOf('.') + 1);
        if ((name + '\n' + catalog.title()).toLowerCase(Locale.ROOT).contains(text))
        {
            TableItem item = new TableItem(table, SWT.NONE);
            item.setData(catalog.fqn());
            item.setText(new String[] {name, catalog.title(), String.valueOf(catalog.uses())});
            item.setChecked(marked.contains(catalog.fqn()));
        }
    }
}
