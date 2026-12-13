/*******************************************************************************
 * Copyright (c) 2026 Vector Informatik GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Vector Informatik GmbH - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.internal.findandreplace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.text.MessageFormat;
import java.util.regex.PatternSyntaxException;

import org.junit.jupiter.api.Test;

import org.eclipse.ui.internal.findandreplace.status.FindAllStatus;
import org.eclipse.ui.internal.findandreplace.status.FindStatus;
import org.eclipse.ui.internal.findandreplace.status.InvalidRegExStatus;
import org.eclipse.ui.internal.findandreplace.status.NoStatus;
import org.eclipse.ui.internal.findandreplace.status.ReplaceAllStatus;

public class EditorStatusLineReporterTest {

	private static final String FIND_STRING= "foo";

	@Test
	public void testSearchWithoutMatchReportsSearchString() {
		assertEquals(MessageFormat.format(FindReplaceMessages.FindReplace_Status_noMatchWithValue_label, FIND_STRING),
				EditorStatusLineReporter.getMessage(new FindStatus(FindStatus.StatusCode.NO_MATCH), FIND_STRING));
	}

	@Test
	public void testWrappedSearchIsReported() {
		assertEquals(FindReplaceMessages.FindReplace_Status_wrapped_label,
				EditorStatusLineReporter.getMessage(new FindStatus(FindStatus.StatusCode.WRAPPED), FIND_STRING));
	}

	@Test
	public void testSuccessfulSearchClearsStatusLine() {
		assertEquals("", EditorStatusLineReporter.getMessage(new NoStatus(), FIND_STRING));
	}

	@Test
	public void testSelectAllReportsNumberOfSelections() {
		assertEquals(FindReplaceMessages.FindReplace_Status_selection_label,
				EditorStatusLineReporter.getMessage(new FindAllStatus(1), FIND_STRING));
		assertEquals(MessageFormat.format(FindReplaceMessages.FindReplace_Status_selections_label, 3),
				EditorStatusLineReporter.getMessage(new FindAllStatus(3), FIND_STRING));
	}

	@Test
	public void testReplaceAllReportsNumberOfReplacements() {
		assertEquals(FindReplaceMessages.FindReplace_Status_replacement_label,
				EditorStatusLineReporter.getMessage(new ReplaceAllStatus(1), FIND_STRING));
		assertEquals(MessageFormat.format(FindReplaceMessages.FindReplace_Status_replacements_label, 3),
				EditorStatusLineReporter.getMessage(new ReplaceAllStatus(3), FIND_STRING));
	}

	@Test
	public void testReadOnlyTargetLeavesStatusLineUnchanged() {
		assertNull(EditorStatusLineReporter.getMessage(new FindStatus(FindStatus.StatusCode.READONLY), FIND_STRING));
	}

	@Test
	public void testInvalidRegExLeavesStatusLineUnchanged() {
		InvalidRegExStatus status= new InvalidRegExStatus(new PatternSyntaxException("Unclosed group", "(", 1));
		assertNull(EditorStatusLineReporter.getMessage(status, FIND_STRING));
	}

}
