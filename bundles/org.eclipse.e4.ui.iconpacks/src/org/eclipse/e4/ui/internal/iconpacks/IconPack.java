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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

import org.eclipse.core.runtime.ILog;
import org.osgi.framework.Bundle;

/**
 * An icon pack contributed via the <code>org.eclipse.e4.ui.iconpacks.iconPacks</code>
 * extension point. It replaces original icons, identified by
 * <code>&lt;bundle symbolic name&gt;/&lt;path in bundle&gt;</code>, with icons
 * contained in the contributing bundle.
 * <p>
 * The replacements are defined in a mapping file in properties format, whose
 * keys are the original icons and whose values are the paths of the
 * replacement icons inside the contributing bundle:
 * </p>
 *
 * <pre>
 * org.eclipse.ui/icons/full/etool16/copy_edit.svg = icons/copy.svg
 * </pre>
 */
public final class IconPack {

	/** The appearance of the themes an icon pack is made for. */
	public enum Appearance {
		LIGHT, DARK
	}

	private final String id;
	private final String name;
	private final String description;
	private final Bundle bundle;
	private final String mappingPath;
	private final Appearance appearance;

	/**
	 * @param id          the unique ID of the pack
	 * @param name        the name of the pack as shown to the user
	 * @param description the description of the pack, or <code>null</code>
	 * @param bundle      the bundle containing the mapping file and the
	 *                    replacement icons
	 * @param mappingPath the path of the mapping file inside the bundle
	 */
	public IconPack(String id, String name, String description, Bundle bundle, String mappingPath) {
		this(id, name, description, bundle, mappingPath, null);
	}

	/**
	 * @param id          the unique ID of the pack
	 * @param name        the name of the pack as shown to the user
	 * @param description the description of the pack, or <code>null</code>
	 * @param bundle      the bundle containing the mapping file and the
	 *                    replacement icons
	 * @param mappingPath the path of the mapping file inside the bundle
	 * @param appearance  the appearance of the themes the pack is made for, or
	 *                    <code>null</code> if it is made for all themes
	 */
	public IconPack(String id, String name, String description, Bundle bundle, String mappingPath,
			Appearance appearance) {
		this.id = Objects.requireNonNull(id);
		this.name = Objects.requireNonNull(name);
		this.description = description;
		this.bundle = Objects.requireNonNull(bundle);
		this.mappingPath = Objects.requireNonNull(mappingPath);
		this.appearance = appearance;
	}

	public String getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	/**
	 * @return the description of the pack, or <code>null</code> if it has none
	 */
	public String getDescription() {
		return description;
	}

	/**
	 * @return the appearance of the themes the pack is made for, or
	 *         <code>null</code> if it is made for all themes
	 */
	public Appearance getAppearance() {
		return appearance;
	}

	/**
	 * @return whether the pack is applied while a theme with the given appearance
	 *         is active
	 */
	public boolean appliesTo(Appearance themeAppearance) {
		return appearance == null || appearance == themeAppearance;
	}

	/**
	 * @return the symbolic name of the bundle providing the pack
	 */
	public String getContributorName() {
		return bundle.getSymbolicName();
	}

	/**
	 * Reads the mapping file of this pack. Entries whose replacement icon is empty,
	 * ends with a slash or does not exist are logged and skipped, as is a
	 * malformed mapping file.
	 *
	 * @return the replacement URLs by the key of the original icon, with or
	 *         without image file extension
	 */
	public Map<IconKey, URL> loadReplacements() {
		URL mappingURL = bundle.getEntry(mappingPath);
		if (mappingURL == null) {
			log().error("Mapping file '" + mappingPath + "' of icon pack '" + id + "' not found in bundle " //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
					+ bundle.getSymbolicName());
			return Collections.emptyMap();
		}
		Properties mapping = new Properties();
		try (InputStream in = mappingURL.openStream();
				Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
			mapping.load(reader);
		} catch (IOException | IllegalArgumentException e) {
			log().error("Cannot read mapping file of icon pack '" + id + "'", e); //$NON-NLS-1$ //$NON-NLS-2$
			return Collections.emptyMap();
		}
		Map<IconKey, URL> replacements = new HashMap<>();
		for (String original : mapping.stringPropertyNames()) {
			String replacementPath = mapping.getProperty(original).trim();
			IconKey key = IconKey.parse(original);
			if (key == null) {
				log().warn("Ignoring invalid original icon '" + original + "' in icon pack '" + id + "'"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
				continue;
			}
			if (replacementPath.isEmpty() || replacementPath.endsWith("/")) { //$NON-NLS-1$
				log().warn("Ignoring invalid replacement icon '" + replacementPath + "' for '" + original //$NON-NLS-1$ //$NON-NLS-2$
						+ "' in icon pack '" + id + "'"); //$NON-NLS-1$ //$NON-NLS-2$
				continue;
			}
			URL replacement = bundle.getEntry(replacementPath);
			if (replacement == null) {
				log().warn("Replacement icon '" + replacementPath + "' of icon pack '" + id + "' not found"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
				continue;
			}
			if (replacements.put(key, replacement) != null) {
				log().warn("Icon '" + key + "' is mapped more than once in icon pack '" + id + "'"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$
			}
		}
		return replacements;
	}

	private static ILog log() {
		return ILog.of(IconPack.class);
	}

	// the registry ignores packs with duplicate IDs, so the ID identifies a pack
	@Override
	public boolean equals(Object obj) {
		return obj instanceof IconPack other && id.equals(other.id);
	}

	@Override
	public int hashCode() {
		return id.hashCode();
	}

	@Override
	public String toString() {
		return "IconPack[" + id + "]"; //$NON-NLS-1$ //$NON-NLS-2$
	}
}
