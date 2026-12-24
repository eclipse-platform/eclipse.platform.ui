/*******************************************************************************
 * Copyright (c) 2026 vogella GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     vogella GmbH - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.tests.navigator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.jface.action.IAction;
import org.eclipse.jface.viewers.StructuredSelection;
import org.eclipse.ui.actions.ActionFactory;
import org.eclipse.ui.navigator.resources.ProjectExplorer;
import org.junit.jupiter.api.Test;

/**
 * Tests for the Select All action in the Project Explorer.
 */
public class SelectAllActionTest extends NavigatorTestBase {

	public SelectAllActionTest() {
		_navigatorInstanceId = ProjectExplorer.VIEW_ID;
	}

	private IAction getSelectAllHandler() {
		IAction handler = _commonNavigator.getViewSite().getActionBars()
				.getGlobalActionHandler(ActionFactory.SELECT_ALL.getId());
		assertNotNull(handler, "Project Explorer should register a Select All handler");
		return handler;
	}

	@Test
	public void testSelectAllSelectsAllProjects() {
		_viewer.setSelection(new StructuredSelection(_project));

		IAction selectAll = getSelectAllHandler();
		assertTrue(selectAll.isEnabled(), "Select All should be enabled");
		selectAll.runWithEvent(null);

		List<?> selected = _viewer.getStructuredSelection().toList();
		assertEquals(_projectCount, selected.size());
		assertTrue(selected.containsAll(List.of(_p1, _p2, _project)));
	}

	@Test
	public void testSelectAllSelectsOnlyVisibleItems() {
		_viewer.expandToLevel(_project, 1);
		_viewer.setSelection(new StructuredSelection(_project));

		getSelectAllHandler().runWithEvent(null);

		List<?> selected = _viewer.getStructuredSelection().toList();
		assertTrue(selected.containsAll(List.of(_p1, _p2, _project, _project.getFolder("src"))),
				"Projects and children of the expanded project should be selected");
		assertFalse(selected.contains(_project.getFolder("src/a")), "Children of collapsed folders should not be selected");
		assertFalse(selected.contains(_p1.getFolder("f1")), "Children of collapsed projects should not be selected");
	}
}
