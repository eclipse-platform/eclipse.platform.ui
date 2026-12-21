/*******************************************************************************
 * Copyright (c) 2004, 2019 IBM Corporation and others.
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
package org.eclipse.ui.tests.api.workbenchpart;

import static org.eclipse.ui.tests.harness.util.UITestUtil.openTestWindow;

import org.eclipse.ui.IPropertyListener;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchPart;
import org.eclipse.ui.IWorkbenchPartConstants;
import org.eclipse.ui.IWorkbenchPartReference;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.tests.harness.util.CloseTestWindowsExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;


/**
 * @since 3.0
 */
@ExtendWith(CloseTestWindowsExtension.class)
public class RawIViewPartTest {

	IWorkbenchWindow window;

	IWorkbenchPage page;

	RawIViewPart view;

	IWorkbenchPartReference ref;

	boolean titleChangeEvent = false;

	boolean nameChangeEvent = false;

	boolean contentChangeEvent = false;

	private final IPropertyListener propertyListener = (_, propId) -> {
		switch (propId) {
		case IWorkbenchPartConstants.PROP_TITLE:
			titleChangeEvent = true;
			break;
		case IWorkbenchPartConstants.PROP_PART_NAME:
			nameChangeEvent = true;
			break;
		case IWorkbenchPartConstants.PROP_CONTENT_DESCRIPTION:
			contentChangeEvent = true;
			break;
		}
	};

	@BeforeEach
	public final void setUp() throws Exception {
		window = openTestWindow();
		page = window.getActivePage();
		view = (RawIViewPart) page
				.showView("org.eclipse.ui.tests.workbenchpart.RawIViewPart");
		ref = page
				.findViewReference("org.eclipse.ui.tests.workbenchpart.RawIViewPart");
		ref.addPropertyListener(propertyListener);
		titleChangeEvent = false;
		nameChangeEvent = false;
		contentChangeEvent = false;
	}

	@AfterEach
	public final void tearDown() throws Exception {
		view.removePropertyListener(propertyListener);
		page.hideView(view);
	}

	private void verifySettings(IWorkbenchPart part, String expectedTitle,
			String expectedPartName, String expectedContentDescription)
			throws Exception {
		Assertions.assertEquals(expectedTitle, part
				.getTitle(), "Incorrect view title");

		Assertions.assertEquals(expectedTitle,
				ref.getTitle(), "Incorrect title in view reference");
		Assertions.assertEquals(expectedPartName, ref.getPartName(), "Incorrect part name in view reference");
		Assertions.assertEquals(expectedContentDescription, ref.getContentDescription(), "Incorrect content description in view reference");
	}

	private void verifySettings(String expectedTitle, String expectedPartName,
			String expectedContentDescription) throws Exception {
		verifySettings(view, expectedTitle, expectedPartName,
				expectedContentDescription);
	}

	/**
	 * Ensure that we've received the given property change events since the start of the test
	 *
	 * @param titleEvent PROP_TITLE
	 * @param nameEvent PROP_PART_NAME
	 * @param descriptionEvent PROP_CONTENT_DESCRIPTION
	 */
	private void verifyEvents(boolean titleEvent, boolean nameEvent,
			boolean descriptionEvent) {
		if (titleEvent) {
			Assertions.assertEquals(titleEvent,
					titleChangeEvent, "Missing title change event");
		}
		if (nameEvent) {
			Assertions.assertEquals(nameEvent,
					nameChangeEvent, "Missing name change event");
		}
		if (descriptionEvent) {
			Assertions.assertEquals(descriptionEvent, contentChangeEvent, "Missing content description event");
		}
	}

	@Test
	public void testDefaults() throws Throwable {
		verifySettings("SomeTitle", "RawIViewPart", "SomeTitle");
		verifyEvents(false, false, false);
	}

	@Test
	@Disabled
	public void XXXtestCustomTitle() throws Throwable {
		view.setTitle("CustomTitle");
		verifySettings("CustomTitle", "RawIViewPart", "CustomTitle");
		verifyEvents(true, false, true);
	}

	/**
	 * Ensures that the content description is empty when the title is the same
	 * as the default part name
	 */
	@Test
	@Disabled
	public void XXXtestEmptyContentDescription() throws Throwable {
		view.setTitle("RawIViewPart");
		verifySettings("RawIViewPart", "RawIViewPart", "");
		verifyEvents(true, false, true);
	}
}
