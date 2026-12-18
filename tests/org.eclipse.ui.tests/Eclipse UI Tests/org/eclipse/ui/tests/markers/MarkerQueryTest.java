/*******************************************************************************
 * Copyright (c) 2019 Tim Neumann <tim.neumann@advantest.com> and others
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Tim Neumann <tim.neumann@advantest.com> - initial API and implementation
 ******************************************************************************/

package org.eclipse.ui.tests.markers;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.ui.internal.ide.registry.MarkerQuery;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The test class for {@link MarkerQuery}.
 */
public class MarkerQueryTest {

	private IMarker marker;
	private IMarker child_marker;

	@BeforeEach
	public void setUp() throws Exception {
		IWorkspaceRoot wsRoot = ResourcesPlugin.getWorkspace().getRoot();

		marker = wsRoot.createMarker("org.eclipse.ui.tests.testmarker");
		child_marker = wsRoot.createMarker("org.eclipse.ui.tests.testmarker_child");
	}

	@AfterEach
	public void tearDown() throws Exception {
		marker.delete();
		child_marker.delete();
	}

	/**
	 * Tests if the matchChildren flag is correctly used by
	 * {@link MarkerQuery#performQuery(org.eclipse.core.resources.IMarker)}
	 */
	@Test
	public void testPerformQueryForMatchChildren() throws Exception{
		MarkerQuery queryWithMatchChildren = new MarkerQuery("org.eclipse.ui.tests.testmarker", new String[0], true);
		MarkerQuery queryNoMatchChildren = new MarkerQuery("org.eclipse.ui.tests.testmarker", new String[0], false);

		assertNotNull(queryWithMatchChildren.performQuery(marker),
				"Query with match children was not successfull for equal type.");
		assertNotNull(queryWithMatchChildren.performQuery(child_marker),
				"Query with match children was not successfull for child type.");

		assertNotNull(queryNoMatchChildren.performQuery(marker),
				"Query without match children was not successfull for equal type.");
		assertNull(queryNoMatchChildren.performQuery(child_marker),
				"Query without match children was falsly successfull for child type.");
	}

}
