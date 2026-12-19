/*******************************************************************************
 * Copyright (c) 2006, 2017 IBM Corporation and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     IBM Corporation - initial API and implementation
 *     Sebastian Lohmeier <sebastian@monochromata.de> - Bug 484310
 ******************************************************************************/

package org.eclipse.ui.tests.filteredtree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.core.runtime.Assert;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.tests.viewers.TestElement;
import org.eclipse.jface.tests.viewers.TestModelContentProvider;
import org.eclipse.jface.viewers.IStructuredSelection;
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.LabelProvider;
import org.eclipse.jface.viewers.SelectionChangedEvent;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.jface.viewers.TreePath;
import org.eclipse.jface.viewers.TreeSelection;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;
import org.eclipse.ui.dialogs.FilteredTree;
import org.eclipse.ui.dialogs.PatternFilter;
import org.eclipse.ui.tests.harness.util.DisplayHelper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

public class FilteredTreeTests {
	private FilteredTree fTreeViewer;
	private Shell fE4Shell;
	private TestElement fRootElement;
	// create an 8000-item Tree
	private static int DEPTH = 3;
	private static int NUM_ITEMS = 20;

	private class MyFilteredTree extends FilteredTree{
		public MyFilteredTree(Composite comp, int style) {
			super(comp);
			doSomeStuffBeforeWidgetCreation();
			init(style, new PatternFilter());
		}

		private void doSomeStuffBeforeWidgetCreation(){
			// do nothing
		}
	}

	private abstract class FilteredTreeDialog extends Dialog {
		private final int style;

		public FilteredTreeDialog(Shell shell, int treeStyle){
			super(shell);
			style = treeStyle;
		}
		@Override
		protected Control createContents(Composite parent) {
			Composite c = new Composite(parent, SWT.NONE);
			c.setLayout(new GridLayout());

			c.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
			fTreeViewer = doCreateFilteredTree(c, style);
			fTreeViewer.getViewer().setUseHashlookup(true);
			setTreeInput();
			return parent;
		}

		protected void setTreeInput() {
			setInput();
		}

		protected abstract FilteredTree doCreateFilteredTree(Composite comp, int style);

	}

	@Test
	public void testCreateFilteredTree(){
		runFilteredTreeTest(SWT.SINGLE | SWT.H_SCROLL | SWT.V_SCROLL
				| SWT.BORDER);
	}

	@Test
	public void testCreateCheckboxFilteredTree(){
		runFilteredTreeTest(SWT.SINGLE | SWT.H_SCROLL | SWT.V_SCROLL
				| SWT.BORDER | SWT.CHECK);
	}
	/*
	 * Tests creation of a subclass of filtered tree, using alternate constructor.
	 */
	@Test
	public void testCreateMyFilteredTree(){
		fRootElement = TestElement.createModel(DEPTH, NUM_ITEMS);
		final int treeStyle = SWT.SINGLE | SWT.H_SCROLL | SWT.V_SCROLL |SWT.FLAT;

		Dialog dialog = new FilteredTreeDialog((Shell)null, treeStyle){
			@Override
			protected FilteredTree doCreateFilteredTree(Composite comp, int style) {
				return createMyFilteredTree(comp, treeStyle);
			}
		};

		dialog.create();

		Assert.isNotNull(fTreeViewer, "Filtered tree is null");
		assertNumberOfTopLevelItems(NUM_ITEMS);

		dialog.close();
	}

	@Test
	public void testAddAndRemovePattern() {
		Dialog dialog = createFilteredTreeDialog();

		Assert.isNotNull(fTreeViewer, "Filtered tree is null");
		assertNumberOfTopLevelItems(NUM_ITEMS);

		applyPattern("0-0-0-0 name-*");
		assertNumberOfTopLevelItems(1);

		applyPattern(" 0-0-0-0 name-*");
		assertNumberOfTopLevelItems(1);

		applyPattern("0-0-0-0 name-* ");
		assertNumberOfTopLevelItems(1);

		applyPattern("0-0-0-0 name unknownWord");
		assertNumberOfTopLevelItems(0);

		applyPattern("");
		assertNumberOfTopLevelItems(NUM_ITEMS);

		dialog.close();
	}

