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

import org.eclipse.jface.internal.provisional.resource.IImageURLModifier;
import org.osgi.framework.Bundle;
import org.osgi.framework.BundleContext;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

/**
 * Replaces image URLs with the icons of the enabled icon packs. The E4
 * workbench installs this service in JFace.
 * <p>
 * The service is only registered once the workspace has been chosen, as it
 * depends on the {@link IconPackRegistry}, which depends on the
 * {@link IconPackPreferences}. The enabled packs are read on the first image
 * load after that. Images loaded
 * before, e.g., in the workspace selection dialog, are not reloaded and keep
 * their original icons at the zoom levels already rendered. Changing the
 * enabled packs takes effect after a restart.
 * </p>
 */
@Component(service = IImageURLModifier.class)
public class IconPackImageURLModifier implements IImageURLModifier {

	private final BundleContext bundleContext;
	private final IconPackRegistry iconPacks;

	@Activate
	public IconPackImageURLModifier(BundleContext context, @Reference IconPackRegistry iconPacks) {
		this.bundleContext = context;
		this.iconPacks = iconPacks;
	}

	@Override
	public URL modifyURL(URL originalURL) {
		IconKey key = IconKey.fromURL(originalURL, this::getSymbolicName);
		return key == null ? null : iconPacks.findReplacement(key);
	}

	private String getSymbolicName(long bundleId) {
		Bundle bundle = bundleContext.getBundle(bundleId);
		return bundle == null ? null : bundle.getSymbolicName();
	}
}
