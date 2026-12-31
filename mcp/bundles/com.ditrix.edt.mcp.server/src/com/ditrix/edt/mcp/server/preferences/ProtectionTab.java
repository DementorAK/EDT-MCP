// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.FormatStyle;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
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

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.host.PluginState;
import com.ditrix.edt.mcp.server.utils.EdtDialogs;
import com.ditrix.edt.mcp.server.utils.PlatformFailures;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules;
import com.ditrix.edt.mcp.server.utils.protection.ConnectedInfobases;
import com.ditrix.edt.mcp.server.utils.anonymization.InfobaseAnonymizer;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection;
import com.ditrix.edt.mcp.server.utils.protection.InfobaseProtection.Access;
import com.ditrix.edt.mcp.server.utils.protection.MarkCheck;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFactsReader;

/** Which infobases may show their data to the AI: the protection switch and a tick for each infobase. */
public class ProtectionTab
{
    private static final int TEXT_WIDTH = 480;

    private final Composite composite;
    private ProtectionTabModel model;

    private Button enabledCheck;
    private Table table;
    private Button anonymizeButton;
    private Button markButton;
    private Button unmarkButton;
    private Label statusLabel;

    public ProtectionTab(Composite parent)
    {
        model = new ProtectionTabModel(InfobaseProtection.current());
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
        enabledCheck.setText(Messages.ProtectionTab_Enabled);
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
        createColumn(Messages.ProtectionTab_ColumnInfobase, 190);
        createColumn(Messages.ProtectionTab_ColumnState, 240);
        createColumn(Messages.ProtectionTab_ColumnProjects, 120);
        createColumn(Messages.ProtectionTab_ColumnLocation, 300);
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
        anonymizeButton = createButton(buttons, Messages.ProtectionTab_Anonymize, this::anonymize);
        markButton = createButton(buttons, Messages.ProtectionTab_Mark, row -> {
            markByHand(row);
        });
        unmarkButton = createButton(buttons, Messages.ProtectionTab_Unmark,
            row -> model.setMark(row.address(), null));
        Button rulesButton = new Button(buttons, SWT.PUSH);
        rulesButton.setText(Messages.ProtectionTab_Rules);
        rulesButton.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        rulesButton.addListener(SWT.Selection, event -> openRules());
    }

    /** The user has anonymized it with other means; one reference of each type shows later whether it is still the same. */
    private void markByHand(ProtectionTabModel.Row row)
    {
        AnonymizationRules rules = null;
        try
        {
            String configuration = row.projects().isEmpty() ? null
                : MetadataFactsReader.configurationOf(row.projects().get(0));
            rules = configuration == null ? null : AnonymizationRules.load(configuration);
        }
        catch (IOException e)
        {
            Log.warning("Cannot read the anonymization rules: " + e.getMessage()); //$NON-NLS-1$
        }
        boolean controlled = rules != null && !rules.controlFields().isEmpty();
        if (!MarkDialog.confirmed(composite.getShell(), row, controlled))
        {
            return;
        }
        List<InfobaseProtection.Control> control = controlled ? collect(row, rules) : List.of();
        if (control != null)
        {
            model.setMark(row.address(), mark(row, control));
        }
    }

    /** @return the references, or {@code null} when the user does not want a mark without them */
    private List<InfobaseProtection.Control> collect(ProtectionTabModel.Row row, AnonymizationRules rules)
    {
        List<InfobaseProtection.Control> result = new ArrayList<>();
        String problem;
        try
        {
            new ProgressMonitorDialog(composite.getShell()).run(true, true, monitor -> {
                monitor.beginTask(Messages.ProtectionTab_Collecting, IProgressMonitor.UNKNOWN);
                try
                {
                    result.addAll(InfobaseAnonymizer.collect(row.address(), rules, monitor::isCanceled));
                }
                catch (InterruptedException e)
                {
                    throw e;
                }
                catch (Exception e) // NOSONAR it is shown to the user
                {
                    if (monitor.isCanceled())
                    {
                        throw new InterruptedException();
                    }
                    throw new InvocationTargetException(e);
                }
            });
            return result;
        }
        catch (InterruptedException e)
        {
            return null; // NOSONAR the user has cancelled: there is no mark
        }
        catch (InvocationTargetException e)
        {
            problem = PlatformFailures.describe(e.getCause());
        }
        return MessageDialog.openQuestion(composite.getShell(), Messages.ProtectionTab_MarkTitle,
            NLS.bind(Messages.ProtectionTab_NotCollected, problem)) ? result : null;
    }

    /** Runs by the saved rules only: the user must have looked at them. */
    private void anonymize(ProtectionTabModel.Row row)
    {
        String configuration = MetadataFactsReader.configurationOf(row.projects().get(0));
        AnonymizationRules rules = null;
        String problem = Messages.ProtectionTab_RulesFirst;
        try
        {
            rules = configuration == null ? null : AnonymizationRules.load(configuration);
        }
        catch (IOException e)
        {
            problem = e.getMessage();
        }
        if (rules == null || new RulesDialogModel(rules).ruleCount() == 0)
        {
            MessageDialog.openInformation(composite.getShell(), Messages.AnonymizeDialog_Title, problem);
            return;
        }
        AnonymizeDialog dialog = new AnonymizeDialog(composite.getShell(), row, location(row), configuration, rules);
        dialog.open();
        InfobaseAnonymizer.Outcome outcome = dialog.outcome();
        if (outcome != null && outcome.state() == InfobaseAnonymizer.State.DONE)
        {
            InfobaseProtection.Mark mark = mark(row, outcome.control());
            model.setMark(row.address(), mark);
            // The data has changed for good, so the mark does not wait for Apply.
            InfobaseProtection.saveMark(PluginState.current().getPreferenceStore(), row.address(),
                new InfobaseProtection.Entry(row.name(), true, mark));
        }
    }