	@Test
	public void testClearingFilterRevealsSelection() {
		createFilteredTreeDialog();
		TreeViewer viewer = fTreeViewer.getViewer();
		TestElement leaf = fRootElement.getChildAt(5).getChildAt(7).getChildAt(9);

		filterAndClear(viewer, leaf.toString(), new StructuredSelection(leaf));

		assertEquals(leaf, viewer.getStructuredSelection().getFirstElement());
		assertTrue(viewer.getExpandedState(leaf.getContainer()), "Parent of the selection is collapsed");
		assertTrue(viewer.getExpandedState(leaf.getContainer().getContainer()), "Grandparent of the selection is collapsed");
	}

	@Test
	public void testClearingFilterRevealsSelectionInQuickSelectionMode() {
		createFilteredTreeDialog();
		fTreeViewer.setQuickSelectionMode(true);
		TreeViewer viewer = fTreeViewer.getViewer();
		TestElement leaf = fRootElement.getChildAt(5).getChildAt(7).getChildAt(9);

		filterAndClear(viewer, leaf.toString(), new StructuredSelection(leaf));

		assertEquals(leaf, viewer.getStructuredSelection().getFirstElement());
		assertTrue(viewer.getExpandedState(leaf.getContainer()), "Parent of the selection is collapsed");
	}

	@Test
	public void testClearingFilterRevealsSelectedPathOfRepeatedElement() {
		createStringTreeDialog(SWT.SINGLE);
		TreeViewer viewer = fTreeViewer.getViewer();
		TreePath selected = new TreePath(new Object[] { "b", "b1", "leaf" });

		filterAndClear(viewer, "leaf", new TreeSelection(selected));

		assertEquals(new TreeSelection(selected), viewer.getStructuredSelection());
		assertTrue(viewer.getExpandedState(selected.getParentPath()), "Selected path is collapsed");
		assertFalse(viewer.getExpandedState(new TreePath(new Object[] { "a" })), "Other occurrence was expanded");
	}

	@Test
	public void testClearingFilterDoesNotSelectOtherOccurrenceOfRemovedElement() {
		StringTreeContentProvider contentProvider = new StringTreeContentProvider();
		createStringTreeDialog(SWT.MULTI, contentProvider);
		TreeViewer viewer = fTreeViewer.getViewer();
		TreePath kept = new TreePath(new Object[] { "a", "a1", "leafA" });

		filterRemoveSelectedAndClear(viewer, contentProvider,
				new TreeSelection(new TreePath[] { kept, new TreePath(new Object[] { "b", "b1", "leaf" }) }));

		assertEquals(new TreeSelection(kept), viewer.getStructuredSelection());
	}

	@Test
	public void testClearingFilterClearsSoleSelectionOfRemovedRepeatedElement() {
		StringTreeContentProvider contentProvider = new StringTreeContentProvider();
		contentProvider.children.put("b", List.of("b1", "leaf"));
		createStringTreeDialog(SWT.SINGLE, contentProvider);
		TreeViewer viewer = fTreeViewer.getViewer();

		filterRemoveSelectedAndClear(viewer, contentProvider,
				new TreeSelection(new TreePath(new Object[] { "b", "b1", "leaf" })));

		assertTrue(viewer.getStructuredSelection().isEmpty(), "Other occurrence was selected");
	}

	@Test
	public void testClearingFilterWithoutSelectionCollapsesTree() {
		createStringTreeDialog(SWT.SINGLE);
		TreeViewer viewer = fTreeViewer.getViewer();

		filterAndClear(viewer, "leaf", TreeSelection.EMPTY);

		assertFalse(viewer.getExpandedState(new TreePath(new Object[] { "a" })), "Tree stayed expanded");
		assertFalse(viewer.getExpandedState(new TreePath(new Object[] { "b" })), "Tree stayed expanded");
	}

