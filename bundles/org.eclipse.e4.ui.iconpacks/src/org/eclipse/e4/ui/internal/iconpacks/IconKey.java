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
import java.util.Arrays;
import java.util.Locale;
import java.util.Set;
import java.util.function.LongFunction;
import java.util.stream.Collectors;

/**
 * Identifies an original icon independently of the URL it is loaded from, by
 * the bundle containing it and its path in that bundle, as
 * <code>platform:/plugin/&lt;bundle&gt;/&lt;path&gt;</code> does. Without the
 * image file extension, see {@link #withoutExtension()}, a key identifies an
 * icon in all the formats a bundle provides it in, e.g., <code>a.png</code> and
 * <code>a.svg</code>.
 *
 * @param symbolicName the symbolic name of the bundle containing the icon
 * @param path         the path of the icon in the bundle, without leading
 *                     slash
 */
public record IconKey(String symbolicName, String path) {

	private static final String PLATFORM_PLUGIN_PREFIX = "/plugin/"; //$NON-NLS-1$
	private static final String PLATFORM_FRAGMENT_PREFIX = "/fragment/"; //$NON-NLS-1$
	private static final String FRAMEWORK_ID_SEPARATOR = ".fwk"; //$NON-NLS-1$
	private static final Set<String> PATH_VARIABLES = Set.of("$nl$", "$os$", "$ws$", "$arch$"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$
	private static final Set<String> IMAGE_EXTENSIONS = Set.of("png", "gif", "svg", "jpg", "jpeg", "bmp", "ico", "tif", "tiff"); //$NON-NLS-1$ //$NON-NLS-2$ //$NON-NLS-3$ //$NON-NLS-4$ //$NON-NLS-5$ //$NON-NLS-6$ //$NON-NLS-7$ //$NON-NLS-8$ //$NON-NLS-9$

	/**
	 * @throws IllegalArgumentException if the symbolic name is empty or contains
	 *                                  a slash, or if the path is empty or starts
	 *                                  with a slash
	 */
	public IconKey {
		if (!isValid(symbolicName, path)) {
			throw new IllegalArgumentException("Invalid icon key: " + symbolicName + '/' + path); //$NON-NLS-1$
		}
	}

	/**
	 * Computes the key of the icon loaded from the given URL. Supported are
	 * <code>platform:/plugin/</code>, <code>platform:/fragment/</code>,
	 * <code>bundleentry:</code> and <code>bundleresource:</code> URLs.
	 * <p>
	 * For <code>bundleresource:</code> URLs, as created by
	 * {@link Class#getResource(String)}, the path is relative to the bundle class
	 * path entry, which for most bundles is the bundle root.
	 * </p>
	 * <p>
	 * Path variables such as <code>$nl$</code> in <code>platform:</code> URLs are
	 * dropped, so that an icon declared as <code>$nl$/icons/a.svg</code> has the
	 * same key as <code>icons/a.svg</code>.
	 * </p>
	 *
	 * @param url                    the URL an image is loaded from
	 * @param bundleIdToSymbolicName resolves the ID of an installed bundle to its
	 *                               symbolic name, returns <code>null</code> for
	 *                               unknown IDs
	 * @return the key of the icon, or <code>null</code> if the URL does not
	 *         denote a resource of a bundle
	 */
	public static IconKey fromURL(URL url, LongFunction<String> bundleIdToSymbolicName) {
		String path = url.getPath();
		if (path == null) {
			return null;
		}
		switch (url.getProtocol()) {
		case "platform": //$NON-NLS-1$
			if (path.startsWith(PLATFORM_PLUGIN_PREFIX)) {
				return parse(path.substring(PLATFORM_PLUGIN_PREFIX.length()));
			}
			if (path.startsWith(PLATFORM_FRAGMENT_PREFIX)) {
				return parse(path.substring(PLATFORM_FRAGMENT_PREFIX.length()));
			}
			return null;
		case "bundleentry": //$NON-NLS-1$
		case "bundleresource": //$NON-NLS-1$
			long bundleId = parseBundleId(url.getHost());
			if (bundleId < 0) {
				return null;
			}
			String symbolicName = bundleIdToSymbolicName.apply(bundleId);
			return symbolicName == null ? null : of(symbolicName, path);
		default:
			return null;
		}
	}

	/**
	 * Parses a key as written in an icon pack mapping file, i.e.,
	 * <code>&lt;bundle&gt;/&lt;path&gt;</code>, ignoring surrounding whitespace,
	 * leading slashes and path variables such as <code>$nl$</code>.
	 *
	 * @param key the key to parse
	 * @return the key, or <code>null</code> if the text does not consist of a
	 *         bundle symbolic name and a path
	 */
	public static IconKey parse(String key) {
		String text = stripLeadingSlashes(removePathVariables(key.trim()));
		int separator = text.indexOf('/');
		return separator < 0 ? null : of(text.substring(0, separator), text.substring(separator + 1));
	}

	/**
	 * @return this key without the image file extension, e.g.,
	 *         <code>org.eclipse.ui/icons/a</code> for
	 *         <code>org.eclipse.ui/icons/a.svg</code>, or this key if it has no
	 *         image file extension
	 */
	public IconKey withoutExtension() {
		int dot = path.lastIndexOf('.');
		if (dot <= path.lastIndexOf('/') + 1) {
			return this;
		}
		String extension = path.substring(dot + 1).toLowerCase(Locale.ROOT);
		return IMAGE_EXTENSIONS.contains(extension) ? new IconKey(symbolicName, path.substring(0, dot)) : this;
	}

	/**
	 * @return the key as written in mapping files, i.e.,
	 *         <code>&lt;bundle&gt;/&lt;path&gt;</code>
	 */
	@Override
	public String toString() {
		return symbolicName + '/' + path;
	}

	private static IconKey of(String symbolicName, String path) {
		String relativePath = stripLeadingSlashes(path);
		return isValid(symbolicName, relativePath) ? new IconKey(symbolicName, relativePath) : null;
	}

	private static boolean isValid(String symbolicName, String path) {
		return !symbolicName.isEmpty() && symbolicName.indexOf('/') < 0 && !path.isEmpty() && path.charAt(0) != '/';
	}

	/**
	 * Parses the bundle ID from the host of a <code>bundleentry:</code> or
	 * <code>bundleresource:</code> URL, which has the form
	 * <code>&lt;bundle id&gt;.fwk&lt;framework hash&gt;</code>.
	 */
	private static long parseBundleId(String host) {
		if (host == null || host.isEmpty()) {
			return -1;
		}
		int separator = host.indexOf(FRAMEWORK_ID_SEPARATOR);
		String id = separator < 0 ? host : host.substring(0, separator);
		try {
			return Long.parseLong(id);
		} catch (NumberFormatException e) {
			return -1;
		}
	}

	private static String removePathVariables(String path) {
		if (path.indexOf('$') < 0) {
			return path;
		}
		return Arrays.stream(path.split("/", -1)).filter(segment -> !PATH_VARIABLES.contains(segment)) //$NON-NLS-1$
				.collect(Collectors.joining("/")); //$NON-NLS-1$
	}

	private static String stripLeadingSlashes(String path) {
		int start = 0;
		while (start < path.length() && path.charAt(start) == '/') {
			start++;
		}
		return path.substring(start);
	}
}