    private static InfobaseProtection.Mark mark(ProtectionTabModel.Row row, List<InfobaseProtection.Control> control)
    {
        return new InfobaseProtection.Mark(OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString(), control,
            MarkCheck.logStart(row.address()));
    }

    /** The rules are saved by their own window: they are long, and they do not depend on the ticks here. */
    private void openRules()
    {
        List<String> configurations = MetadataFactsReader.configurations();
        if (configurations.isEmpty())
        {
            MessageDialog.openInformation(composite.getShell(), Messages.RulesDialog_Title,
                Messages.ProtectionTab_NoConfiguration);
            return;
        }
        ProtectionTabModel.Row row = selected();
        String project = row == null || row.projects().isEmpty() ? null
            : MetadataFactsReader.configurationOf(row.projects().get(0));
        new RulesDialog(composite.getShell(), configurations, project).open();
    }

    private Button createButton(Composite parent, String text, Consumer<ProtectionTabModel.Row> action)
    {
        Button button = new Button(parent, SWT.PUSH);
        button.setText(text);
        button.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        button.addListener(SWT.Selection, event -> {
            ProtectionTabModel.Row row = selected();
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
        createNote(Messages.ProtectionTab_Description);
        createNote(Messages.ProtectionTab_Limits);
        statusLabel = createNote(Messages.ProtectionTab_Loading);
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
        Job job = new Job(Messages.ProtectionTab_Loading)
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
        String status = listing.infobases().isEmpty() ? Messages.ProtectionTab_Empty : ""; //$NON-NLS-1$
        statusLabel.setText(listing.complete() ? status : Messages.ProtectionTab_Incomplete);
        statusLabel.setVisible(!statusLabel.getText().isEmpty());
        ((GridData)statusLabel.getLayoutData()).exclude = !statusLabel.getVisible();
        refresh();
        composite.layout(true, true);
    }

    private void refresh()
    {
        ProtectionTabModel.Row selected = selected();
        enabledCheck.setSelection(model.isEnabled());
        table.setRedraw(false);
        table.removeAll();
        for (ProtectionTabModel.Row row : model.rows())
        {
            TableItem item = new TableItem(table, SWT.NONE);
            item.setData(row);
            item.setChecked(row.checked());
            item.setText(new String[] {row.name(), state(row), String.join(", ", row.projects()), location(row)}); //$NON-NLS-1$
            if (model.isEnabled() && ProtectionTabModel.access(row) == Access.BLOCKED)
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
        ProtectionTabModel.Row row = selected();
        boolean usable = model.isEnabled() && row != null;
        anonymizeButton.setEnabled(usable && row.checked() && !row.projects().isEmpty());
        markButton.setEnabled(usable && row.checked() && row.mark() == null);
        unmarkButton.setEnabled(usable && row.mark() != null);
    }

    private ProtectionTabModel.Row selected()
    {
        TableItem[] items = table.getSelection();
        return items.length == 0 ? null : row(items[0]);
    }

    private static ProtectionTabModel.Row row(TableItem item)
    {
        return (ProtectionTabModel.Row)item.getData();
    }

    private static String state(ProtectionTabModel.Row row)
    {
        return switch (ProtectionTabModel.access(row))
        {
            case OPEN -> Messages.ProtectionTab_StateOpen;
            case BLOCKED -> row.replaced() ? Messages.ProtectionTab_StateReplaced : Messages.ProtectionTab_StateBlocked;
            case ANONYMIZED -> NLS.bind(Messages.ProtectionTab_StateAnonymized, date(row.mark().time()));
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
    private static String location(ProtectionTabModel.Row row)
    {
        return row.address().substring(row.address().indexOf(':') + 1);
    }

    /** Saves the choices; the tools read them on their next call. */
    public void performOk()
    {
        model.toProtection(InfobaseProtection.current()).save(PluginState.current().getPreferenceStore());
        model = new ProtectionTabModel(InfobaseProtection.current());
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

        private MarkDialog(Shell parent, ProtectionTabModel.Row row, boolean controlled)
        {
            super(parent, Messages.ProtectionTab_MarkTitle, null,
                NLS.bind(Messages.ProtectionTab_MarkQuestion, row.name(), location(row)) + "\n\n" //$NON-NLS-1$
                    + (controlled ? Messages.ProtectionTab_MarkControl : Messages.ProtectionTab_MarkNoControl), WARNING, 1,
                IDialogConstants.OK_LABEL, IDialogConstants.CANCEL_LABEL);
        }

        static boolean confirmed(Shell parent, ProtectionTabModel.Row row, boolean controlled)
        {
            return new MarkDialog(parent, row, controlled).open() == Window.OK;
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
            confirm.setText(Messages.ProtectionTab_MarkConfirm);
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
