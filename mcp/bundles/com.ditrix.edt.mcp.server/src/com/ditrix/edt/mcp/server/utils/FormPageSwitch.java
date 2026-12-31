/**
 * Copyright (c) 2025 DitriX
 */
package com.ditrix.edt.mcp.server.utils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.swt.graphics.ImageData;

import com.ditrix.edt.mcp.server.host.Log;
import com._1c.g5.v8.dt.form.model.Form;
import com._1c.g5.v8.dt.form.model.FormGroup;
import com._1c.g5.v8.dt.form.model.FormItem;
import com._1c.g5.v8.dt.form.model.ManagedFormGroupType;
import com.ditrix.edt.mcp.server.utils.EditorScreenshotHelper.RenderOutcome;
import com.ditrix.edt.mcp.server.utils.EditorScreenshotHelper.ShowElementTarget;
import com.ditrix.edt.mcp.server.utils.EditorScreenshotHelper.SyncRender;

/**
 * A capture-scoped page switch in an open form editor (native render): brings the page holding an
 * element into view for one capture, then puts the editor back as far as EDT allows. Create it with
 * {@link #prepare} before anything is rendered, call {@link #show()} inside a {@code try}, capture with
 * no event pumping after it, and call {@link #restore()} in the {@code finally}. UI thread only.
 *
 * <p>EDT keeps no readable page state per Pages group (a render takes only select-by-id ids), so the
 * restore re-selects the editor's last domain selection, as
 * {@code FormWysiwygRepresentation.refreshSelection} does, and compares the image with the one from
 * before the switch. Since EDT 2026.2.2 a full render keeps the switched page, so when the images differ
 * the pages of the enclosing groups are selected one by one until the image is the earlier one again.</p>
 */
public final class FormPageSwitch
{
    private static final String ELEMENT = "Element '"; //$NON-NLS-1$

    private static final String LAST_DOMAIN_SELECTION_FIELD = "lastDomainSelection"; //$NON-NLS-1$
    private static final int SWITCH_TIMEOUT_MS = 10000;

    private final Object representation;
    private final ShowElementTarget target;
    private final int[] previousSelection;
    /** The pages a restore may have to select, see {@link #enclosingPages}. */
    private final List<Integer> pages;
    /** A copy of the image before the switch, or {@code null} when there is nothing to compare with. */
    private final ImageData previousImage;
    private final long deadline;
    private final Runnable pump;
    /** Whether a render of ours may have changed the editor (a throw counts). */
    private boolean touched;
    private boolean restoreDone;

    private FormPageSwitch(Object representation, ShowElementTarget target, int[] previousSelection,
        long deadline, Runnable pump)
    {
        this.representation = representation;
        this.target = target;
        this.previousSelection = previousSelection;
        this.pages = enclosingPages(target.getItem());
        // A copy: the native render may write the next image into the same instance.
        ImageData image = pages.isEmpty() ? null : EditorScreenshotHelper.readFormImageData(representation);
        this.previousImage = image == null ? null : (ImageData)image.clone();
        this.deadline = deadline;
        this.pump = pump;
    }

    /**
     * Records the editor's last domain selection and current image, which the restore brings back; renders
     * nothing.
     *
     * @param representation the {@code FormWysiwygRepresentation} instance
     * @param target the element resolved by {@link EditorScreenshotHelper#resolveShowElement}
     * @return the switch, not yet shown
     */
    public static FormPageSwitch prepare(Object representation, ShowElementTarget target)
    {
        return prepare(representation, target, SWITCH_TIMEOUT_MS, EditorScreenshotHelper::processCurrentEvents);
    }

    /**
     * @param timeoutMs budget shared by the switch and the restore
     * @param pump drains the event loop while a render waits for the form model
     */
    static FormPageSwitch prepare(Object representation, ShowElementTarget target, int timeoutMs, Runnable pump)
    {
        return new FormPageSwitch(representation, target, selectedIds(representation),
            System.currentTimeMillis() + timeoutMs, pump);
    }

