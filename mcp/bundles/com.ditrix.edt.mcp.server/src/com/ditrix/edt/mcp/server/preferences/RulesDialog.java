// SPDX-License-Identifier: AGPL-3.0-or-later
// Copyright (C) 2026 Kinash Dmitry
package com.ditrix.edt.mcp.server.preferences;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.jface.viewers.TreeViewerColumn;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import com.ditrix.edt.mcp.server.host.Log;
import com.ditrix.edt.mcp.server.preferences.RulesDialogModel.FieldRow;
import com.ditrix.edt.mcp.server.preferences.RulesDialogModel.ObjectRow;
import com.ditrix.edt.mcp.server.preferences.RulesDialogModel.View;
import com.ditrix.edt.mcp.server.utils.EdtDialogs;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Action;
import com.ditrix.edt.mcp.server.utils.protection.AnonymizationRules.Rule;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFacts;
import com.ditrix.edt.mcp.server.utils.protection.MetadataFactsReader;

/** The rules of anonymization of a configuration: a draft drawn from its metadata and a table to correct it. */
final class RulesDialog extends Dialog
{
    /** The order of the choices in the action list; the first one takes the rule away. */
    private static final List<Action> ACTIONS = List.of(Action.TEMPLATE, Action.CLEAR, Action.KEEP, Action.DELETE);

    /** A search that finds no more objects than this shows their fields at once. */
    private static final int FEW_OBJECTS = 20;

    private final List<String> projects;
    private final Map<String, RulesDialogModel> models = new LinkedHashMap<>();
    private String project;
    private RulesDialogModel model;
    private Job reading;

    private Combo projectCombo;
    private Combo viewCombo;
    private Text filterText;
    private Button subjectsButton;
    private Button proposeButton;
    private TreeViewer tree;
    private Combo actionCombo;
    private Text templateText;
    private Combo numberCombo;
    private Button setButton;
    private Label messageLabel;
    private Label countLabel;

    /**
     * @param projects the open configuration projects, not empty
     * @param project the one to show first
     */
    RulesDialog(Shell parent, List<String> projects, String project)
    {
        super(parent);
        this.projects = projects;
        this.project = projects.contains(project) ? project : projects.get(0);
        setShellStyle(getShellStyle() | SWT.RESIZE | SWT.MAX);
    }

    @Override
    protected void configureShell(Shell shell)
    {
        super.configureShell(shell);
        shell.setText(Messages.RulesDialog_Title);
        // Only the user decides what is hidden from the AI.
        EdtDialogs.protect(shell);
    }

    @Override
    protected Point getInitialSize()
    {
        return new Point(960, 720);
    }

    @Override
    protected Control createDialogArea(Composite parent)
    {
        Composite area = (Composite)super.createDialogArea(parent);
        createHeader(area);
        createTree(area);
        createEditor(area);
        messageLabel = createLabel(area, ""); //$NON-NLS-1$
        countLabel = createLabel(area, ""); //$NON-NLS-1$
        return area;
    }

    @Override
    public void create()
    {
        super.create();
        show(project);
    }

    private static Label createLabel(Composite parent, String text)
    {
        Label label = new Label(parent, SWT.WRAP);
        label.setText(text);
        GridData data = new GridData(SWT.FILL, SWT.CENTER, true, false);
        data.widthHint = 600;
        label.setLayoutData(data);
        return label;
    }

    private static Composite createRow(Composite parent, int columns)
    {
        Composite row = new Composite(parent, SWT.NONE);
        GridLayout layout = new GridLayout(columns, false);
        layout.marginWidth = 0;
        layout.marginHeight = 0;
        row.setLayout(layout);
        row.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        return row;
    }

    private void createHeader(Composite area)
    {
        createLabel(area, Messages.RulesDialog_Description);
        Composite row = createRow(area, 7);
        new Label(row, SWT.NONE).setText(Messages.RulesDialog_Project);
        projectCombo = new Combo(row, SWT.READ_ONLY);
        projectCombo.setItems(projects.toArray(String[]::new));
        projectCombo.select(projects.indexOf(project));
        projectCombo.addListener(SWT.Selection, event -> show(projectCombo.getText()));
        subjectsButton = new Button(row, SWT.PUSH);
        subjectsButton.setText(Messages.RulesDialog_Subjects);
        subjectsButton.addListener(SWT.Selection, event -> chooseSubjects());
        new Label(row, SWT.NONE).setText(Messages.RulesDialog_Show);
        viewCombo = new Combo(row, SWT.READ_ONLY);
        viewCombo.setItems(Messages.RulesDialog_ShowRules, Messages.RulesDialog_ShowRelated, Messages.RulesDialog_ShowAll);
        viewCombo.select(0);
        viewCombo.addListener(SWT.Selection, event -> refresh());
        filterText = new Text(row, SWT.SEARCH | SWT.ICON_SEARCH | SWT.ICON_CANCEL);
        filterText.setMessage(Messages.RulesDialog_Filter);
        filterText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        filterText.addModifyListener(event -> refresh());
        proposeButton = new Button(row, SWT.PUSH);
        proposeButton.setText(Messages.RulesDialog_Propose);
        proposeButton.addListener(SWT.Selection, event -> {
            int added = model.addProposals();
            refresh();
            messageLabel.setText(NLS.bind(Messages.RulesDialog_Proposed, added));
        });
    }

