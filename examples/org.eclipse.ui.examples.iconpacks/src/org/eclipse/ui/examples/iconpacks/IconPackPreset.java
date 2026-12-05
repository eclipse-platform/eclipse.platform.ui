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
package org.eclipse.ui.examples.iconpacks;

import java.util.Arrays;
import java.util.List;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.osgi.service.prefs.BackingStoreException;

/**
 * Combinations of the example icon packs, each showing how packs are combined
 * and which pack wins for overlapping icons. A preset is applied by storing the
 * enabled icon packs in the preference read by the icon pack runtime, see
 * <code>docs/IconPacks.md</code>.
 */
enum IconPackPreset {

	RED_GREEN_BLUE("redGreenBlue", Packs.RED, Packs.GREEN, Packs.BLUE), //$NON-NLS-1$
	BLUE_GREEN_RED("blueGreenRed", Packs.BLUE, Packs.GREEN, Packs.RED), //$NON-NLS-1$
	GREEN_ONLY("greenOnly", Packs.GREEN), //$NON-NLS-1$
	NONE("none"); //$NON-NLS-1$

	private static final class Packs {
		static final String RED = "org.eclipse.ui.examples.iconpacks.red"; //$NON-NLS-1$
		static final String GREEN = "org.eclipse.ui.examples.iconpacks.green"; //$NON-NLS-1$
		static final String BLUE = "org.eclipse.ui.examples.iconpacks.blue"; //$NON-NLS-1$
	}

	private static final String PREFERENCE_QUALIFIER = "org.eclipse.e4.ui.iconpacks"; //$NON-NLS-1$
	private static final String ENABLED_ICON_PACKS = "enabledIconPacks"; //$NON-NLS-1$

	private final String id;
	private final List<String> iconPackIds;

	IconPackPreset(String id, String... iconPackIds) {
		this.id = id;
		this.iconPackIds = List.of(iconPackIds);
	}

	/**
	 * @param id the ID of a preset as used in the command parameter
	 * @return the preset with the given ID, or <code>null</code> if there is none
	 */
	static IconPackPreset fromId(String id) {
		return Arrays.stream(values()).filter(preset -> preset.id.equals(id)).findFirst().orElse(null);
	}

	/**
	 * @return the preset matching the enabled icon packs, or <code>null</code> if
	 *         the enabled icon packs match no preset
	 */
	static IconPackPreset getCurrent() {
		String value = Platform.getPreferencesService().getString(PREFERENCE_QUALIFIER, ENABLED_ICON_PACKS, "", //$NON-NLS-1$
				null);
		List<String> enabledIds = Arrays.stream(value.split(",")).map(String::trim).filter(s -> !s.isEmpty()) //$NON-NLS-1$
				.toList();
		return Arrays.stream(values()).filter(preset -> preset.iconPackIds.equals(enabledIds)).findFirst()
				.orElse(null);
	}

	/**
	 * @return the preset following this one, wrapping around after the last one
	 */
	IconPackPreset next() {
		IconPackPreset[] presets = values();
		return presets[(ordinal() + 1) % presets.length];
	}

	/**
	 * Enables the icon packs of this preset. They take effect after a restart.
	 *
	 * @throws BackingStoreException if the preference cannot be stored
	 */
	void store() throws BackingStoreException {
		IEclipsePreferences preferences = InstanceScope.INSTANCE.getNode(PREFERENCE_QUALIFIER);
		preferences.put(ENABLED_ICON_PACKS, String.join(",", iconPackIds)); //$NON-NLS-1$
		preferences.flush();
	}
}
