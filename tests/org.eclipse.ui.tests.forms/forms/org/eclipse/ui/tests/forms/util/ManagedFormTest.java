/*******************************************************************************
 * Copyright (c) 2026 Lars Vogel and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Lars Vogel - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.tests.forms.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.forms.AbstractFormPart;
import org.eclipse.ui.forms.ManagedForm;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ManagedFormTest {

	private Shell shell;
	private ManagedForm managedForm;
	private boolean refreshed;

	@BeforeEach
	public void setUp() {
		shell = new Shell(Display.getCurrent());
		managedForm = new ManagedForm(shell);
		AbstractFormPart part = new AbstractFormPart() {
			@Override
			public void refresh() {
				super.refresh();
				refreshed = true;
			}
		};
		managedForm.addPart(part);
		part.markStale();
	}

	@AfterEach
	public void tearDown() {
		if (!shell.isDisposed()) {
			managedForm.dispose();
			shell.dispose();
		}
	}

	@Test
	public void testRefreshFromOtherThread() throws InterruptedException {
		refreshFromOtherThread();
		processEvents();
		assertTrue(refreshed);
	}

	@Test
	public void testQueuedRefreshIsIgnoredAfterDispose() throws InterruptedException {
		refreshFromOtherThread();
		managedForm.dispose();
		shell.dispose();
		processEvents();
		assertFalse(refreshed);
	}

	private void refreshFromOtherThread() throws InterruptedException {
		Thread thread = new Thread(managedForm::refresh);
		thread.start();
		thread.join();
	}

	private static void processEvents() {
		Display display = Display.getCurrent();
		while (display.readAndDispatch()) {
			// process all pending events
		}
	}
}
