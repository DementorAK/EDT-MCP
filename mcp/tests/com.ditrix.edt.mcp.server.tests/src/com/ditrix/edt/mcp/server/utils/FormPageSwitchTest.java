/**
 * MCP Server for EDT - Tests
 * Copyright (C) 2025 DitriX (https://github.com/DitriXNew)
 * Licensed under AGPL-3.0-or-later
 */

package com.ditrix.edt.mcp.server.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.emf.ecore.EObject;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.junit.Test;

import com._1c.g5.v8.dt.form.model.Form;
import com._1c.g5.v8.dt.form.model.FormFactory;
import com._1c.g5.v8.dt.form.model.FormField;
import com._1c.g5.v8.dt.form.model.FormGroup;
import com._1c.g5.v8.dt.form.model.FormItem;
import com._1c.g5.v8.dt.form.model.ManagedFormGroupType;

/**
 * Tests for {@link FormPageSwitch}: the render sequence of a switch and of its restore, which renders
 * run (and which do not) when a step fails, and that no other editor can render between the switch
 * and the frame clear. The fake drives the same reflective surface of {@code FormWysiwygRepresentation}
 * the production code uses and records each render as EDT would run it; it says nothing about what
 * the native visualizer paints.
 */
public class FormPageSwitchTest
{
    private static final int SHORT_TIMEOUT_MS = 400;
    private static final int PAGE_ID = 7;

    /** Stand-in for {@code CommandInterfaceMapping}. */
    public static final class FakeMapping
    {
    }

    /** Stand-in for {@code NativeRenderEvent} with the two factories the helper calls. */
    public static final class FakeEvent
    {
        int[] selectedIds;

        public static FakeEvent buildUpdateEvent()
        {
            return new FakeEvent();
        }

        public static FakeEvent buildSelectByIdEvent(long windowHandle, int[] ids)
        {
            FakeEvent event = new FakeEvent();
            event.selectedIds = ids;
            return event;
        }
    }

    /** Controller stand-in: not ready for the first {@code notReadyRoots} calls, then for {@code readyRoots}. */
    private static final class FakeController
    {
        int notReadyRoots;
        int readyRoots = Integer.MAX_VALUE;

        @SuppressWarnings("unused") // invoked reflectively (MappingController.getMappingRoot(Class))
        Object getMappingRoot(Class<?> mappingClass)
        {
            if (notReadyRoots > 0)
            {
                notReadyRoots--;
                return null;
            }
            if (readyRoots <= 0)
            {
                return null;
            }
            readyRoots--;
            return new FakeMapping();
        }
    }

    /** Stand-in for EDT's singleton {@code NativeRenderService}: the editor window it last rendered into. */
    private static final class FakeRenderService
    {
        Object window;
    }

    /** The reflectively driven surface of {@code FormWysiwygRepresentation}, recording every render. */
    private static final class FakeEditor
    {
        @SuppressWarnings("unused") // read reflectively
        final Object form = new Object();
        final FakeController controller = new FakeController();
        Object hippoSession = new Object();
        @SuppressWarnings("unused") // read reflectively (FormPageSwitch.selectedIds)
        IStructuredSelection lastDomainSelection;
        final List<String> renders = new ArrayList<>();
        int throwOnRender = -1;
        FakeRenderService renderService = new FakeRenderService();

        @SuppressWarnings("unused") // invoked reflectively (the synchronous render body)
        private void rebuildInternal(Object renderedForm, FakeMapping mapping, FakeEvent event, boolean updateOnly)
        {
            // EDT's rebuildInternal: setWindows() reports a window change when the shared render service
            // last rendered another editor, and an update-only render then runs as a full one.
            boolean windowChanged = renderService.window != this;
            renderService.window = this;
            int index = renders.size();
            renders.add((event.selectedIds == null ? "update" : "select" + Arrays.toString(event.selectedIds)) //$NON-NLS-1$ //$NON-NLS-2$
                + (updateOnly && !windowChanged ? "/updateOnly" : "/full")); //$NON-NLS-1$ //$NON-NLS-2$
            if (index == throwOnRender)
            {
                throw new IllegalStateException("render failed"); //$NON-NLS-1$
            }
            hippoSession = new Object();
        }

