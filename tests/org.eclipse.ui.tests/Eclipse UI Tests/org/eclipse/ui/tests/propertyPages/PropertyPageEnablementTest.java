/*******************************************************************************
 * Copyright (c) 2006, 2024 IBM Corporation and others.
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
 ******************************************************************************/

package org.eclipse.ui.tests.propertyPages;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collection;

import org.eclipse.ui.internal.dialogs.PropertyPageContributorManager;
import org.eclipse.ui.internal.dialogs.RegistryPageContributor;
import org.eclipse.ui.tests.navigator.AbstractNavigatorTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * @since 3.2
 */
public class PropertyPageEnablementTest extends AbstractNavigatorTest {

	@BeforeEach
	public final void setUp() throws Exception {
		createTestFile();
	}

	/**
	 * Test the AND condition property page which should only work for files.
	 */
	@Test
	public void testAndPage() {

		Collection<RegistryPageContributor> contributors = PropertyPageContributorManager.getManager()
				.getApplicableContributors(testFile);
		assertFalse(contributors.isEmpty(), "Has no file pages");
		assertTrue(contributors.stream().anyMatch(element -> element.getPageId().equals("org.eclipse.ui.tests.and")),
				"And property page for file not found");
	}

	/**
	 * Test the OR condition property page which should only work for files and
	 * folders.
	 */
	@Test
	public void testOrPage() {

		boolean found = false;
		Collection<RegistryPageContributor> contributors = PropertyPageContributorManager.getManager()
				.getApplicableContributors(testFile);
		assertFalse(contributors.isEmpty(), "Has no file pages");
		for (RegistryPageContributor element : contributors) {
			if (element.getPageId().equals("org.eclipse.ui.tests.or")) {
				found = true;
			}
		}
		assertTrue(found, "OR property page for file not found");

		found = false;
		contributors = PropertyPageContributorManager.getManager().getApplicableContributors(testFolder);
		assertFalse(contributors.isEmpty(), "Has no folder pages");
		for (RegistryPageContributor element : contributors) {
			if (element.getPageId().equals("org.eclipse.ui.tests.or")) {
				found = true;
			}
		}
		assertTrue(found, "OR property page for file not found");

		contributors = PropertyPageContributorManager.getManager().getApplicableContributors(testProject);
		for (RegistryPageContributor element : contributors) {
			assertNotEquals("org.eclipse.ui.tests.or", element.getPageId(), "Matching project for OR");
		}

	}

	/**
	 * Test the instance of property page which should only work for projects.
	 */
	@Test
	public void testInstanceOfPage() {

		Collection<RegistryPageContributor> contributors = PropertyPageContributorManager.getManager()
				.getApplicableContributors(testFile);
		for (RegistryPageContributor registryPageContributor : contributors) {
			RegistryPageContributor element = registryPageContributor;
			assertNotEquals("org.eclipse.ui.tests.instanceof", element.getPageId(), "Matching file for instanceof");
		}

		contributors = PropertyPageContributorManager.getManager().getApplicableContributors(testFolder);
		for (RegistryPageContributor element : contributors) {
			assertNotEquals("org.eclipse.ui.tests.instanceof", element.getPageId(), "Matching folder for instanceof");

		}

		boolean found = false;
		contributors = PropertyPageContributorManager.getManager().getApplicableContributors(testProject);
		assertFalse(contributors.isEmpty(), "Has no project pages");
		for (RegistryPageContributor element : contributors) {
			if (element.getPageId().equals("org.eclipse.ui.tests.instanceof")) {
				found = true;
			}
		}
		assertTrue(found, "instanceof property page for project not found");

	}

}