    private void chooseSubjects()
    {
        SubjectsDialog dialog = new SubjectsDialog(getShell(), model.catalogs(), model.subjects());
        if (dialog.open() == Window.OK)
        {
            int added = model.setSubjects(dialog.marked());
            refresh();
            messageLabel.setText(NLS.bind(Messages.RulesDialog_Proposed, added));
        }
    }

    private void createTree(Composite area)
    {
        tree = new TreeViewer(area, SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI);
        tree.setUseHashlookup(true);
        tree.getTree().setHeaderVisible(true);
        tree.getTree().setLinesVisible(true);
        tree.getTree().setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        tree.setContentProvider(new RowProvider());
        createColumn(Messages.RulesDialog_ColumnField, 400, element -> element instanceof ObjectRow object ? object.fqn()
            : AnonymizationRules.RECORDS.equals(((FieldRow)element).key()) ? Messages.RulesDialog_Records
                : ((FieldRow)element).key());
        createColumn(Messages.RulesDialog_ColumnValue, 290, this::newValue);
        createColumn(Messages.RulesDialog_ColumnNumber, 150, element -> {
            Rule rule = element instanceof FieldRow field ? model.rule(field) : null;
            return rule == null || rule.numberOf() == null ? "" : rule.numberOf(); //$NON-NLS-1$
        });
        createColumn(Messages.RulesDialog_ColumnLength, 70,
            element -> element instanceof FieldRow field && field.length() > 0 ? String.valueOf(field.length()) : ""); //$NON-NLS-1$
        tree.addSelectionChangedListener(event -> showSelected());
    }

    private void createColumn(String title, int width, Function<Object, String> text)
    {
        TreeViewerColumn column = new TreeViewerColumn(tree, SWT.LEFT);
        column.getColumn().setText(title);
        column.getColumn().setWidth(width);
        column.setLabelProvider(new ColumnLabelProvider()
        {
            @Override
            public String getText(Object element)
            {
                return text.apply(element);
            }

            @Override
            public Color getForeground(Object element)
            {
                if (element instanceof FieldRow field)
                {
                    return field.missing() ? Display.getCurrent().getSystemColor(SWT.COLOR_DARK_RED) : null;
                }
                return text.apply(element).equals(((ObjectRow)element).fqn()) ? null
                    : Display.getCurrent().getSystemColor(SWT.COLOR_DARK_GRAY);
            }
        });
    }

    private String newValue(Object element)
    {
        if (!(element instanceof FieldRow field))
        {
            return NLS.bind(Messages.RulesDialog_FieldCount, ((ObjectRow)element).fields().size());
        }
        if (field.missing())
        {
            return Messages.RulesDialog_Missing;
        }
        Rule rule = model.rule(field);
        if (rule == null)
        {
            return ""; //$NON-NLS-1$
        }
        return switch (rule.action())
        {
            case TEMPLATE -> rule.template();
            case CLEAR -> Messages.RulesDialog_ValueClear;
            case KEEP -> Messages.RulesDialog_ValueKeep;
            case DELETE -> Messages.RulesDialog_ValueDelete;
        };
    }