        void renderOnItsOwn()
        {
            rebuildInternal(form, new FakeMapping(), FakeEvent.buildUpdateEvent(), false);
        }
    }

    private static EditorScreenshotHelper.ShowElementTarget target()
    {
        return EditorScreenshotHelper.ShowElementTarget.resolved("Delivery", PAGE_ID, true); //$NON-NLS-1$
    }

    private static FormPageSwitch prepare(Object editor, Runnable pump)
    {
        return FormPageSwitch.prepare(editor, target(), SHORT_TIMEOUT_MS, pump);
    }

    private static final Runnable NO_PUMP = () -> {
        // nothing else runs on the event loop
    };

    @Test
    public void testSwitchSelectsClearsThenRestoresTheDefaultPages()
    {
        FakeEditor editor = new FakeEditor();
        Object originalSession = editor.hippoSession;
        FormPageSwitch pageSwitch = prepare(editor, NO_PUMP);

        assertNull(pageSwitch.show());
        assertTrue(pageSwitch.isTouched());
        assertTrue(originalSession != editor.hippoSession);
        assertEquals(List.of("select[7]/full", "select[]/updateOnly"), editor.renders); //$NON-NLS-1$ //$NON-NLS-2$

        assertNull(pageSwitch.restore());
        // Nothing was selected before. An "update" render keeps the switched pages on Linux; an empty selection does not.
        assertEquals(List.of("select[7]/full", "select[]/updateOnly", "select[]/full"), editor.renders); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testRestoreReappliesTheEditorsOwnSelection()
    {
        // The user clicked the 'Totals' tab: EDT stores the page as its last domain selection.
        Form form = FormFactory.eINSTANCE.createForm();
        FormGroup totals = FormFactory.eINSTANCE.createFormGroup();
        totals.setName("Totals"); //$NON-NLS-1$
        totals.setId(12);
        totals.setType(ManagedFormGroupType.PAGE);
        FakeEditor editor = new FakeEditor();
        editor.lastDomainSelection = new StructuredSelection(new Object[] { form, totals, "not an entity" }); //$NON-NLS-1$

        FormPageSwitch pageSwitch = prepare(editor, NO_PUMP);
        pageSwitch.show();
        assertNull(pageSwitch.restore());

        // The way EDT re-applies it after its own renders: 0 for the form, the item id for the page.
        assertEquals(List.of("select[7]/full", "select[]/updateOnly", "select[0, 12]/full"), //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            editor.renders);
    }

    @Test
    public void testSelectedIdsSkipNonEntities()
    {
        FormField field = FormFactory.eINSTANCE.createFormField();
        field.setId(5);
        FakeEditor editor = new FakeEditor();
        editor.lastDomainSelection = new StructuredSelection(new Object[] { field, new Object() });
        assertEquals("[5]", Arrays.toString(FormPageSwitch.selectedIds(editor))); //$NON-NLS-1$

        editor.lastDomainSelection = null;
        assertEquals(0, FormPageSwitch.selectedIds(editor).length);
    }

    @Test
    public void testAnotherEditorCannotRenderBetweenTheSelectAndTheFrameClear()
    {
        // Editor B renders whenever the event loop is pumped. Had it rendered after A's select, the
        // shared render service would be bound to B's window and EDT would run A's update-only frame
        // clear as a full render, bringing A's default pages back.
        FakeRenderService shared = new FakeRenderService();
        FakeEditor a = new FakeEditor();
        FakeEditor b = new FakeEditor();
        a.renderService = shared;
        b.renderService = shared;
        a.controller.notReadyRoots = 1; // A's model is still loading once, so the loop waits (and pumps)
        int[] pumps = { 0 };
        Runnable pump = () -> {
            pumps[0]++;
            b.renderOnItsOwn();
        };

        assertNull(prepare(a, pump).show());

        assertEquals("the event loop runs only while A waits for its model", 1, pumps[0]); //$NON-NLS-1$
        assertEquals(List.of("update/full"), b.renders); //$NON-NLS-1$
        assertEquals("A's frame clear stays update-only", //$NON-NLS-1$
            List.of("select[7]/full", "select[]/updateOnly"), a.renders); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testElementOutsideEveryPagesGroupRendersNothing()
    {
        // The editor may show a non-default tab; a header outside every Pages group is visible on it, so
        // nothing is rendered and that tab stays.
        FakeEditor editor = new FakeEditor();
        FormPageSwitch pageSwitch = FormPageSwitch.prepare(editor,
            EditorScreenshotHelper.ShowElementTarget.resolved("Header", 9, false), SHORT_TIMEOUT_MS, NO_PUMP); //$NON-NLS-1$

        assertNull(pageSwitch.show());
        assertFalse(pageSwitch.isTouched());
        assertNull(pageSwitch.restore());
        assertTrue(editor.renders.isEmpty());
    }

    @Test
    public void testFailedFirstRenderSwitchesNothingAndRestoresNothing()
    {
        FakeEditor editor = new FakeEditor();
        editor.controller.readyRoots = 0; // the mapping root never becomes ready

        FormPageSwitch pageSwitch = prepare(editor, NO_PUMP);
        String error = pageSwitch.show();

        assertNotNull(error);
        assertTrue(error, error.contains("still loading")); //$NON-NLS-1$
        assertFalse(error, error.contains("-D")); //$NON-NLS-1$
        assertFalse(pageSwitch.isTouched());
        assertNull("nothing was switched, so there is nothing to restore", pageSwitch.restore()); //$NON-NLS-1$
        assertTrue("no render may run for a switch that never started", editor.renders.isEmpty()); //$NON-NLS-1$
    }

    @Test
    public void testUnreachableHooksNameTheRealCause()
    {
        // No synchronous render hooks at all (another EDT build): no flag advice, nothing to restore.
        FormPageSwitch pageSwitch = prepare(new Object(), NO_PUMP);
        String error = pageSwitch.show();

        assertTrue(error, error.contains("could not be driven")); //$NON-NLS-1$
        assertTrue(error, error.contains("EDT log")); //$NON-NLS-1$
        assertFalse(error, error.contains("nativeFormBufferedLayoutRender")); //$NON-NLS-1$
        assertFalse(pageSwitch.isTouched());
    }

    @Test
    public void testRenderThatThrowsIsStillRestored()
    {
        FakeEditor editor = new FakeEditor();
        editor.throwOnRender = 0;

        FormPageSwitch pageSwitch = prepare(editor, NO_PUMP);
        String error = pageSwitch.show();

        assertTrue(error, error.contains("failed")); //$NON-NLS-1$
        assertTrue("a throw inside the render may have switched the page", pageSwitch.isTouched()); //$NON-NLS-1$
        assertNull(pageSwitch.restore());
        assertEquals(List.of("select[7]/full", "select[]/full"), editor.renders); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testFrameClearFailureIsReportedAndRestored()
    {
        FakeEditor editor = new FakeEditor();
        editor.throwOnRender = 1;

        FormPageSwitch pageSwitch = prepare(editor, NO_PUMP);
        String error = pageSwitch.show();

        assertTrue(error, error.contains("selection frame could not be cleared")); //$NON-NLS-1$
        assertNull(pageSwitch.restore());
        assertEquals(List.of("select[7]/full", "select[]/updateOnly", "select[]/full"), editor.renders); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
    }

    @Test
    public void testAThrowWhileWaitingForTheModelIsRestored()
    {
        // The event loop pumped while the model loads throws: whether a render ran is unknown, so the
        // switch counts as made.
        FakeEditor editor = new FakeEditor();
        editor.controller.notReadyRoots = 1;
        boolean[] thrown = { false };
        Runnable pump = () -> {
            if (!thrown[0])
            {
                thrown[0] = true;
                throw new IllegalStateException("async runnable failed"); //$NON-NLS-1$
            }
        };
        FormPageSwitch pageSwitch = prepare(editor, pump);

        String error = pageSwitch.show();
        assertNotNull(error);
        assertTrue(error, error.contains("threw")); //$NON-NLS-1$
        assertTrue(pageSwitch.isTouched());
        assertNull(pageSwitch.restore());
        assertEquals(List.of("select[]/full"), editor.renders); //$NON-NLS-1$
    }

    @Test
    public void testRestoreFailureIsReported()
    {
        FakeEditor editor = new FakeEditor();
        editor.controller.readyRoots = 2; // the switch renders, then the mapping root is gone

        FormPageSwitch pageSwitch = prepare(editor, NO_PUMP);
        assertNull(pageSwitch.show());

        String restoreError = pageSwitch.restore();
        assertNotNull(restoreError);
        assertTrue(restoreError, restoreError.contains("could not be returned to the page it showed before")); //$NON-NLS-1$
        assertTrue(restoreError, restoreError.contains("'Delivery'")); //$NON-NLS-1$
        assertTrue(restoreError, restoreError.contains("Call with showElement")); //$NON-NLS-1$
        assertNull("the restore runs once", pageSwitch.restore()); //$NON-NLS-1$
    }

    @Test
    public void testAThrowDuringTheRestoreIsReportedNotThrown()
    {
        FakeEditor editor = new FakeEditor();
        editor.controller.readyRoots = 2; // the restore waits for the model, pumping
        Runnable pump = () -> {
            throw new IllegalStateException("async runnable failed"); //$NON-NLS-1$
        };
        FormPageSwitch pageSwitch = prepare(editor, pump);
        assertNull(pageSwitch.show());

        String restoreError = pageSwitch.restore();
        assertNotNull(restoreError);
        assertTrue(restoreError, restoreError.contains("could not be returned to the page it showed before")); //$NON-NLS-1$
        assertTrue(restoreError, restoreError.contains("threw")); //$NON-NLS-1$
    }

    @Test
    public void testRestoreRunsOnce()
    {
        FakeEditor editor = new FakeEditor();
        FormPageSwitch pageSwitch = prepare(editor, NO_PUMP);
        pageSwitch.show();
        assertNull(pageSwitch.restore());
        assertNull(pageSwitch.restore());
        assertEquals(3, editor.renders.size());
    }

    @Test
    public void testRenderThatReturnsWithoutRenderingIsNotReady()
    {
        // rebuildInternal returns early (no actual form object yet) and keeps the old session: nothing
        // was rendered, so this is not a switch and not something to restore.
        FakeEarlyReturnEditor early = new FakeEarlyReturnEditor();

        FormPageSwitch pageSwitch = prepare(early, NO_PUMP);
        String error = pageSwitch.show();

        assertTrue(error, error.contains("still loading")); //$NON-NLS-1$
        assertFalse(pageSwitch.isTouched());
        assertTrue("the render was retried until the deadline", early.calls > 1); //$NON-NLS-1$
    }

    @Test
    public void testAKeptPageIsClosedByReopeningThePreviousOne()
    {
        // EDT 2026.2.2: a full render keeps the switched page, so it does not put the editor back.
        FakePagedEditor editor = new FakePagedEditor(pagesGroup(1, page(10), page(11), page(12)));
        editor.open(12);
        FormPageSwitch pageSwitch = editor.prepare(11);
        byte[] before = editor.image.data.clone();

        assertNull(pageSwitch.show());
        assertEquals(List.of(11), editor.shown());
        assertNull(pageSwitch.restore());

        assertEquals("the page the user had open, not the first one", List.of(12), editor.shown()); //$NON-NLS-1$
        assertTrue(Arrays.equals(before, editor.image.data));
        assertEquals(List.of("select[11]/full", "select[]/updateOnly", "select[]/full", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
            "select[10]/full", "select[]/updateOnly", "select[11]/full", "select[]/updateOnly", //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
            "select[12]/full", "select[]/updateOnly"), editor.renders); //$NON-NLS-1$ //$NON-NLS-2$
    }

    @Test
    public void testAnUnchangedPageNeedsNoSearch()
    {
        FakePagedEditor editor = new FakePagedEditor(pagesGroup(1, page(10), page(11)));
        editor.open(11);
        FormPageSwitch pageSwitch = editor.prepare(11);
        pageSwitch.show();
        assertNull(pageSwitch.restore());
        assertEquals(List.of(11), editor.shown());
        assertEquals(3, editor.renders.size());
    }

    @Test
    public void testTheSelectionFrameOutsideThePagesIsPutBackToo()
    {
        FakePagedEditor editor = new FakePagedEditor(pagesGroup(1, page(10), page(11)));
        editor.open(10);
        editor.lastDomainSelection = new StructuredSelection(FormFactory.eINSTANCE.createForm());
        editor.rebuildInternal(null, null, FakeEvent.buildSelectByIdEvent(0, new int[] { 0 }), true);
        byte[] before = editor.image.data.clone();
        FormPageSwitch pageSwitch = editor.prepare(11);

        pageSwitch.show();
        assertNull(pageSwitch.restore());

        assertEquals(List.of(10), editor.shown());
        assertTrue(Arrays.equals(before, editor.image.data));
    }

    @Test
    public void testNestedPagesAreReopened()
    {
        FormGroup inner = pagesGroup(2, page(20), page(21));
        FormGroup outerPage = page(11);
        outerPage.getItems().add(inner);
        FakePagedEditor editor = new FakePagedEditor(pagesGroup(1, page(10), outerPage));

        // Both groups are switched: the outer page is found, the hidden inner group is left on its first page.
        editor.open(10);
        FormPageSwitch both = editor.prepare(21);
        both.show();
        assertEquals(List.of(11, 21), editor.shown());
        assertNull(both.restore());
        assertEquals(List.of(10), editor.shown());
        assertEquals(Integer.valueOf(20), editor.current.get(inner));

        // Only the inner group is switched.
        editor.open(20);
        FormPageSwitch innerOnly = editor.prepare(21);
        innerOnly.show();
        assertNull(innerOnly.restore());
        assertEquals(List.of(11, 20), editor.shown());
    }

    @Test
    public void testAnImageNoPageGivesLeavesTheFirstPageOpen()
    {
        FakePagedEditor editor = new FakePagedEditor(pagesGroup(1, page(10), page(11)));
        editor.open(11);
        editor.image.data[0] = 99;
        FormPageSwitch pageSwitch = editor.prepare(11);
        pageSwitch.show();
        assertNull(pageSwitch.restore());
        assertEquals(List.of(10), editor.shown());
    }

    private static FormGroup page(int id)
    {
        return group(id, ManagedFormGroupType.PAGE);
    }

    private static FormGroup pagesGroup(int id, FormGroup... pages)
    {
        FormGroup result = group(id, ManagedFormGroupType.PAGES);
        result.getItems().addAll(List.of(pages));
        return result;
    }

    private static FormGroup group(int id, ManagedFormGroupType type)
    {
        FormGroup result = FormFactory.eINSTANCE.createFormGroup();
        result.setId(id);
        result.setName("Group" + id); //$NON-NLS-1$
        result.setType(type);
        return result;
    }

    /**
     * An editor of EDT 2026.2.2: a Pages group keeps its page through every render until an element of
     * another page is selected, and each render writes into the same image.
     */
    private static final class FakePagedEditor
    {
        @SuppressWarnings("unused") // read reflectively
        final Object form = new Object();
        @SuppressWarnings("unused") // read reflectively
        final FakeController controller = new FakeController();
        @SuppressWarnings("unused") // read reflectively
        Object hippoSession = new Object();
        @SuppressWarnings("unused") // read reflectively
        IStructuredSelection lastDomainSelection;
        final List<String> renders = new ArrayList<>();
        final ImageData image = new ImageData(4, 1, 8, new PaletteData(0xFF, 0xFF00, 0xFF0000));
        final Map<FormGroup, Integer> current = new HashMap<>();
        private final FormGroup root;

        FakePagedEditor(FormGroup root)
        {
            this.root = root;
        }

        void open(int pageId)
        {
            rebuildInternal(null, null, FakeEvent.buildSelectByIdEvent(0, new int[] { pageId }), false);
            rebuildInternal(null, null, FakeEvent.buildSelectByIdEvent(0, new int[0]), true);
            renders.clear();
        }

        FormPageSwitch prepare(int pageId)
        {
            return FormPageSwitch.prepare(this,
                EditorScreenshotHelper.ShowElementTarget.resolved("Shown", find(root, pageId)), //$NON-NLS-1$
                60_000, NO_PUMP);
        }

        /** The visible pages, the outer one first. */
        List<Integer> shown()
        {
            List<Integer> result = new ArrayList<>();
            addShown(root, result);
            return result;
        }

        private void addShown(FormGroup group, List<Integer> result)
        {
            for (FormItem item : group.getItems())
            {
                if (item instanceof FormGroup child && (group.getType() != ManagedFormGroupType.PAGES
                    || child.getId() == pageOf(group)))
                {
                    if (group.getType() == ManagedFormGroupType.PAGES)
                    {
                        result.add(child.getId());
                    }
                    addShown(child, result);
                }
            }
        }

        private int pageOf(FormGroup pages)
        {
            return current.computeIfAbsent(pages, group -> group.getItems().get(0).getId());
        }

        private static FormGroup find(FormGroup group, int id)
        {
            if (group.getId() == id)
            {
                return group;
            }
            for (FormItem item : group.getItems())
            {
                FormGroup found = item instanceof FormGroup child ? find(child, id) : null;
                if (found != null)
                {
                    return found;
                }
            }
            return null;
        }

        @SuppressWarnings("unused") // invoked reflectively
        private ImageData getFormImageData()
        {
            return image;
        }

        private void rebuildInternal(Object renderedForm, FakeMapping mapping, FakeEvent event, boolean updateOnly)
        {
            renders.add((event.selectedIds == null ? "update" : "select" + Arrays.toString(event.selectedIds)) //$NON-NLS-1$ //$NON-NLS-2$
                + (updateOnly ? "/updateOnly" : "/full")); //$NON-NLS-1$ //$NON-NLS-2$
            Arrays.fill(image.data, (byte)0);
            for (int id : event.selectedIds == null ? new int[0] : event.selectedIds)
            {
                image.data[3] = (byte)(id + 1);
                for (EObject item = find(root, id); item != null; item = item.eContainer())
                {
                    if (item.eContainer() instanceof FormGroup pages && pages.getType() == ManagedFormGroupType.PAGES)
                    {
                        current.put(pages, ((FormGroup)item).getId());
                    }
                }
            }
            List<Integer> visible = shown();
            for (int i = 0; i < visible.size(); i++)
            {
                image.data[i] = visible.get(i).byteValue();
            }
            hippoSession = new Object();
        }
    }

    /** An editor whose render returns early and never replaces the session. */
    private static final class FakeEarlyReturnEditor
    {
        @SuppressWarnings("unused") // read reflectively
        final Object form = new Object();
        @SuppressWarnings("unused") // read reflectively
        final FakeController controller = new FakeController();
        @SuppressWarnings("unused") // read reflectively
        final Object hippoSession = new Object();
        int calls;

        @SuppressWarnings("unused") // invoked reflectively
        private void rebuildInternal(Object renderedForm, FakeMapping mapping, FakeEvent event, boolean updateOnly)
        {
            calls++;
        }
    }
}