	@Test
	public void testWideningFilterRevealsSelection() {
		createStringTreeDialog(SWT.SINGLE);
		TreeViewer viewer = fTreeViewer.getViewer();
		TreePath selected = new TreePath(new Object[] { "b", "b1", "leafB" });

		filterAndWiden(fTreeViewer.getFilterControl(), viewer, "leafB", new TreeSelection(selected), "leaf");

		assertEquals(new TreeSelection(selected), viewer.getStructuredSelection());
	}

	@Test
	public void testWideningFilterKeepsMatchingSelectionInQuickSelectionMode() {
		createStringTreeDialog(SWT.SINGLE);
		fTreeViewer.setQuickSelectionMode(true);
		TreeViewer viewer = fTreeViewer.getViewer();
		TreePath selected = new TreePath(new Object[] { "b", "b1", "leafB" });

		filterAndWiden(fTreeViewer.getFilterControl(), viewer, "leafB", new TreeSelection(selected), "leaf");

		assertEquals(new TreeSelection(selected), viewer.getStructuredSelection());
	}

	@Test
	public void testQuickSelectionPrefersEqualLabel() {
		createQuickSelectionDialog();

		assertQuickSelection("File", "File");
	}

	@Test
	public void testQuickSelectionMovesToBetterMatchWhileTyping() {
		createQuickSelectionDialog();

		assertQuickSelection("Fil", "Files");
		assertQuickSelection("File", "File");
	}

	@Test
	public void testQuickSelectionKeepsEqualMatchWhileTyping() {
		createQuickSelectionDialog();
		TreeViewer viewer = fTreeViewer.getViewer();

		assertQuickSelection("Fi", "Files");
		viewer.setSelection(new TreeSelection(new TreePath(new Object[] { "General", "File" })));
		int count = viewer.getTree().getItemCount();
		fTreeViewer.getFilterControl().setText("Fil");
		// "Fix" goes away when the refresh job runs
		assertTrue(DisplayHelper.waitForCondition(viewer.getControl().getDisplay(), 5000,
				() -> viewer.getTree().getItemCount() < count), "Filter was not applied");
		assertEquals("File", viewer.getStructuredSelection().getFirstElement());
	}

	@Test
	public void testQuickSelectionKeepsMultiSelectionWhenFilterIsShorter() {
		createQuickSelectionDialog(SWT.MULTI);
		TreeViewer viewer = fTreeViewer.getViewer();
		assertQuickSelection("File", "File");
		TreeSelection both = new TreeSelection(new TreePath[] { new TreePath(new Object[] { "General", "File" }),
				new TreePath(new Object[] { "General", "Untitled Text File" }) });
		viewer.setSelection(both);
		int count = viewer.getTree().getItemCount();

		fTreeViewer.getFilterControl().setText("Fil");
		// "Filter" comes back when the refresh job runs
		assertTrue(DisplayHelper.waitForCondition(viewer.getControl().getDisplay(), 5000,
				() -> viewer.getTree().getItemCount() > count), "Filter was not applied");
		assertEquals(both, viewer.getStructuredSelection());
	}

	@Test
	public void testQuickSelectionAfterEditsBeforeRefresh() {
		createQuickSelectionDialog();
		assertQuickSelection("Fil", "Files");

		fTreeViewer.getFilterControl().setText("Filex");
		assertQuickSelection("File", "File");
	}

	@Test
	public void testQuickSelectionFindsMatchInCollapsedBranch() {
		// slow item creation stops the expansion of the tree before "z"
		StringTreeContentProvider contentProvider = new StringTreeContentProvider() {
			@Override
			public Object[] getChildren(Object parentElement) {
				if (StackWalker.getInstance()
						.walk(frames -> frames.anyMatch(f -> f.getMethodName().equals("createChildren")))) {
					try {
						Thread.sleep(10);
					} catch (InterruptedException e) {
						Thread.currentThread().interrupt();
					}
				}
				return super.getChildren(parentElement);
			}
		};
		contentProvider.children.clear();
		List<String> roots = new ArrayList<>();
		for (int i = 10; i < 70; i++) {
			roots.add("c" + i);
			contentProvider.children.put("c" + i, List.of("File " + i));
		}
		roots.add("z");
		contentProvider.children.put("z", List.of("File"));
		contentProvider.children.put("", roots);
		createQuickSelectionDialog(SWT.SINGLE, contentProvider);

		assertQuickSelection("File", "File");
		assertEquals(new TreePath(new Object[] { "z", "File" }),
				fTreeViewer.getViewer().getStructuredSelection().getPaths()[0]);
	}

