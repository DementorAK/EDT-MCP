// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.Shell;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.utils.EdtDialogs;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules;
import com.ditrix.edt.mcp.server.utils.anonymization.InfobaseAnonymizer;
import com.ditrix.edt.mcp.server.utils.anonymization.InfobaseAnonymizer.Outcome;
import com.ditrix.edt.mcp.server.utils.anonymization.InfobaseAnonymizer.Progress;
import com.ditrix.edt.mcp.server.utils.anonymization.InfobaseAnonymizer.State;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFactsReader;

/** Warns the user that the data of an infobase will be lost, and carries the anonymization out after a tick. */
final class AnonymizeDialog extends Dialog
{
    private static final int WIDTH = 560;
    private static final int SHOWN_MISSING = 5;

    private final ProtectionTabModel.Row row;
    private final String location;
    private final String configuration;
    private final AnonymizationRules rules;
    private final RulesDialogModel model;

    private Label relatedLabel;
    private Button exchangeCheck;
    private Button confirmCheck;
    private ProgressBar bar;
    private Label statusLabel;
    private Job reading;
    private volatile boolean stopping;
    private boolean running;
    private Outcome outcome;

    /** @param rules the saved rules of the configuration, with something to change */
    AnonymizeDialog(Shell parent, ProtectionTabModel.Row row, String location, String configuration,
        AnonymizationRules rules)
    {
        super(parent);
        this.row = row;
        this.location = location;
        this.configuration = configuration;
        this.rules = rules;
        model = new RulesDialogModel(rules);
    }

    /** @return how it ended, or {@code null} when it was not started */
    Outcome outcome()
    {
        return outcome;
    }

    @Override
    protected void configureShell(Shell shell)
    {
        super.configureShell(shell);
        shell.setText(Messages.AnonymizeDialog_Title);
        // An AI must not start this through edt_dialog.
        EdtDialogs.protect(shell);
    }

    @Override
    protected Control createDialogArea(Composite parent)
    {
        Composite area = (Composite)super.createDialogArea(parent);
        Label warning = createLabel(area, NLS.bind(Messages.AnonymizeDialog_Warning, row.name()));
        warning.setFont(JFaceResources.getHeaderFont());
        warning.setForeground(area.getDisplay().getSystemColor(SWT.COLOR_RED));
        createLabel(area, NLS.bind(Messages.AnonymizeDialog_Location, location));
        createLabel(area, NLS.bind(Messages.AnonymizeDialog_What,
            new Object[] {model.ruleCount(), model.objectCount(), configuration}));
        relatedLabel = createLabel(area, Messages.AnonymizeDialog_Counting);
        createLabel(area, Messages.AnonymizeDialog_How);
        exchangeCheck = createCheck(area, Messages.AnonymizeDialog_Exchange);
        exchangeCheck.setSelection(true);
        confirmCheck = createCheck(area, NLS.bind(Messages.AnonymizeDialog_Confirm, row.name()));
        confirmCheck.addListener(SWT.Selection,
            event -> getButton(IDialogConstants.OK_ID).setEnabled(confirmCheck.getSelection()));
        bar = new ProgressBar(area, SWT.HORIZONTAL);
        bar.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        bar.setVisible(false);
        statusLabel = createLabel(area, "\n\n\n"); //$NON-NLS-1$
        countRelated();
        return area;
    }

    private static Label createLabel(Composite parent, String text)
    {
        Label label = new Label(parent, SWT.WRAP);
        label.setText(text);
        GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
        data.widthHint = WIDTH;
        label.setLayoutData(data);
        return label;
    }

    private static Button createCheck(Composite parent, String text)
    {
        Button check = new Button(parent, SWT.CHECK | SWT.WRAP);
        check.setText(text);
        GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
        data.widthHint = WIDTH;
        check.setLayoutData(data);
        return check;
    }

    @Override
    protected void createButtonsForButtonBar(Composite parent)
    {
        createButton(parent, IDialogConstants.OK_ID, Messages.AnonymizeDialog_Start, false).setEnabled(false);
        createButton(parent, IDialogConstants.CANCEL_ID, IDialogConstants.CANCEL_LABEL, true);
    }

    /** The rules may be older than the configuration, so its metadata is read again. */
    private void countRelated()
    {
        Display display = relatedLabel.getDisplay();
        reading = new Job(Messages.AnonymizeDialog_Counting)
        {
            @Override
            protected IStatus run(IProgressMonitor monitor)
            {
                String text;
                try
                {
                    model.setFacts(MetadataFactsReader.read(configuration, monitor));
                    text = NLS.bind(Messages.AnonymizeDialog_Related, model.relatedCount());
                }
                catch (RuntimeException e)
                {
                    Log.warning("Cannot count the fields without a rule: " + e.getMessage()); //$NON-NLS-1$
                    text = Messages.AnonymizeDialog_NotCounted;
                }
                show(display, relatedLabel, text);
                return Status.OK_STATUS;
            }
        };
        reading.setSystem(true);
        reading.schedule();
    }

