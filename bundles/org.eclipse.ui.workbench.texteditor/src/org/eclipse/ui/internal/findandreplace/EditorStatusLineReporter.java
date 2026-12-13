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

import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.internal.findandreplace.status.FindAllStatus;
import org.eclipse.ui.internal.findandreplace.status.FindStatus;
import org.eclipse.ui.internal.findandreplace.status.IFindReplaceStatus;
import org.eclipse.ui.internal.findandreplace.status.NoStatus;
import org.eclipse.ui.internal.findandreplace.status.ReplaceAllStatus;
import org.eclipse.ui.internal.texteditor.NLSUtility;

import org.eclipse.ui.texteditor.IEditorStatusLine;

/**
 * Reports the outcome of find/replace operations in the status line of the
 * active editor.
 */
public final class EditorStatusLineReporter {

	private EditorStatusLineReporter() {
	}

	/**
	 * Shows the outcome of a find/replace operation in the status line of the
	 * active editor (see {@link #getMessage(IFindReplaceStatus, String)}).
	 *
	 * @param status     the status of the operation
	 * @param findString the string that was searched for
	 */
	public static void report(IFindReplaceStatus status, String findString) {
		String message = getMessage(status, findString);
		if (message != null) {
			IEditorStatusLine statusLine = getEditorStatusLine();
			if (statusLine != null) {
				statusLine.setMessage(false, message, null);
			}
		}
	}

	/**
	 * Returns the message that reports the outcome of a find/replace operation in
	 * the status line. A successful search clears the status line. Outcomes that
	 * are not reported there, such as invalid input or a read-only target, leave
	 * the status line unchanged.
	 *
	 * @param status     the status of the operation
	 * @param findString the string that was searched for
	 * @return the message to show, an empty string to clear the status line, or
	 *         <code>null</code> to leave it unchanged
	 */
	public static String getMessage(IFindReplaceStatus status, String findString) {
		if (status instanceof FindStatus findStatus) {
			return switch (findStatus.getMessageCode()) {
			case NO_MATCH -> NLSUtility.format(FindReplaceMessages.FindReplace_Status_noMatchWithValue_label,
					findString);
			case WRAPPED -> FindReplaceMessages.FindReplace_Status_wrapped_label;
			case READONLY -> null;
			};
		}
		if (status instanceof ReplaceAllStatus || status instanceof FindAllStatus) {
			return status.accept(new FindReplaceLogicMessageGenerator());
		}
		if (status instanceof NoStatus) {
			return ""; //$NON-NLS-1$
		}
		return null;
	}

	private static IEditorStatusLine getEditorStatusLine() {
		IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
		if (window == null) {
			return null;
		}
		IWorkbenchPage page = window.getActivePage();
		if (page == null) {
			return null;
		}
		IEditorPart editor = page.getActiveEditor();
		if (editor == null) {
			return null;
		}
		return editor.getAdapter(IEditorStatusLine.class);
	}

}
