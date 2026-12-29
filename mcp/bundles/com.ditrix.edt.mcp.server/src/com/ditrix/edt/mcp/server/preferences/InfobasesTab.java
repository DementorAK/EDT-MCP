// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.FormatStyle;
import java.time.temporal.ChronoUnit;
import java.util.function.Consumer;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;

import com.ditrix.edt.mcp.server.host.PluginState;
import com.ditrix.edt.mcp.server.utils.EdtDialogs;
import com.ditrix.edt.mcp.server.utils.protection.ConnectedInfobases;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Access;

/** Which infobases may show their data to the AI: the protection switch and a tick for each infobase. */
public class InfobasesTab
{
    private static final int TEXT_WIDTH = 480;

    private final Composite composite;
    private InfobasesTabModel model;

    private Button enabledCheck;
    private Table table;
    private Button markButton;
    private Button unmarkButton;
    private Label statusLabel;

    public InfobasesTab(Composite parent)
    {
        model = new InfobasesTabModel(InfobaseProtection.current());
        composite = new Composite(parent, SWT.NONE);
        composite.setLayout(new GridLayout(2, false));
        createSwitch();
        createNotes();
        createTable();
        createButtons();
        refresh();
        findInfobases();
    }

    public Composite getControl()
    {
        return composite;
    }

