/*******************************************************************************
 * Copyright (c) 2026 Eclipse Foundation and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Eclipse Foundation - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.ide;

/**
 * The workspace selection state an {@link IWorkspaceLauncher} reads and
 * updates.
 *
 * @since 3.25
 * @noimplement This interface is not intended to be implemented by clients.
 * @noextend This interface is not intended to be extended by clients.
 */
public interface IWorkspaceLaunchData {

	/**
	 * Returns the workspace path to use if no other information exists, never
	 * {@code null}.
	 */
	String getInitialDefault();

	/**
	 * Returns the selected workspace path, or {@code null} if nothing is
	 * selected.
	 */
	String getSelection();

	/**
	 * Records the selected workspace path, {@code null} clears the selection.
	 */
	void workspaceSelected(String dir);

	/**
	 * Returns whether the workspace selection should be prompted on startup.
	 */
	boolean getShowDialog();

	/**
	 * Sets whether the workspace selection should be prompted on startup.
	 */
	void setShowDialog(boolean showDialog);

	/**
	 * Returns the recently used workspace paths, most recent first; trailing
	 * elements may be {@code null}.
	 */
	String[] getRecentWorkspaces();
}
