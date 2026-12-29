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
package org.eclipse.ui.internal.ide;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IConfigurationElement;
import org.eclipse.core.runtime.IProduct;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.UserScope;
import org.eclipse.ui.ide.IWorkspaceLauncher;
import org.osgi.service.prefs.BackingStoreException;

/**
 * Finds the configured workspace launcher among the
 * {@code org.eclipse.ui.ide.workspaceLaunchers} contributions.
 */
public final class WorkspaceLauncherRegistry {

	/** Product property naming the workspace launcher to use. */
	public static final String PRODUCT_PROPERTY = "workspaceLauncher"; //$NON-NLS-1$

	/** System property overriding the preference and the product property. */
	public static final String SYSTEM_PROPERTY = "eclipse.workspaceLauncher"; //$NON-NLS-1$

	/** Per-product user scope preference holding the user's choice. */
	public static final String PREFERENCE_KEY = "WORKSPACE_LAUNCHER"; //$NON-NLS-1$

	/** Id selecting the classic workspace selection dialog. */
	public static final String CLASSIC_ID = "classic"; //$NON-NLS-1$

	private static final String EXTENSION_POINT_ID = IDEWorkbenchPlugin.IDE_WORKBENCH + ".workspaceLaunchers"; //$NON-NLS-1$

	/** A contributed launcher as shown to the user. */
	public record Launcher(String id, String label) {
	}

	private WorkspaceLauncherRegistry() {
	}

	/**
	 * Returns the launcher id from the system property, the preference or the
	 * product property, in this order, or {@code null} if none is set.
	 */
	public static String getConfiguredLauncherId() {
		return selectLauncherId(System.getProperty(SYSTEM_PROPERTY), getPreferenceLauncherId(),
				getProductLauncherId(), WorkspaceLauncherRegistry::isInstalled);
	}

	/**
	 * Returns the first set id of the system property, the preference and the
	 * product property, skipping a preferred launcher that is not installed.
	 */
	public static String selectLauncherId(String systemId, String preferenceId, String productId,
			Predicate<String> isInstalled) {
		String id = resolveLauncherId(systemId);
		if (id != null) {
			return id;
		}
		// the user scope is shared by all installations of the product, which may lack the launcher
		id = resolveLauncherId(preferenceId);
		if (id != null && (CLASSIC_ID.equals(id) || isInstalled.test(id))) {
			return id;
		}
		return resolveLauncherId(productId);
	}

	/**
	 * Returns the first of the given ids that is set, or {@code null}.
	 */
	public static String resolveLauncherId(String... candidates) {
		for (String id : candidates) {
			if (id != null && !id.isBlank()) {
				return id.trim();
			}
		}
		return null;
	}

	/**
	 * Returns whether the system property overrides the user's choice.
	 */
	public static boolean isOverriddenBySystemProperty() {
		return resolveLauncherId(System.getProperty(SYSTEM_PROPERTY)) != null;
	}

	/**
	 * Returns the launcher id of the running product, or {@code null}.
	 */
	public static String getProductLauncherId() {
		IProduct product = Platform.getProduct();
		return product != null ? product.getProperty(PRODUCT_PROPERTY) : null;
	}

	/**
	 * Returns the launcher id stored in the preference, or {@code null}.
	 */
	public static String getPreferenceLauncherId() {
		return getPreferences().get(PREFERENCE_KEY, null);
	}

	/**
	 * Stores the user's launcher choice, {@code null} removes it.
	 */
	public static void setPreferenceLauncherId(String id) {
		IEclipsePreferences node = getPreferences();
		if (id == null) {
			node.remove(PREFERENCE_KEY);
		} else {
			node.put(PREFERENCE_KEY, id);
		}
		try {
			node.flush();
		} catch (BackingStoreException e) {
			IDEWorkbenchPlugin.log("Failed to store the workspace launcher preference", e); //$NON-NLS-1$
		}
	}

	/**
	 * Returns the user scope node of the running product, or of the application
	 * if there is no product.
	 */
	public static IEclipsePreferences getPreferences() {
		IEclipsePreferences node = UserScope.INSTANCE.getNode(IDEWorkbenchPlugin.IDE_WORKBENCH);
		IProduct product = Platform.getProduct();
		String productOrAppId = product != null ? product.getId() : System.getProperty("eclipse.application"); //$NON-NLS-1$
		return productOrAppId != null ? (IEclipsePreferences) node.node(productOrAppId) : node;
	}

	/**
	 * Returns the contributed launchers, labelled by their id if they have no
	 * label.
	 */
	public static List<Launcher> getLaunchers() {
		List<Launcher> launchers = new ArrayList<>();
		for (IConfigurationElement element : getElements()) {
			String id = element.getAttribute("id"); //$NON-NLS-1$
			String label = element.getAttribute("label"); //$NON-NLS-1$
			launchers.add(new Launcher(id, label != null && !label.isBlank() ? label : id));
		}
		return launchers;
	}

	private static boolean isInstalled(String id) {
		for (IConfigurationElement element : getElements()) {
			if (id.equals(element.getAttribute("id"))) { //$NON-NLS-1$
				return true;
			}
		}
		return false;
	}

	private static IConfigurationElement[] getElements() {
		return Platform.getExtensionRegistry().getConfigurationElementsFor(EXTENSION_POINT_ID);
	}

	/**
	 * Creates the configured launcher, or returns {@code null} if the classic
	 * dialog is configured or the configured id is unknown.
	 */
	public static IWorkspaceLauncher createConfiguredLauncher() throws CoreException {
		String id = getConfiguredLauncherId();
		if (id == null || CLASSIC_ID.equals(id)) {
			return null;
		}
		for (IConfigurationElement element : getElements()) {
			if (id.equals(element.getAttribute("id"))) { //$NON-NLS-1$
				if (element.createExecutableExtension("class") instanceof IWorkspaceLauncher launcher) { //$NON-NLS-1$
					return launcher;
				}
				throw new CoreException(Status.error(
						"Workspace launcher '" + id + "' does not implement " + IWorkspaceLauncher.class.getName())); //$NON-NLS-1$ //$NON-NLS-2$
			}
		}
		IDEWorkbenchPlugin.getDefault().getLog().log(Status.warning(
				"Workspace launcher '" + id + "' was not found; using the default workspace selection dialog.")); //$NON-NLS-1$ //$NON-NLS-2$
		return null;
	}
}
