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

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.eclipse.core.runtime.preferences.IPreferencesService;
import org.eclipse.core.runtime.preferences.IScopeContext;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * Access to the preference that stores the enabled icon packs in the order of
 * their precedence. The preference is stored in the instance (workspace) scope;
 * products can define a default in their <code>plugin_customization.ini</code>:
 *
 * <pre>
 * org.eclipse.e4.ui.iconpacks/enabledIconPacks=first.pack.id,second.pack.id
 * </pre>
 * <p>
 * The service is only available once the instance location is set, as Equinox
 * registers the referenced bundle scope only then.
 * </p>
 */
@Component(service = IconPackPreferences.class)
public final class IconPackPreferences {

	/** Qualifier of the preference node. */
	public static final String QUALIFIER = "org.eclipse.e4.ui.iconpacks"; //$NON-NLS-1$

	/** Key of the comma-separated list of enabled icon pack IDs. */
	public static final String ENABLED_ICON_PACKS = "enabledIconPacks"; //$NON-NLS-1$

	private static final String SEPARATOR = ","; //$NON-NLS-1$

	private final IPreferencesService service;

	/**
	 * @param instanceLocationSet not used: reading the preferences requires the
	 *                            instance location to be set
	 */
	@Activate
	public IconPackPreferences(@Reference IPreferencesService service,
			@Reference(target = IScopeContext.BUNDLE_SCOPE_FILTER) IScopeContext instanceLocationSet) {
		this.service = service;
	}

	/**
	 * @return the IDs of the enabled icon packs, ordered by precedence
	 */
	public List<String> getEnabledIconPackIds() {
		return parse(service.getString(QUALIFIER, ENABLED_ICON_PACKS, "", null)); //$NON-NLS-1$
	}

	/**
	 * @param value a comma-separated list of icon pack IDs
	 * @return the distinct, non-empty IDs in the order of their first occurrence
	 */
	static List<String> parse(String value) {
		if (value == null || value.isBlank()) {
			return Collections.emptyList();
		}
		Set<String> ids = new LinkedHashSet<>();
		for (String id : value.split(SEPARATOR)) {
			String trimmed = id.trim();
			if (!trimmed.isEmpty()) {
				ids.add(trimmed);
			}
		}
		return List.copyOf(ids);
	}
}
