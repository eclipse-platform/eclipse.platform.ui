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

import org.eclipse.swt.widgets.Shell;

/**
 * Replaces the startup workspace selection dialog of the IDE application. It is
 * contributed through the {@code org.eclipse.ui.ide.workspaceLaunchers}
 * extension point and selected with the {@code workspaceLauncher} product
 * property or by the user; it runs before the workbench and the workspace are
 * available.
 *
 * @since 3.25
 */
public interface IWorkspaceLauncher {

	/**
	 * Lets the user select a workspace and records it with
	 * {@link IWorkspaceLaunchData#workspaceSelected(String)}. Unless {@code force}
	 * is set, an implementation should select a workspace without prompting when
	 * {@link IWorkspaceLaunchData#getShowDialog()} is {@code false}.
	 *
	 * @param parentShell the parent shell, may be {@code null}
	 * @param launchData  the workspace selection state to read and update
	 * @param force       {@code true} to prompt regardless of
	 *                    {@link IWorkspaceLaunchData#getShowDialog()}
	 * @return {@code true} if a workspace was selected, {@code false} if the user
	 *         cancelled
	 */
	boolean prompt(Shell parentShell, IWorkspaceLaunchData launchData, boolean force);
}