	// "Project from File" is the first match for "File", but not the best one
	private void createQuickSelectionDialog() {
		createQuickSelectionDialog(SWT.SINGLE);
	}

	private void createQuickSelectionDialog(int selectionStyle) {
		StringTreeContentProvider contentProvider = new StringTreeContentProvider();
		contentProvider.children.clear();
		contentProvider.children.put("", List.of("Project from File", "Files", "General", "Fix", "Filter"));
		contentProvider.children.put("General", List.of("File", "Untitled Text File"));
		createQuickSelectionDialog(selectionStyle, contentProvider);
	}

	private void createQuickSelectionDialog(int selectionStyle, StringTreeContentProvider contentProvider) {
		createStringTreeDialog(selectionStyle, contentProvider);
		fTreeViewer.setQuickSelectionMode(true);
	}

	private void assertQuickSelection(String filter, String expected) {
		TreeViewer viewer = fTreeViewer.getViewer();
		fTreeViewer.getFilterControl().setText(filter);
		DisplayHelper.waitForCondition(viewer.getControl().getDisplay(), 5000,
				() -> expected.equals(viewer.getStructuredSelection().getFirstElement()));
		assertEquals(expected, viewer.getStructuredSelection().getFirstElement());
	}

	@Test
	public void testClearingFilterRevealsSelectionInE4Tree() {
		var tree = createE4Tree();
		TreeViewer viewer = tree.getViewer();
		TreePath selected = new TreePath(new Object[] { "b", "b1", "leafB" });

		filterAndWiden(tree.getFilterControl(), viewer, "leafB", new TreeSelection(selected), "");

		assertEquals(new TreeSelection(selected), viewer.getStructuredSelection());
		assertTrue(viewer.getExpandedState(selected.getParentPath()), "Selected path is collapsed");
	}

	@Test
	public void testClearingFilterRevealsAllSelectedPaths() {
		createStringTreeDialog(SWT.MULTI);
		TreeViewer viewer = fTreeViewer.getViewer();
		TreePath first = new TreePath(new Object[] { "a", "a1", "leafA" });
		TreePath second = new TreePath(new Object[] { "b", "b1", "leafB" });

		filterAndClear(viewer, "leaf", new TreeSelection(new TreePath[] { first, second }));

		assertEquals(2, viewer.getStructuredSelection().size());
		assertTrue(viewer.getExpandedState(first.getParentPath()), "First selected path is collapsed");
		assertTrue(viewer.getExpandedState(second.getParentPath()), "Second selected path is collapsed");
	}

	@Test
	public void testClearingFilterFiresNoSelectionEvent() {
		createStringTreeDialog(SWT.SINGLE);
		TreeViewer viewer = fTreeViewer.getViewer();
		TreePath selected = new TreePath(new Object[] { "b", "b1", "leafB" });

		assertEquals(0, clearFilterCountingSelectionEvents(fTreeViewer.getFilterControl(), viewer, selected));

		assertEquals(new TreeSelection(selected), viewer.getStructuredSelection());
	}

	@Test
	public void testClearingFilterCollapsesSiblingsOfSelection() {
		StringTreeContentProvider contentProvider = new StringTreeContentProvider();
		contentProvider.children.put("b", List.of("b1", "b2"));
		contentProvider.children.put("b2", List.of("leafB2"));
		createStringTreeDialog(SWT.SINGLE, contentProvider);
		TreeViewer viewer = fTreeViewer.getViewer();
		TreePath selected = new TreePath(new Object[] { "b", "b1", "leafB" });

		filterAndClear(viewer, "leaf", new TreeSelection(selected));

		assertTrue(viewer.getExpandedState(selected.getParentPath()), "Selected path is collapsed");
		assertFalse(viewer.getExpandedState(new TreePath(new Object[] { "b", "b2" })), "Sibling branch stayed expanded");
	}

