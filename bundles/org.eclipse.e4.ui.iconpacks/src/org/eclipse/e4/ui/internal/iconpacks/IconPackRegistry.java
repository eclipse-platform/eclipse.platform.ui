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

import java.net.URL;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.eclipse.core.runtime.ContributorFactoryOSGi;
import org.eclipse.core.runtime.IConfigurationElement;
import org.eclipse.core.runtime.IExtensionRegistry;
import org.eclipse.core.runtime.ILog;
import org.osgi.framework.Bundle;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * Reads the icon packs contributed to the
 * <code>org.eclipse.e4.ui.iconpacks.iconPacks</code> extension point and finds
 * the replacements of the icon packs enabled in the preferences. The enabled
 * packs are read on the first lookup, not on construction: SCR may create this
 * component inside the instance location's service event, while the location's
 * monitor is held.
 */
@Component(service = IconPackRegistry.class)
public final class IconPackRegistry {

	/** ID of the icon packs extension point. */
	public static final String EXTENSION_POINT_ID = "org.eclipse.e4.ui.iconpacks.iconPacks"; //$NON-NLS-1$

	private static final String ELEMENT_ICON_PACK = "iconPack"; //$NON-NLS-1$
	private static final String ATTRIBUTE_ID = "id"; //$NON-NLS-1$
	private static final String ATTRIBUTE_NAME = "name"; //$NON-NLS-1$
	private static final String ATTRIBUTE_DESCRIPTION = "description"; //$NON-NLS-1$
	private static final String ATTRIBUTE_MAPPING = "mapping"; //$NON-NLS-1$
	private static final String ATTRIBUTE_APPEARANCE = "appearance"; //$NON-NLS-1$

	private final IExtensionRegistry registry;
	private final IconPackPreferences preferences;

	/** The enabled packs in order of precedence. */
	private volatile List<IconPackReplacements> enabledPacks;

	@Activate
	public IconPackRegistry(@Reference IExtensionRegistry registry, @Reference IconPackPreferences preferences) {
		this.registry = registry;
		this.preferences = preferences;
	}

	/**
	 * @return all contributed icon packs, sorted by name
	 */
	public List<IconPack> getIconPacks() {
		return readIconPacks(registry.getConfigurationElementsFor(EXTENSION_POINT_ID));
	}

	/**
	 * @param key the key of the original icon including its file extension
	 * @return the URL of the replacement icon, or <code>null</code> if no enabled
	 *         pack replaces the icon. The first enabled pack replacing the icon
	 *         wins; within a pack, the key with extension wins over the key
	 *         without. Packs made for another appearance than the active theme's
	 *         are skipped.
	 */
	public URL findReplacement(IconKey key) {
		List<IconPackReplacements> packs = getEnabledPacks();
		if (packs.isEmpty()) {
			return null;
		}
		IconKey withoutExtension = key.withoutExtension();
		for (IconPackReplacements pack : packs) {
			URL replacement = pack.find(key, withoutExtension);
			if (replacement != null) {
				return replacement;
			}
		}
		return null;
	}

	private List<IconPackReplacements> getEnabledPacks() {
		List<IconPackReplacements> result = enabledPacks;
		if (result == null) {
			result = loadEnabledPacks();
			enabledPacks = result;
		}
		return result;
	}

	private List<IconPackReplacements> loadEnabledPacks() {
		List<IconPack> available = getIconPacks();
		IconPack.Appearance themeAppearance = preferences.getThemeAppearance();
		List<IconPackReplacements> result = new ArrayList<>();
		for (String id : preferences.getEnabledIconPackIds()) {
			Optional<IconPack> iconPack = available.stream().filter(pack -> pack.getId().equals(id)).findFirst();
			if (iconPack.isPresent()) {
				if (iconPack.get().appliesTo(themeAppearance)) {
					result.add(new IconPackReplacements(iconPack.get().loadReplacements()));
				}
			} else {
				log().warn("Enabled icon pack '" + id + "' in preference " + IconPackPreferences.QUALIFIER + '/' //$NON-NLS-1$ //$NON-NLS-2$
						+ IconPackPreferences.ENABLED_ICON_PACKS + " is not installed"); //$NON-NLS-1$
			}
		}
		return List.copyOf(result);
	}

	/**
	 * The loaded replacements of an enabled icon pack, by the key of the original
	 * icon with or without file extension.
	 */
	private record IconPackReplacements(Map<IconKey, URL> byKey) {

		URL find(IconKey key, IconKey withoutExtension) {
			URL replacement = byKey.get(key);
			return replacement != null ? replacement : byKey.get(withoutExtension);
		}
	}

	/**
	 * @param elements the configuration elements contributed to the icon packs
	 *                 extension point
	 * @return the valid icon packs defined by the elements, sorted by name; for
	 *         duplicate IDs only the first pack is kept
	 */
	static List<IconPack> readIconPacks(IConfigurationElement[] elements) {
		List<IconPack> iconPacks = new ArrayList<>();
		Set<String> ids = new HashSet<>();
		for (IConfigurationElement element : elements) {
			if (!ELEMENT_ICON_PACK.equals(element.getName())) {
				continue;
			}
			IconPack iconPack = readIconPack(element);
			if (iconPack == null) {
				continue;
			}
			if (!ids.add(iconPack.getId())) {
				log().warn("Ignoring icon pack with duplicate ID '" + iconPack.getId() + "' contributed by " //$NON-NLS-1$ //$NON-NLS-2$
						+ iconPack.getContributorName());
				continue;
			}
			iconPacks.add(iconPack);
		}
		iconPacks.sort(Comparator.comparing(IconPack::getName, String.CASE_INSENSITIVE_ORDER));
		return iconPacks;
	}

	private static IconPack readIconPack(IConfigurationElement element) {
		String contributor = element.getContributor().getName();
		String id = element.getAttribute(ATTRIBUTE_ID);
		String name = element.getAttribute(ATTRIBUTE_NAME);
		String mapping = element.getAttribute(ATTRIBUTE_MAPPING);
		if (isBlank(id) || isBlank(name) || isBlank(mapping)) {
			log().error("Ignoring icon pack without id, name or mapping contributed by " + contributor); //$NON-NLS-1$
			return null;
		}
		Bundle bundle = ContributorFactoryOSGi.resolve(element.getContributor());
		if (bundle == null) {
			log().error("Ignoring icon pack '" + id + "' because its bundle cannot be resolved: " + contributor); //$NON-NLS-1$ //$NON-NLS-2$
			return null;
		}
		String appearance = element.getAttribute(ATTRIBUTE_APPEARANCE);
		IconPack.Appearance parsedAppearance = null;
		if (!isBlank(appearance)) {
			try {
				parsedAppearance = IconPack.Appearance.valueOf(appearance.trim().toUpperCase(Locale.ROOT));
			} catch (IllegalArgumentException e) {
				log().error("Ignoring icon pack '" + id + "' with invalid appearance '" + appearance //$NON-NLS-1$ //$NON-NLS-2$
						+ "' contributed by " + contributor); //$NON-NLS-1$
				return null;
			}
		}
		return new IconPack(id.trim(), name.trim(), element.getAttribute(ATTRIBUTE_DESCRIPTION), bundle,
				mapping.trim(), parsedAppearance);
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}

	private static ILog log() {
		return ILog.of(IconPackRegistry.class);
	}
}
