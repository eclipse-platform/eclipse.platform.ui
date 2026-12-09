/*******************************************************************************
 * Copyright (c) 2026 Vector Informatik GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.e4.ui.internal.iconpacks;

import java.util.List;

import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.prefs.BackingStoreException;

/**
 * Manages which of the installed icon packs are enabled and in which order of
 * precedence, e.g., for a preference page on which users choose icon packs.
 * Changes take effect after a restart.
 */
@Component(service = IconPackManager.class)
public final class IconPackManager {

	private final IconPackRegistry registry;
	private final IconPackPreferences preferences;

	@Activate
	public IconPackManager(@Reference IconPackRegistry registry, @Reference IconPackPreferences preferences) {
		this.registry = registry;
		this.preferences = preferences;
	}

	/**
	 * @return all installed icon packs, sorted by name
	 */
	public List<IconPack> getIconPacks() {
		return registry.getIconPacks();
	}

	/**
	 * @return the enabled icon packs that are installed, ordered by precedence
	 */
	public List<IconPack> getEnabledIconPacks() {
		return getInstalledIconPacks(preferences.getEnabledIconPackIds());
	}

	/**
	 * @return the icon packs that are enabled by default, e.g., by the
	 *         <code>plugin_customization.ini</code> of the product, and are
	 *         installed, ordered by precedence
	 */
	public List<IconPack> getDefaultEnabledIconPacks() {
		return getInstalledIconPacks(preferences.getDefaultEnabledIconPackIds());
	}

	/**
	 * Enables the given icon packs in the given order of precedence and disables
	 * all others.
	 *
	 * @param iconPacks the icon packs to enable, ordered by precedence
	 * @throws BackingStoreException if the enabled icon packs cannot be stored
	 */
	public void setEnabledIconPacks(List<IconPack> iconPacks) throws BackingStoreException {
		preferences.setEnabledIconPackIds(iconPacks.stream().map(IconPack::getId).toList());
	}

	private List<IconPack> getInstalledIconPacks(List<String> ids) {
		List<IconPack> installed = registry.getIconPacks();
		return ids.stream()
				.flatMap(id -> installed.stream().filter(iconPack -> iconPack.getId().equals(id)).findFirst().stream())
				.toList();
	}
}
