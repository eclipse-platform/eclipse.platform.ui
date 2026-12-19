/*******************************************************************************
 * Copyright (c) 2018 Fabian Pfaff and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Fabian Pfaff - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.internal.ide;

import java.io.File;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class DirectoryProposalContentAssistTest extends DirectoryProposalContentAssistTestCase {

	@TempDir
	File folder;

	@Disabled // see Bug 540441 and Bug 275393
	@Test
	public void fileSeparatorOpensProposalPopup() throws Exception {
		getFieldAssistWindow().open();
		sendFocusInToControl();

		sendKeyEventToControl(File.separatorChar);
		waitForDirectoryContentAssist();

		assertTwoShellsUp();
	}

	@Disabled // see Bug 540441 and Bug 275393
	@Test
	public void opensProposalPopupWithSubfoldersAsProposals() throws Exception {
		new File(folder, "foo").mkdir();
		new File(folder, "bar").mkdir();

		getFieldAssistWindow().open();
		sendFocusInToControl();

		setControlContent(folder.getAbsolutePath());
		sendKeyEventToControl(File.separatorChar);
		waitForDirectoryContentAssist();

		assertProposalSize(2);
	}

}