    private static void show(Display display, Label label, String text)
    {
        if (!display.isDisposed())
        {
            display.asyncExec(() -> {
                if (!label.isDisposed())
                {
                    label.setText(text);
                }
            });
        }
    }

    @Override
    protected void okPressed()
    {
        running = true;
        boolean clearExchange = exchangeCheck.getSelection();
        exchangeCheck.setEnabled(false);
        confirmCheck.setEnabled(false);
        getButton(IDialogConstants.OK_ID).setEnabled(false);
        getButton(IDialogConstants.CANCEL_ID).setText(Messages.AnonymizeDialog_Stop);
        bar.setVisible(true);
        Display display = getShell().getDisplay();
        Job job = new Job(NLS.bind(Messages.AnonymizeDialog_Running, row.name()))
        {
            @Override
            protected IStatus run(IProgressMonitor monitor)
            {
                Outcome result;
                try
                {
                    result = InfobaseAnonymizer.run(row.address(), rules, clearExchange,
                        step -> display.asyncExec(() -> showProgress(step)), () -> stopping || monitor.isCanceled());
                }
                catch (InterruptedException e)
                {
                    Thread.currentThread().interrupt();
                    return Status.CANCEL_STATUS;
                }
                display.asyncExec(() -> finish(result));
                return Status.OK_STATUS;
            }
        };
        job.schedule();
    }

    private void showProgress(Progress step)
    {
        if (bar.isDisposed() || stopping)
        {
            return;
        }
        bar.setMaximum(Math.max(1, step.total()));
        bar.setSelection(step.done());
        statusLabel.setText(switch (step.phase())
        {
            case STARTING -> Messages.AnonymizeDialog_Starting;
            case CLEARING_LOG -> Messages.AnonymizeDialog_ClearingLog;
            case CHANGING -> NLS.bind(Messages.AnonymizeDialog_Changing,
                new Object[] {step.done(), step.total(), step.object()});
        });
    }

    private void finish(Outcome result)
    {
        outcome = result;
        running = false;
        if (bar.isDisposed())
        {
            return;
        }
        bar.setVisible(false);
        statusLabel.setText(describe(result));
        statusLabel.setForeground(result.state() == State.DONE ? null
            : statusLabel.getDisplay().getSystemColor(SWT.COLOR_DARK_RED));
        getButton(IDialogConstants.CANCEL_ID).setText(IDialogConstants.CLOSE_LABEL);
        getButton(IDialogConstants.CANCEL_ID).setEnabled(true);
        getShell().layout(true, true);
        getShell().setSize(getShell().computeSize(SWT.DEFAULT, SWT.DEFAULT));
    }

    static String describe(Outcome result)
    {
        String text = switch (result.state())
        {
            case DONE -> NLS.bind(Messages.AnonymizeDialog_Done, result.changed());
            case STOPPED -> Messages.AnonymizeDialog_Stopped;
            case FAILED -> NLS.bind(Messages.AnonymizeDialog_Failed, result.error());
            case CLOSED -> Messages.AnonymizeDialog_Closed;
            case LOG_KEPT -> NLS.bind(Messages.AnonymizeDialog_LogKept, result.error());
        };
        if (result.merged() > 0)
        {
            text += '\n' + NLS.bind(Messages.AnonymizeDialog_Merged, result.merged());
        }
        if (!result.missing().isEmpty())
        {
            int count = result.missing().size();
            text += '\n' + NLS.bind(Messages.AnonymizeDialog_Missing, count,
                String.join(", ", result.missing().subList(0, Math.min(count, SHOWN_MISSING))) //$NON-NLS-1$
                    + (count > SHOWN_MISSING ? ", ..." : "")); //$NON-NLS-1$ //$NON-NLS-2$
        }
        return text;
    }

    /** While it runs, Cancel and the cross only ask it to stop: the window tells how it ended. */
    @Override
    protected void cancelPressed()
    {
        if (running)
        {
            stopping = true;
            getButton(IDialogConstants.CANCEL_ID).setEnabled(false);
            statusLabel.setText(Messages.AnonymizeDialog_Stopping);
            return;
        }
        super.cancelPressed();
    }

    @Override
    protected void handleShellCloseEvent()
    {
        cancelPressed();
    }

    @Override
    public boolean close()
    {
        if (reading != null)
        {
            reading.cancel();
        }
        return super.close();
    }
}
