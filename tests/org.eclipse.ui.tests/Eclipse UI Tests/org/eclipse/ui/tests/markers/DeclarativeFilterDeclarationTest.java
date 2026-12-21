/*******************************************************************************
 * Copyright (c) 2005, 2017 IBM Corporation and others.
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
 *******************************************************************************/
package org.eclipse.ui.tests.markers;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.eclipse.ui.views.markers.internal.MarkerFilter;
import org.eclipse.ui.views.markers.internal.MarkerType;
import org.eclipse.ui.views.markers.internal.ProblemFilter;
import org.junit.jupiter.api.Test;

/**
 * The DeclarativeFilterActivityTest is a test that the declarative filters are
 * removed by activities
 */
public class DeclarativeFilterDeclarationTest extends DeclarativeFilterTest {

	/**
	 * Test the filter on any error.
	 */
	@Test
	public void testAnyErrorFilter() {
		String filterName = PROBLEM_TEST_ON_ANY_ERROR;
		ProblemFilter filter = getFilter(filterName);
		assertNotNull(filter, filterName + " not found ");
		assertFalse(filter.isEnabled(), filterName + " is enabled ");
		assertTrue(filter.getSelectBySeverity(), filterName + "not selecting by severity");
		assertEquals(ProblemFilter.SEVERITY_ERROR, filter.getSeverity(), filterName + "should be on error");
		assertEquals(MarkerFilter.ON_ANY, filter.getOnResource(), filterName + "should be on any");
	}

	/**
	 * Test the filter on selected warning.
	 */
	@Test
	public void testSelectedWarning() {
		String filterName = PROBLEM_TEST_ON_SELECTED_WARNING;
		ProblemFilter filter = getFilter(filterName);
		assertNotNull(filter, filterName + " not found ");
		assertFalse(filter.isEnabled(), filterName + " is enabled ");
		assertTrue(filter.getSelectBySeverity(), filterName + "not selecting by severity");
		assertEquals(ProblemFilter.SEVERITY_WARNING, filter.getSeverity(), filterName + "should be on warning");
		assertEquals(MarkerFilter.ON_SELECTED_ONLY, filter.getOnResource(), filterName + "should be on selected only");
	}

	/**
	 * Test the filter on selected and children infos.
	 */
	@Test
	public void testInfoAndChildren() {
		String filterName = PROBLEM_TEST_INFO_AND_CHILDREN;
		ProblemFilter filter = getFilter(filterName);
		assertNotNull(filter, filterName + " not found ");
		assertFalse(filter.isEnabled(), filterName + " is enabled ");
		assertTrue(filter.getSelectBySeverity(), filterName + "not selecting by severity");
		assertEquals(ProblemFilter.SEVERITY_INFO, filter.getSeverity(), filterName + "should be on info");
		assertEquals(MarkerFilter.ON_SELECTED_AND_CHILDREN, filter.getOnResource(),
				filterName + "should be on selected and children");
	}

	/**
	 * Test the filter on same container.
	 */
	@Test
	public void testSameContainer() {
		String filterName = PROBLEM_TEST_SAME_CONTAINER_NO_SEVERITY;
		ProblemFilter filter = getFilter(filterName);
		assertNotNull(filter, filterName + " not found ");
		assertFalse(filter.isEnabled(), filterName + " is enabled ");
		assertFalse(filter.getSelectBySeverity(), filterName + "selecting by severity");
		assertEquals(MarkerFilter.ON_ANY_IN_SAME_CONTAINER, filter.getOnResource(),
				filterName + "should be on on any in same container");
	}

	/**
	 * Test the filter on description.
	 */
	@Test
	public void testDescription() {
		String filterName = PROBLEM_TEST_ON_METHOD;
		ProblemFilter filter = getFilter(filterName);
		assertNotNull(filter, filterName + " not found ");
		assertFalse(filter.isEnabled(), filterName + " is enabled ");
		assertFalse(filter.getDescription().isEmpty(), filterName + "does not have description");
		assertTrue(filter.getContains(), filterName + "not checking contains");
	}

	/**
	 * Test the filter not on description.
	 */
	@Test
	public void testNotOnDescription() {
		String filterName = PROBLEM_TEST_NOT_ON_METHOD;
		ProblemFilter filter = getFilter(filterName);
		assertNotNull(filter, filterName + " not found ");
		assertFalse(filter.isEnabled(), filterName + " is enabled ");
		assertFalse(filter.getDescription().isEmpty(), filterName + "does not have description");
		assertFalse(filter.getContains(), filterName + "checking contains");
	}

	/**
	 * Test the filter on problem types.
	 */
	@Test
	public void testProblemTypes() {
		String filterName = PROBLEM_TEST_ON_PROBLEM;
		ProblemFilter filter = getFilter(filterName);
		assertNotNull(filter, filterName + " not found ");
		assertFalse(filter.isEnabled(), filterName + " is enabled ");
		List<MarkerType> types = filter.getSelectedTypes();
		assertEquals(1, types.size(), filterName + "should only have one type has " + types.size());
		assertEquals("org.eclipse.ui.tests.categoryTestMarker", types.get(0).getId(),
				filterName + "should be enabled for category test");
	}

}
