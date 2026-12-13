/*******************************************************************************
 * Copyright (c) 2026 Sergii Zolotarov and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 ******************************************************************************/
package org.eclipse.jface.internal;

import java.util.function.Predicate;

import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.DelegatingStyledCellLabelProvider;
import org.eclipse.jface.viewers.IBaseLabelProvider;
import org.eclipse.jface.viewers.IContentProvider;
import org.eclipse.jface.viewers.ILabelProvider;
import org.eclipse.jface.viewers.ITableLabelProvider;
import org.eclipse.jface.viewers.ITreeContentProvider;
import org.eclipse.jface.viewers.ITreePathContentProvider;
import org.eclipse.jface.viewers.StyledString;
import org.eclipse.jface.viewers.TreePath;
import org.eclipse.jface.viewers.TreePathViewerComparator;
import org.eclipse.jface.viewers.TreeSelection;
import org.eclipse.jface.viewers.TreeViewer;
import org.eclipse.jface.viewers.ViewerComparator;
import org.eclipse.jface.viewers.ViewerFilter;

/**
 * Selects the best match in the quick selection mode of a filtered tree. An
 * element with a label equal to the filter text is the best match, then an
 * element with a label that starts with the filter text, then all other
 * matches. Equal matches are compared by their position in the tree. Also
 * elements in collapsed branches are compared. A matching selection stays when
 * the filter text was made shorter, or when no other element is a better match.
 * <p>
 * The workbench and the e4 <code>FilteredTree</code> use this class.
 * </p>
 */
public final class QuickSelection {

	private final TreeViewer viewer;

	private final Predicate<Object> selectable;

	private final long maxTime;

	/**
	 * The filter text of the last selection, or <code>null</code>.
	 */
	private String lastText;

	/**
	 * @param viewer     the tree viewer of the filtered tree
	 * @param selectable returns <code>true</code> if the filter matches the
	 *                   element and the element can be selected
	 * @param maxTime    the time limit of the search in milliseconds
	 */
	public QuickSelection(TreeViewer viewer, Predicate<Object> selectable, long maxTime) {
		this.viewer = viewer;
		this.selectable = selectable;
		this.maxTime = maxTime;
	}

	/**
	 * Forgets the last filter text. Call it when the filter text is empty.
	 */
	public void reset() {
		lastText = null;
	}

	/**
	 * Selects the best match for the filter text.
	 *
	 * @param text the trimmed filter text, not empty
	 */
	public void selectBestMatch(String text) {
		boolean widened = lastText != null && lastText.length() > text.length() && lastText.startsWith(text);
		lastText = text;
		TreePath[] selected = viewer.getStructuredSelection().getPaths();
		int[] bestRank = { Integer.MAX_VALUE };
		for (TreePath path : selected) {
			Object element = path.getLastSegment();
			int rank = matchRank(element, text);
			if (rank < bestRank[0] && selectable.test(element)) {
				bestRank[0] = rank;
			}
		}
		TreePath[] best = new TreePath[1];
		if (!widened || bestRank[0] == Integer.MAX_VALUE) {
			long stopTime = System.currentTimeMillis() + maxTime;
			findBestMatch(TreePath.EMPTY, text, best, bestRank, stopTime);
		}
		if (best[0] != null) {
			viewer.setSelection(new TreeSelection(best[0]), true);
		} else if (selected.length > 0) {
			viewer.reveal(selected[0]);
		}
	}

	/**
	 * Searches the tree in tree order until it finds an equal label or the time
	 * is over.
	 *
	 * @return <code>false</code> if the search must stop
	 */
	private boolean findBestMatch(TreePath parentPath, String text, TreePath[] best, int[] bestRank,
			long stopTime) {
		for (Object element : getFilteredChildren(parentPath)) {
			if (bestRank[0] == 0 || System.currentTimeMillis() > stopTime) {
				return false;
			}
			if (isOnPath(parentPath, element)) {
				continue;
			}
			TreePath path = parentPath.createChildPath(element);
			int rank = matchRank(element, text);
			if (rank < bestRank[0] && selectable.test(element)) {
				best[0] = path;
				bestRank[0] = rank;
			}
			if (!findBestMatch(path, text, best, bestRank, stopTime)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isOnPath(TreePath path, Object element) {
		for (int i = 0; i < path.getSegmentCount(); i++) {
			if (path.getSegment(i).equals(element)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Returns the children as the tree shows them, also for a collapsed parent.
	 */
	private Object[] getFilteredChildren(TreePath parentPath) {
		Object input = viewer.getInput();
		boolean root = parentPath.getSegmentCount() == 0;
		Object parent = root ? input : parentPath.getLastSegment();
		Object[] children = null;
		IContentProvider provider = viewer.getContentProvider();
		if (provider instanceof ITreePathContentProvider pathProvider) {
			children = root ? pathProvider.getElements(input) : pathProvider.getChildren(parentPath);
		} else if (provider instanceof ITreeContentProvider treeProvider) {
			children = root ? treeProvider.getElements(input) : treeProvider.getChildren(parent);
		}
		if (children == null || children.length == 0) {
			return new Object[0];
		}
		boolean usePath = !root && provider instanceof ITreePathContentProvider;
		for (ViewerFilter filter : viewer.getFilters()) {
			children = usePath ? filter.filter(viewer, parentPath, children) : filter.filter(viewer, parent, children);
		}
		ViewerComparator comparator = viewer.getComparator();
		if (comparator != null) {
			children = children.clone();
			if (comparator instanceof TreePathViewerComparator pathComparator) {
				pathComparator.sort(viewer, parentPath, children);
			} else {
				comparator.sort(viewer, children);
			}
		}
		return children;
	}

	private int matchRank(Object element, String text) {
		String label = getLabel(element);
		if (label == null) {
			return 2;
		}
		if (label.equalsIgnoreCase(text)) {
			return 0;
		}
		if (label.regionMatches(true, 0, text, 0, text.length())) {
			return 1;
		}
		return 2;
	}

	/**
	 * Returns the text of the first column of the element.
	 */
	private String getLabel(Object element) {
		IBaseLabelProvider labelProvider = viewer.getLabelProvider();
		if (labelProvider instanceof ITableLabelProvider provider) {
			return provider.getColumnText(element, 0);
		}
		if (viewer.getTree().getColumnCount() > 0
				&& viewer.getLabelProvider(0) instanceof ColumnLabelProvider provider) {
			return provider.getText(element);
		}
		if (labelProvider instanceof ILabelProvider provider) {
			return provider.getText(element);
		}
		if (labelProvider instanceof DelegatingStyledCellLabelProvider provider) {
			StyledString text = provider.getStyledStringProvider().getStyledText(element);
			return text == null ? null : text.getString();
		}
		return null;
	}
}