    /**
     * Shows the page holding the element: every Pages group enclosing it switches to the page holding
     * it, and the selection frame is then dropped so it is not painted into the image. An element
     * outside every Pages group is visible on the current pages, so nothing is rendered for it.
     *
     * @return {@code null} when the page holding the element is in the render buffer, else why not
     */
    public String show()
    {
        if (!target.isOnPage())
        {
            return null;
        }
        boolean completed = false;
        try
        {
            String error = switchPages();
            completed = true;
            return error;
        }
        catch (RuntimeException e)
        {
            Log.error("Could not show form element '" + target.getName() + "'", e); //$NON-NLS-1$ //$NON-NLS-2$
            return ELEMENT + target.getName() + "' could not be shown: the form editor threw while it " //$NON-NLS-1$
                + "was re-rendered; the EDT log has the cause."; //$NON-NLS-1$
        }
        finally
        {
            if (!completed)
            {
                touched = true;
            }
        }
    }

    /** @return whether a render of this switch may have changed the editor, so a restore is due */
    public boolean isTouched()
    {
        return touched;
    }

    private String switchPages()
    {
        // A full render selecting the element switches its Pages groups (update-only would reuse
        // HippoLayoutService's singleton layout cache, which may hold another editor's form). The
        // frame clear and the caller's capture follow with no event pumping: another editor rendering
        // in between rebinds the shared NativeRenderService window, which makes EDT turn the
        // update-only clear into a full render and bring the default pages back.
        SyncRender select = render(new int[] { target.getItemId() }, false);
        if (select.outcome != RenderOutcome.RENDERED)
        {
            if (select.outcome == RenderOutcome.NOT_READY)
            {
                return "The form model is still loading, so element '" + target.getName() //$NON-NLS-1$
                    + "' could not be shown. Try again."; //$NON-NLS-1$
            }
            return ELEMENT + target.getName() + "' could not be shown: " + cause(select.outcome) + "."; //$NON-NLS-1$ //$NON-NLS-2$
        }
        // Update-only with an empty selection keeps the switched pages and drops the frame.
        SyncRender clear = EditorScreenshotHelper.renderRequestedFormSynchronously(representation, new int[0], true);
        if (clear.outcome != RenderOutcome.RENDERED)
        {
            return ELEMENT + target.getName() + "' was shown, but the selection frame could not be " //$NON-NLS-1$
                + "cleared from the image (" + cause(clear.outcome) + "). Try again."; //$NON-NLS-1$ //$NON-NLS-2$
        }
        return null;
    }

    /** One synchronous render, retried (pumping) while the form model loads, in the shared budget. */
    private SyncRender render(int[] ids, boolean updateOnly)
    {
        SyncRender result = EditorScreenshotHelper.renderSyncUntilRendered(representation, ids, updateOnly,
            deadline, pump);
        if (result.outcome == RenderOutcome.RENDERED || result.outcome == RenderOutcome.FAILED)
        {
            touched = true;
        }
        return result;
    }

    /**
     * Puts the editor back, once and only if a render of this switch may have changed it: one full
     * render selecting the editor's last domain selection, which re-opens the pages enclosing it; with
     * nothing selected the empty selection brings the default pages. A plain update render is not enough:
     * on Linux it keeps the pages of the last selection. If the image then still differs from the one before
     * the switch, the earlier page is found by {@link #reopenPreviousPage()}. Best effort: a nested Pages
     * group on a page that was not shown is left on its first page.
     *
     * @return {@code null} when nothing needed restoring or the render ran, else the error
     */
    public String restore()
    {
        if (!touched || restoreDone)
        {
            return null;
        }
        restoreDone = true;
        String cause;
        try
        {
            SyncRender restore = render(previousSelection, false);
            if (restore.outcome == RenderOutcome.RENDERED && !showsPreviousImage())
            {
                restore = reopenPreviousPage();
            }
            if (restore.outcome == RenderOutcome.RENDERED)
            {
                return null;
            }
            Log.warning("Could not restore the form editor after a showElement capture: " //$NON-NLS-1$
                + restore.outcome);
            cause = cause(restore.outcome);
        }
        catch (RuntimeException e)
        {
            Log.error("Could not restore the form editor after showing '" + target.getName() + "'", e); //$NON-NLS-1$ //$NON-NLS-2$
            cause = "the form editor threw while it was re-rendered; the EDT log has the cause"; //$NON-NLS-1$
        }
        return "The form editor could not be returned to the page it showed before the capture (" + cause //$NON-NLS-1$
            + "), so it may still show the page holding element '" + target.getName() //$NON-NLS-1$
            + "', and a later capture without showElement may return that page. Call with " //$NON-NLS-1$
            + "showElement naming an element of the wanted page to open it."; //$NON-NLS-1$
    }

