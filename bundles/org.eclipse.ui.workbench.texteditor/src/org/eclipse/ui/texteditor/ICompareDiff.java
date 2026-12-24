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

/**
 * Immutable compare-context information consumed once from an
 * {@link IComparedWithProvider} and then owned by a single editor instance.
 *
 * @since 3.25
 */
public interface ICompareDiff {

	/**
	 * Returns the display label of the opposite compare side.
	 *
	 * @return the compared-with label, or <code>null</code>
	 */
	String getComparedWithLabel();
}