    private void createEditor(Composite area)
    {
        Composite row = createRow(area, 7);
        new Label(row, SWT.NONE).setText(Messages.RulesDialog_Action);
        actionCombo = new Combo(row, SWT.READ_ONLY);
        actionCombo.setItems(Messages.RulesDialog_ActionNone, Messages.RulesDialog_ActionTemplate,
            Messages.RulesDialog_ActionClear, Messages.RulesDialog_ActionKeep, Messages.RulesDialog_ActionDelete);
        actionCombo.select(1);
        actionCombo.addListener(SWT.Selection, event -> updateButtons());
        templateText = new Text(row, SWT.BORDER);
        templateText.setMessage(Messages.RulesDialog_TemplateHint);
        templateText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        new Label(row, SWT.NONE).setText(Messages.RulesDialog_Number);
        numberCombo = new Combo(row, SWT.READ_ONLY);
        numberCombo.setItems(Messages.RulesDialog_NumberByType, Messages.RulesDialog_NumberOwn);
        numberCombo.select(0);
        GridData numberData = new GridData(SWT.FILL, SWT.CENTER, false, false);
        numberData.widthHint = 150;
        numberCombo.setLayoutData(numberData);
        setButton = new Button(row, SWT.PUSH);
        setButton.setText(Messages.RulesDialog_Set);
        setButton.addListener(SWT.Selection, event -> setRule());
    }

    /** Shows the rules of a project; what was changed for another one waits for OK. */
    private void show(String name)
    {
        project = name;
        messageLabel.setText(""); //$NON-NLS-1$
        model = models.computeIfAbsent(name, this::load);
        refresh();
        if (!model.isReady())
        {
            read(name, model);
        }
    }

    private RulesDialogModel load(String name)
    {
        try
        {
            return new RulesDialogModel(AnonymizationRules.load(name));
        }
        catch (IOException e)
        {
            Log.warning("Cannot read the anonymization rules: " + e.getMessage()); //$NON-NLS-1$
            messageLabel.setText(NLS.bind(Messages.RulesDialog_Unreadable, e.getMessage()));
            return new RulesDialogModel(null);
        }
    }

    private void read(String name, RulesDialogModel target)
    {
        if (reading != null)
        {
            reading.cancel();
        }
        Display display = getShell().getDisplay();
        reading = new Job(NLS.bind(Messages.RulesDialog_Reading, name))
        {
            @Override
            protected IStatus run(IProgressMonitor monitor)
            {
                try
                {
                    MetadataFacts facts = MetadataFactsReader.read(name, monitor);
                    later(display, () -> {
                        target.setFacts(facts);
                        refresh();
                    });
                }
                catch (OperationCanceledException e)
                {
                    return Status.CANCEL_STATUS;
                }
                catch (RuntimeException e)
                {
                    Log.warning("Cannot read the metadata of " + name + ": " + e.getMessage()); //$NON-NLS-1$ //$NON-NLS-2$
                    later(display, () -> messageLabel.setText(NLS.bind(Messages.RulesDialog_NotRead, name)));
                }
                return Status.OK_STATUS;
            }
        };
        reading.schedule();
    }

    private void later(Display display, Runnable action)
    {
        if (!display.isDisposed())
        {
            display.asyncExec(() -> {
                if (getShell() != null && !getShell().isDisposed())
                {
                    action.run();
                }
            });
        }
    }

    private void refresh()
    {
        Object[] expanded = tree.getExpandedElements();
        IStructuredSelection selection = tree.getStructuredSelection();
        List<ObjectRow> rows = model.rows(View.values()[viewCombo.getSelectionIndex()], filterText.getText());
        tree.getTree().setRedraw(false);
        tree.setInput(rows);
        Set<String> open = new LinkedHashSet<>();
        for (Object element : expanded)
        {
            open.add(((ObjectRow)element).fqn());
        }
        boolean few = !filterText.getText().isBlank() && rows.size() <= FEW_OBJECTS;
        tree.setExpandedElements(rows.stream().filter(row -> few || open.contains(row.fqn())).toArray());
        tree.setSelection(selection);
        tree.getTree().setRedraw(true);
        countLabel.setText(model.isReady() ? counts() : NLS.bind(Messages.RulesDialog_Reading, project));
        updateButtons();
    }

    private String counts()
    {
        String text = NLS.bind(Messages.RulesDialog_Counts,
            new Object[] {model.ruleCount(), model.objectCount(), model.relatedCount()});
        if (model.subjects().isEmpty())
        {
            text = Messages.RulesDialog_NoSubjects + ' ' + text;
        }
        int missing = model.missingCount();
        return missing == 0 ? text : text + ' ' + NLS.bind(Messages.RulesDialog_MissingCount, missing);
    }

    private void showSelected()
    {
        IStructuredSelection selection = tree.getStructuredSelection();
        showNumberFields();
        if (selection.size() == 1 && selection.getFirstElement() instanceof FieldRow field)
        {
            Rule rule = model.rule(field);
            actionCombo.select(rule == null ? 0 : ACTIONS.indexOf(rule.action()) + 1);
            templateText.setText(rule == null || rule.template() == null ? "" : rule.template()); //$NON-NLS-1$
        }
        else
        {
            templateText.setText(""); //$NON-NLS-1$
        }
        messageLabel.setText(""); //$NON-NLS-1$
        updateButtons();
    }

