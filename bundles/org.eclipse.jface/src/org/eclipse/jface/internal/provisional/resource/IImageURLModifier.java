/*******************************************************************************
 * Copyright (c) 2026 vogella GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Lars Vogel <Lars.Vogel@vogella.com> - initial API and implementation
 *******************************************************************************/
package org.eclipse.jface.internal.provisional.resource;

import java.net.URL;

/**
 * Rewrites image URLs before they are loaded, so icons can be substituted
 * without changing the code that creates the image descriptors. The E4
 * workbench installs the highest ranked OSGi service of this type.
 * <p>
 * An image descriptor adapted to {@link URL} still returns the original URL, so
 * a persisted URL keeps identifying the original image and is modified again
 * whenever it is loaded. The workbench persists such URLs in their durable
 * <code>platform:/plugin/</code> form, so the same image can reach the modifier
 * as <code>bundleentry:</code>, <code>bundleresource:</code> or
 * <code>platform:/plugin/</code> URL. Match it by bundle and path rather than by
 * the exact URL.
 * </p>
 *
 * @see ImageURLModifiers#setURLModifier(IImageURLModifier)
 */
@FunctionalInterface
public interface IImageURLModifier {

	/**
	 * Returns the URL to load instead of the given one, or <code>null</code> to
	 * keep it. Called for every image load, so it must be fast and thread-safe.
	 *
	 * @param originalURL the URL the image would be loaded from
	 * @return the replacement URL, or <code>null</code> to keep the original
	 */
	URL modifyURL(URL originalURL);
}