	@Test
	public void testClearingFilterFiresNoSelectionEventInE4Tree() {
		var tree = createE4Tree();

		assertEquals(0, clearFilterCountingSelectionEvents(tree.getFilterControl(), tree.getViewer(),
				new TreePath(new Object[] { "b", "b1", "leafB" })));
	}

	private static int clearFilterCountingSelectionEvents(Text filterControl, TreeViewer viewer, TreePath selected) {
		List<SelectionChangedEvent> events = new ArrayList<>();
		filterAndWiden(filterControl, viewer, "leaf", new TreeSelection(selected), "", () -> {
			viewer.addSelectionChangedListener(events::add);
			viewer.addPostSelectionChangedListener(events::add);
		});
		// post selection events arrive asynchronously
		DisplayHelper.sleep(viewer.getControl().getDisplay(), 300);
		return events.size();
	}

	private org.eclipse.e4.ui.dialogs.filteredtree.FilteredTree createE4Tree() {
		fE4Shell = new Shell();
		fE4Shell.setLayout(new GridLayout());
		fE4Shell.setSize(400, 500);
		var tree = new org.eclipse.e4.ui.dialogs.filteredtree.FilteredTree(fE4Shell, SWT.SINGLE | SWT.BORDER,
				new org.eclipse.e4.ui.dialogs.filteredtree.PatternFilter());
		TreeViewer viewer = tree.getViewer();
		viewer.setContentProvider(new StringTreeContentProvider());
		viewer.setLabelProvider(new LabelProvider());
		viewer.setInput(StringTreeContentProvider.CHILDREN);
		return tree;
	}

	// removes the "leaf" below "b1" while filtered, then clears the filter
	private void filterRemoveSelectedAndClear(TreeViewer viewer, StringTreeContentProvider contentProvider,
			IStructuredSelection selection) {
		filterAndWiden(fTreeViewer.getFilterControl(), viewer, "leaf", selection, "",
				() -> contentProvider.children.put("b1", List.of("leafB")));
	}

	private void filterAndClear(TreeViewer viewer, String filter, IStructuredSelection selection) {
		filterAndWiden(fTreeViewer.getFilterControl(), viewer, filter, selection, "");
	}

	private static void filterAndWiden(Text filterControl, TreeViewer viewer, String filter,
			IStructuredSelection selection, String widerFilter) {
		filterAndWiden(filterControl, viewer, filter, selection, widerFilter, () -> {
		});
	}

	private static void filterAndWiden(Text filterControl, TreeViewer viewer, String filter,
			IStructuredSelection selection, String widerFilter, Runnable beforeWidening) {
		int unfilteredCount = viewer.getTree().getItemCount();
		filterControl.setText(filter);
		assertTrue(DisplayHelper.waitForCondition(viewer.getControl().getDisplay(), 5000,
				() -> viewer.getTree().getItemCount() < unfilteredCount), "Filter was not applied");
		viewer.setSelection(selection, true);
		int filteredCount = viewer.getTree().getItemCount();
		beforeWidening.run();

		filterControl.setText(widerFilter);
		assertTrue(DisplayHelper.waitForCondition(viewer.getControl().getDisplay(), 5000,
				() -> viewer.getTree().getItemCount() > filteredCount), "Filter was not widened");
	}

	private Dialog createStringTreeDialog(int selectionStyle) {
		return createStringTreeDialog(selectionStyle, new StringTreeContentProvider());
	}

	private Dialog createStringTreeDialog(int selectionStyle, StringTreeContentProvider contentProvider) {
		Dialog dialog = new FilteredTreeDialog((Shell) null, selectionStyle | SWT.H_SCROLL | SWT.V_SCROLL | SWT.BORDER) {
			@Override
			protected FilteredTree doCreateFilteredTree(Composite comp, int style) {
				FilteredTree tree = createFilteredTree(comp, style);
				tree.getViewer().setContentProvider(contentProvider);
				return tree;
			}

			@Override
			protected void setTreeInput() {
				fTreeViewer.getViewer().setInput(StringTreeContentProvider.CHILDREN);
			}
		};
		dialog.create();
		return dialog;
	}