    /** Offers the references next to the selected fields; for one field its present choice is shown. */
    private void showNumberFields()
    {
        Set<FieldRow> selected = selectedFields();
        List<String> items = new ArrayList<>(List.of(Messages.RulesDialog_NumberByType, Messages.RulesDialog_NumberOwn));
        items.addAll(model.numberFields(selected));
        numberCombo.setItems(items.toArray(String[]::new));
        Rule rule = selected.size() == 1 ? model.rule(selected.iterator().next()) : null;
        numberCombo.select(rule == null || rule.action() != Action.TEMPLATE ? 0
            : rule.numberOf() == null ? 1 : Math.max(0, items.indexOf(rule.numberOf())));
    }

    /** @return {@code null} to choose by the types, empty for the number of the record itself, or a field */
    private String numberOf()
    {
        int index = numberCombo.getSelectionIndex();
        return index <= 0 ? null : index == 1 ? "" : numberCombo.getText(); //$NON-NLS-1$
    }

    private Set<FieldRow> selectedFields()
    {
        Set<FieldRow> fields = new LinkedHashSet<>();
        for (Object element : tree.getStructuredSelection())
        {
            if (element instanceof ObjectRow object)
            {
                fields.addAll(object.fields());
            }
            else
            {
                fields.add((FieldRow)element);
            }
        }
        return fields;
    }

    private Action action()
    {
        int index = actionCombo.getSelectionIndex();
        return index == 0 ? null : ACTIONS.get(index - 1);
    }

    private void updateButtons()
    {
        proposeButton.setEnabled(model.isReady());
        subjectsButton.setEnabled(model.isReady());
        numberCombo.setEnabled(action() == Action.TEMPLATE);
        templateText.setEnabled(action() == Action.TEMPLATE);
        setButton.setEnabled(model.isReady() && !tree.getStructuredSelection().isEmpty());
        if (getButton(IDialogConstants.OK_ID) != null)
        {
            getButton(IDialogConstants.OK_ID).setEnabled(models.values().stream().anyMatch(RulesDialogModel::isChanged));
        }
    }

    /** Applies the chosen action; an object stands for its fields that are shown. */
    private void setRule()
    {
        Set<FieldRow> fields = selectedFields();
        Set<String> objects = new LinkedHashSet<>();
        fields.forEach(field -> objects.add(field.fqn()));
        RulesDialogModel.Problem problem = action() == Action.DELETE ? model.deleteRecords(objects)
            : model.set(fields, action(), templateText.getText().strip(), numberOf());
        if (problem == RulesDialogModel.Problem.NONE)
        {
            refresh();
        }
        messageLabel.setText(switch (problem)
        {
            case NONE -> ""; //$NON-NLS-1$
            case NO_DIGITS -> Messages.RulesDialog_NoDigits;
            case TOO_LONG -> Messages.RulesDialog_TooLong;
            case NOT_A_REGISTER -> Messages.RulesDialog_NotARegister;
        });
    }

    @Override
    protected void okPressed()
    {
        for (Map.Entry<String, RulesDialogModel> entry : models.entrySet())
        {
            if (entry.getValue().isChanged())
            {
                try
                {
                    entry.getValue().toRules().save(entry.getKey());
                }
                catch (IOException e)
                {
                    MessageDialog.openError(getShell(), Messages.RulesDialog_Title,
                        NLS.bind(Messages.RulesDialog_NotSaved, entry.getKey(), e.getMessage()));
                    return;
                }
            }
        }
        super.okPressed();
    }

    @Override
    protected void cancelPressed()
    {
        if (models.values().stream().noneMatch(RulesDialogModel::isChanged)
            || MessageDialog.openQuestion(getShell(), Messages.RulesDialog_Title, Messages.RulesDialog_Discard))
        {
            super.cancelPressed();
        }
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

    /** Objects at the top, their fields below. */
    private static final class RowProvider implements ITreeContentProvider
    {
        @Override
        public Object[] getElements(Object input)
        {
            return ((List<?>)input).toArray();
        }

        @Override
        public Object[] getChildren(Object element)
        {
            return element instanceof ObjectRow object ? object.fields().toArray() : new Object[0];
        }

        @Override
        public Object getParent(Object element)
        {
            return null;
        }

        @Override
        public boolean hasChildren(Object element)
        {
            return element instanceof ObjectRow;
        }
    }
}
