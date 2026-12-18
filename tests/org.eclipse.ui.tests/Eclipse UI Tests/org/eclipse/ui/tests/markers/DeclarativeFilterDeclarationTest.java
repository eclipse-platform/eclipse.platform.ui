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
import static org.junit.jupiter.api.Assertions.assertFalse;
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
		assertTrue(filter != null, filterName + " not found ");
		assertTrue(!filter.isEnabled(), filterName + " is enabled ");
		assertTrue(filter.getSelectBySeverity(), filterName + "not selecting by severity");
		assertTrue(filter.getSeverity() == ProblemFilter.SEVERITY_ERROR, filterName + "should be on error");
		assertTrue(filter.getOnResource() == MarkerFilter.ON_ANY, filterName + "should be on any");
	}

	/**
	 * Test the filter on selected warning.
	 */
	@Test
	public void testSelectedWarning() {
		String filterName = PROBLEM_TEST_ON_SELECTED_WARNING;
		ProblemFilter filter = getFilter(filterName);
		assertTrue(filter != null, filterName + " not found ");
		assertTrue(!filter.isEnabled(), filterName + " is enabled ");
		assertTrue(filter.getSelectBySeverity(), filterName + "not selecting by severity");
		assertTrue(filter.getSeverity() == ProblemFilter.SEVERITY_WARNING, filterName + "should be on warning");
		assertTrue(filter.getOnResource() == MarkerFilter.ON_SELECTED_ONLY, filterName + "should be on selected only");
	}

	/**
	 * Test the filter on selected and children infos.
	 */
	@Test
	public void testInfoAndChildren() {
		String filterName = PROBLEM_TEST_INFO_AND_CHILDREN;
		ProblemFilter filter = getFilter(filterName);
		assertTrue(filter != null, filterName + " not found ");
		assertTrue(!filter.isEnabled(), filterName + " is enabled ");
		assertTrue(filter.getSelectBySeverity(), filterName + "not selecting by severity");
		assertTrue(filter.getSeverity() == ProblemFilter.SEVERITY_INFO, filterName + "should be on info");
		assertTrue(filter.getOnResource() == MarkerFilter.ON_SELECTED_AND_CHILDREN,
				filterName + "should be on selected and children");
	}

	/**
	 * Test the filter on same container.
	 */
	@Test
	public void testSameContainer() {
		String filterName = PROBLEM_TEST_SAME_CONTAINER_NO_SEVERITY;
		ProblemFilter filter = getFilter(filterName);
		assertTrue(filter != null, filterName + " not found ");
		assertTrue(!filter.isEnabled(), filterName + " is enabled ");
		assertFalse(filter.getSelectBySeverity(), filterName + "selecting by severity");
		assertTrue(filter.getOnResource() == MarkerFilter.ON_ANY_IN_SAME_CONTAINER,
				filterName + "should be on on any in same container");
	}

	/**
	 * Test the filter on description.
	 */
	@Test
	public void testDescription() {
		String filterName = PROBLEM_TEST_ON_METHOD;
		ProblemFilter filter = getFilter(filterName);
		assertTrue(filter != null, filterName + " not found ");
		assertTrue(!filter.isEnabled(), filterName + " is enabled ");
		assertTrue(!filter.getDescription().isEmpty(), filterName + "does not have description");
		assertTrue(filter.getContains(), filterName + "not checking contains");
	}

	/**
	 * Test the filter not on description.
	 */
	@Test
	public void testNotOnDescription() {
		String filterName = PROBLEM_TEST_NOT_ON_METHOD;
		ProblemFilter filter = getFilter(filterName);
		assertTrue(filter != null, filterName + " not found ");
		assertTrue(!filter.isEnabled(), filterName + " is enabled ");
		assertTrue(!filter.getDescription().isEmpty(), filterName + "does not have description");
		assertFalse(filter.getContains(), filterName + "checking contains");
	}

	/**
	 * Test the filter on problem types.
	 */
	@Test
	public void testProblemTypes() {
		String filterName = PROBLEM_TEST_ON_PROBLEM;
		ProblemFilter filter = getFilter(filterName);
		assertTrue(filter != null, filterName + " not found ");
		assertTrue(!filter.isEnabled(), filterName + " is enabled ");
		List<MarkerType> types = filter.getSelectedTypes();
		assertTrue(types.size() == 1, filterName + "should only have one type has " + types.size());
		assertTrue(types.get(0).getId().equals("org.eclipse.ui.tests.categoryTestMarker"),
				filterName + "should be enabled for category test");
	}

}