	// "leaf" appears under both "a/a1" and "b/b1"
	private static class StringTreeContentProvider implements ITreeContentProvider {
		static final Map<String, List<String>> CHILDREN = Map.of( //
				"", List.of("a", "b", "c", "d", "e", "f"), //
				"a", List.of("a1"), //
				"b", List.of("b1"), //
				"a1", List.of("leaf", "leafA"), //
				"b1", List.of("leaf", "leafB"));

		final Map<String, List<String>> children = new HashMap<>(CHILDREN);

		@Override
		public Object[] getElements(Object inputElement) {
			return getChildren("");
		}

		@Override
		public Object[] getChildren(Object parentElement) {
			return children.getOrDefault(parentElement, List.of()).toArray();
		}

		@Override
		public Object getParent(Object element) {
			return null;
		}

		@Override
		public boolean hasChildren(Object element) {
			return children.containsKey(element);
		}
	}

	private void runFilteredTreeTest(final int treeStyle){
		Dialog dialog = createFilteredTreeDialog(treeStyle);

		Assert.isNotNull(fTreeViewer, "Filtered tree is null");
		assertNumberOfTopLevelItems(NUM_ITEMS);

		dialog.close();
	}

	private Dialog createFilteredTreeDialog() {
		return createFilteredTreeDialog(SWT.SINGLE | SWT.H_SCROLL | SWT.V_SCROLL | SWT.BORDER);
	}

	private Dialog createFilteredTreeDialog(final int treeStyle) {
		fRootElement = TestElement.createModel(DEPTH, NUM_ITEMS);

		Dialog dialog = new FilteredTreeDialog((Shell)null, treeStyle){
			@Override
			protected FilteredTree doCreateFilteredTree(Composite comp, int style) {
				return createFilteredTree(comp, treeStyle);
			}
		};

		dialog.create();
		return dialog;
	}

	private FilteredTree createFilteredTree(Composite parent, int style){
		Composite c = new Composite(parent, SWT.NONE);
		c.setLayout(new GridLayout());
		FilteredTree fTree = new FilteredTree(c, style, new PatternFilter());

		GridData gd = new GridData(SWT.FILL, SWT.FILL, true, true);
		gd.widthHint = 400;
		gd.heightHint = 500;
		fTree.setLayoutData(gd);
		fTree.getViewer().setContentProvider(new TestModelContentProvider());
		fTree.getViewer().setLabelProvider(new LabelProvider());

		return fTree;
	}

	private FilteredTree createMyFilteredTree(Composite parent, int style){
		Composite c = new Composite(parent, SWT.NONE);
		c.setLayout(new GridLayout());
		FilteredTree fTree = new MyFilteredTree(c, style);
		GridData gd = new GridData(SWT.FILL, SWT.FILL, true, true);
		gd.widthHint = 400;
		gd.heightHint = 500;
		fTree.setLayoutData(gd);
		fTree.getViewer().setContentProvider(new TestModelContentProvider());
		fTree.getViewer().setLabelProvider(new LabelProvider());
		return fTree;
	}

	private void assertNumberOfTopLevelItems(int expectedCount) {
		int actualCount = fTreeViewer.getViewer().getTree().getItemCount();
		Assert.isTrue(actualCount == expectedCount,
				"tree item count " + actualCount + " does not match expected: " + expectedCount);
	}

	private void applyPattern(String pattern) {
		fTreeViewer.getPatternFilter().setPattern(pattern);
		fTreeViewer.getViewer().refresh();
	}

	private void setInput() {
		fTreeViewer.getViewer().setInput(fRootElement);
	}

	@AfterEach
	public void doTearDown() throws Exception {
		if (fTreeViewer != null && !fTreeViewer.isDisposed()) {
			fTreeViewer.getShell().dispose();
		}
		if (fE4Shell != null) {
			fE4Shell.dispose();
			fE4Shell = null;
		}
		fTreeViewer = null;
		fRootElement = null;
	}


}
