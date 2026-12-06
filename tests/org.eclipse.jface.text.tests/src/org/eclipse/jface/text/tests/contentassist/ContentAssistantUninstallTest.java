/*******************************************************************************
 * Copyright (c) 2026 vogella GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.jface.text.tests.contentassist;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import org.junit.jupiter.api.Test;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Shell;

import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.TextViewer;
import org.eclipse.jface.text.contentassist.ContentAssistant;

public class ContentAssistantUninstallTest {

	@Test
	public void testUninstallTwice() {
		Shell shell= new Shell();
		try {
			TextViewer viewer= new TextViewer(shell, SWT.NONE);
			viewer.setDocument(new Document());
			ContentAssistant assistant= new ContentAssistant();
			assistant.install(viewer);
			assistant.uninstall();
			assertDoesNotThrow(assistant::uninstall);
		} finally {
			shell.dispose();
		}
	}
}