    /**
     * Selects the pages of the groups enclosing the target one by one until the editor shows the image from
     * before the switch. When no page gives it, the first page of the outermost group stays open.
     *
     * @return the last render
     */
    private SyncRender reopenPreviousPage()
    {
        SyncRender last = null;
        for (Integer page : pages)
        {
            if (last != null && System.currentTimeMillis() >= deadline)
            {
                break;
            }
            last = selectPage(page.intValue());
            if (last.outcome != RenderOutcome.RENDERED || showsPreviousImage())
            {
                return last;
            }
        }
        Log.warning("No page of the form gives the image from before the showElement capture; " //$NON-NLS-1$
            + "the first page is left open"); //$NON-NLS-1$
        return selectPage(firstPage(outermostPagesGroup(target.getItem())));
    }

    /** Opens the page, then repeats the editor's own selection (or drops the frame) without a page change. */
    private SyncRender selectPage(int pageId)
    {
        SyncRender opened = render(new int[] { pageId }, false);
        return opened.outcome == RenderOutcome.RENDERED ? render(previousSelection, true) : opened;
    }

    /** @return whether the editor shows the image from before the switch; {@code true} if there is none */
    private boolean showsPreviousImage()
    {
        if (previousImage == null)
        {
            return true;
        }
        ImageData current = EditorScreenshotHelper.readFormImageData(representation);
        return current != null && current.width == previousImage.width && current.height == previousImage.height
            && current.depth == previousImage.depth && Arrays.equals(current.data, previousImage.data)
            && Arrays.equals(current.alphaData, previousImage.alphaData);
    }

    /**
     * The ids of the pages of every Pages group enclosing the item, the innermost group first. The first
     * page, the likely one, leads in the outermost group and closes the list of an inner group: an inner
     * group none of whose pages matched is then left on it.
     */
    static List<Integer> enclosingPages(FormItem item)
    {
        List<Integer> result = new ArrayList<>();
        FormGroup outermost = outermostPagesGroup(item);
        for (EObject container = item; container != null; container = container.eContainer())
        {
            if (container != item && isPagesGroup(container))
            {
                List<Integer> ids = new ArrayList<>();
                ((FormGroup)container).getItems().forEach(page -> ids.add(Integer.valueOf(page.getId())));
                if (container != outermost)
                {
                    Collections.rotate(ids, -1);
                }
                result.addAll(ids);
            }
        }
        return result;
    }

    private static FormGroup outermostPagesGroup(FormItem item)
    {
        FormGroup result = null;
        for (EObject container = item; container != null; container = container.eContainer())
        {
            if (container != item && isPagesGroup(container))
            {
                result = (FormGroup)container;
            }
        }
        return result;
    }

    private static boolean isPagesGroup(EObject object)
    {
        return object instanceof FormGroup group && group.getType() == ManagedFormGroupType.PAGES;
    }

    private static int firstPage(FormGroup pagesGroup)
    {
        return pagesGroup.getItems().get(0).getId();
    }

    private static String cause(RenderOutcome outcome)
    {
        switch (outcome)
        {
        case NOT_READY:
            return "the form model is still loading"; //$NON-NLS-1$
        case FAILED:
            return "the platform's synchronous form render failed; the EDT log has the cause"; //$NON-NLS-1$
        default:
            return "the platform's synchronous form render could not be driven; the EDT log has the cause"; //$NON-NLS-1$
        }
    }

    /**
     * The ids of the editor's last domain selection, built the way
     * {@code FormWysiwygRepresentation.manageSelectionFromFormElement} builds them: {@code 0} for the
     * form itself, the item id for a form item.
     */
    static int[] selectedIds(Object representation)
    {
        Object selection;
        try
        {
            selection = ReflectionUtils.getFieldValue(representation, LAST_DOMAIN_SELECTION_FIELD);
        }
        catch (Exception e)
        {
            return new int[0];
        }
        if (!(selection instanceof IStructuredSelection structured))
        {
            return new int[0];
        }
        List<Integer> ids = new ArrayList<>();
        for (Object element : structured.toArray())
        {
            if (element instanceof Form)
            {
                ids.add(Integer.valueOf(0));
            }
            else if (element instanceof FormItem item)
            {
                ids.add(Integer.valueOf(item.getId()));
            }
        }
        int[] result = new int[ids.size()];
        for (int i = 0; i < result.length; i++)
        {
            result[i] = ids.get(i).intValue();
        }
        return result;
    }
}