    private void createSwitch()
    {
        enabledCheck = new Button(composite, SWT.CHECK);
        enabledCheck.setText(Messages.InfobasesTab_Enabled);
        enabledCheck.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));
        enabledCheck.addListener(SWT.Selection, event -> {
            model.setEnabled(enabledCheck.getSelection());
            refresh();
        });
    }

    private void createTable()
    {
        table = new Table(composite, SWT.CHECK | SWT.BORDER | SWT.FULL_SELECTION | SWT.SINGLE);
        table.setHeaderVisible(true);
        table.setLinesVisible(true);
        GridData data = new GridData(SWT.FILL, SWT.FILL, true, true);
        data.heightHint = 180;
        data.widthHint = TEXT_WIDTH;
        table.setLayoutData(data);
        createColumn(Messages.InfobasesTab_ColumnInfobase, 190);
        createColumn(Messages.InfobasesTab_ColumnState, 240);
        createColumn(Messages.InfobasesTab_ColumnProjects, 120);
        createColumn(Messages.InfobasesTab_ColumnLocation, 300);
        table.addListener(SWT.Selection, event -> {
            if (event.detail == SWT.CHECK)
            {
                TableItem item = (TableItem)event.item;
                model.setChecked(row(item).address(), item.getChecked());
                refresh();
            }
            updateButtons();
        });
    }

    private void createColumn(String title, int width)
    {
        TableColumn column = new TableColumn(table, SWT.LEFT);
        column.setText(title);
        column.setWidth(width);
    }

    private void createButtons()
    {
        Composite buttons = new Composite(composite, SWT.NONE);
        GridLayout layout = new GridLayout(1, true);
        layout.marginWidth = 0;
        layout.marginHeight = 0;
        buttons.setLayout(layout);
        buttons.setLayoutData(new GridData(SWT.FILL, SWT.TOP, false, false));
        markButton = createButton(buttons, Messages.InfobasesTab_Mark, row -> {
            if (MarkDialog.confirmed(composite.getShell(), row))
            {
                model.setAnonymizedAt(row.address(), OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString());
            }
        });
        unmarkButton = createButton(buttons, Messages.InfobasesTab_Unmark,
            row -> model.setAnonymizedAt(row.address(), null));
    }

    private Button createButton(Composite parent, String text, Consumer<InfobasesTabModel.Row> action)
    {
        Button button = new Button(parent, SWT.PUSH);
        button.setText(text);
        button.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        button.addListener(SWT.Selection, event -> {
            InfobasesTabModel.Row row = selected();
            if (row != null)
            {
                action.accept(row);
                refresh();
            }
        });
        return button;
    }

    private void createNotes()
    {
        createNote(Messages.InfobasesTab_Description);
        createNote(Messages.InfobasesTab_Limits);
        statusLabel = createNote(Messages.InfobasesTab_Loading);
    }

    private Label createNote(String text)
    {
        Label note = new Label(composite, SWT.WRAP);
        note.setText(text);
        GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
        data.widthHint = TEXT_WIDTH;
        note.setLayoutData(data);
        return note;
    }

    /** EDT may take long to answer, so the list arrives after the page is open. */
    private void findInfobases()
    {
        Display display = composite.getDisplay();
        Job job = new Job(Messages.InfobasesTab_Loading)
        {
            @Override
            protected IStatus run(IProgressMonitor monitor)
            {
                ConnectedInfobases.Listing listing = ConnectedInfobases.list();
                if (!display.isDisposed())
                {
                    display.asyncExec(() -> show(listing));
                }
                return Status.OK_STATUS;
            }
        };
        job.setSystem(true);
        job.schedule();
    }

    private void show(ConnectedInfobases.Listing listing)
    {
        if (composite.isDisposed())
        {
            return;
        }
        model.add(listing.infobases());
        String status = listing.infobases().isEmpty() ? Messages.InfobasesTab_Empty : ""; //$NON-NLS-1$
        statusLabel.setText(listing.complete() ? status : Messages.InfobasesTab_Incomplete);
        statusLabel.setVisible(!statusLabel.getText().isEmpty());
        ((GridData)statusLabel.getLayoutData()).exclude = !statusLabel.getVisible();
        refresh();
        composite.layout(true, true);
    }

    private void refresh()
    {
        InfobasesTabModel.Row selected = selected();
        enabledCheck.setSelection(model.isEnabled());
        table.setRedraw(false);
        table.removeAll();
        for (InfobasesTabModel.Row row : model.rows())
        {
            TableItem item = new TableItem(table, SWT.NONE);
            item.setData(row);
            item.setChecked(row.checked());
            item.setText(new String[] {row.name(), state(row), String.join(", ", row.projects()), location(row)}); //$NON-NLS-1$
            if (model.isEnabled() && InfobasesTabModel.access(row) == Access.BLOCKED)
            {
                item.setForeground(1, table.getDisplay().getSystemColor(SWT.COLOR_DARK_RED));
            }
            if (selected != null && selected.address().equals(row.address()))
            {
                table.setSelection(item);
            }
        }
        table.setRedraw(true);
        table.setEnabled(model.isEnabled());
        updateButtons();
    }

    private void updateButtons()
    {
        InfobasesTabModel.Row row = selected();
        boolean usable = model.isEnabled() && row != null;
        markButton.setEnabled(usable && row.checked() && row.anonymizedAt() == null);
        unmarkButton.setEnabled(usable && row.anonymizedAt() != null);
    }

    private InfobasesTabModel.Row selected()
    {
        TableItem[] items = table.getSelection();
        return items.length == 0 ? null : row(items[0]);
    }

    private static InfobasesTabModel.Row row(TableItem item)
    {
        return (InfobasesTabModel.Row)item.getData();
    }

    private static String state(InfobasesTabModel.Row row)
    {
        return switch (InfobasesTabModel.access(row))
        {
            case OPEN -> Messages.InfobasesTab_StateOpen;
            case BLOCKED -> Messages.InfobasesTab_StateBlocked;
            case ANONYMIZED -> NLS.bind(Messages.InfobasesTab_StateAnonymized, date(row.anonymizedAt()));
        };
    }

    private static String date(String time)
    {
        try
        {
            return OffsetDateTime.parse(time).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT));
        }
        catch (DateTimeParseException e)
        {
            return time;
        }
    }

    /** The address without the word that tells its kind. */
    private static String location(InfobasesTabModel.Row row)
    {
        return row.address().substring(row.address().indexOf(':') + 1);
    }

    /** Saves the choices; the tools read them on their next call. */
    public void performOk()
    {
        model.toProtection().save(PluginState.current().getPreferenceStore());
        model = new InfobasesTabModel(InfobaseProtection.current());
        findInfobases();
    }

    /** Turns protection off and keeps the ticks and marks. */
    public void performDefaults()
    {
        model.setEnabled(false);
        refresh();
    }

    /** Asks the user, and only the user, whether an infobase really is anonymized. */
    private static final class MarkDialog extends MessageDialog
    {
        private Button confirm;

        private MarkDialog(Shell parent, InfobasesTabModel.Row row)
        {
            super(parent, Messages.InfobasesTab_MarkTitle, null,
                NLS.bind(Messages.InfobasesTab_MarkQuestion, row.name(), location(row)), WARNING, 1,
                IDialogConstants.OK_LABEL, IDialogConstants.CANCEL_LABEL);
        }

        static boolean confirmed(Shell parent, InfobasesTabModel.Row row)
        {
            return new MarkDialog(parent, row).open() == Window.OK;
        }

        @Override
        protected void configureShell(Shell shell)
        {
            super.configureShell(shell);
            // An AI must not answer this through edt_dialog.
            EdtDialogs.protect(shell);
        }

        @Override
        protected Control createCustomArea(Composite parent)
        {
            confirm = new Button(parent, SWT.CHECK);
            confirm.setText(Messages.InfobasesTab_MarkConfirm);
            confirm.addListener(SWT.Selection, event -> getButton(0).setEnabled(confirm.getSelection()));
            return confirm;
        }

        @Override
        protected void createButtonsForButtonBar(Composite parent)
        {
            super.createButtonsForButtonBar(parent);
            getButton(0).setEnabled(false);
        }
    }
}
