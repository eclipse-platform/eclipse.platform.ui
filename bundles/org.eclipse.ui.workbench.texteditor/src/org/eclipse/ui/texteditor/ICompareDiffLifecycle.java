/*******************************************************************************
 * Copyright (c) 2026 IBM Corporation and others.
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
package org.eclipse.ui.texteditor;

import org.eclipse.ui.IEditorInput;

/**
 * Handles lifecycle notifications for compared-with context shown by an editor.
 *
 * @since 3.25
 */
public interface ICompareDiffLifecycle {

	/**
	 * Clears compare-context information for the given editor input.
	 *
	 * @param input the input whose compare context ended
	 */
	void clearCompareDiff(IEditorInput input);
}
