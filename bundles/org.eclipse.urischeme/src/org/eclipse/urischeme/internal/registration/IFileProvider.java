/*******************************************************************************
 * Copyright (c) 2018, 2026 SAP SE and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 *
 * Contributors:
 *     SAP SE - initial version
 *     Aleksandar Kurtakov - use URI instead of the deprecated URL(String)
 *******************************************************************************/
package org.eclipse.urischeme.internal.registration;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.eclipse.core.runtime.URIUtil;
import org.eclipse.osgi.service.datalocation.Location;

/**
 *
 * Interface for file handling. E.g. read and write files.
 */
public interface IFileProvider {

	/**
	 * @see Files#readAllLines(java.nio.file.Path)
	 */
	List<String> readAllLines(String path) throws IOException;

	/**
	 * @see Files#write(java.nio.file.Path, byte[], java.nio.file.OpenOption...)
	 */
	void write(String path, byte[] bytes) throws IOException;

	/**
	 * @see Files#newBufferedReader(java.nio.file.Path)
	 */
	Reader newReader(String path) throws IOException;

	/**
	 * @see Files#newBufferedWriter(java.nio.file.Path, java.nio.file.OpenOption...)
	 */
	Writer newWriter(String path) throws IOException;

	/**
	 * @see Files#exists(java.nio.file.Path, java.nio.file.LinkOption...)
	 */
	boolean fileExists(String path);

	/**
	 * @see Files#isDirectory(java.nio.file.Path, java.nio.file.LinkOption...)
	 */
	boolean isDirectory(String path);

	/**
	 * @see Files#newDirectoryStream(Path, String)
	 */
	DirectoryStream<Path> newDirectoryStream(String path, String glob) throws IOException;

	/**
	 * Uses {@link URIUtil#toFile(URI)} and {@link File#getPath()} to get the path
	 * of a file URI. Parse unescaped URLs, created using the deprecated
	 * {@link File#toURL}, with {@link URIUtil#fromString(String)}.
	 * <p>
	 * This is required to normalize file paths retrieved from e.g. a
	 * {@link Location} URL or system properties like
	 * <code>eclipse.home.location</code>.
	 * <p>
	 * This uses the <code>java.io</code> instead of the <code>java.nio</code> API,
	 * because <code>java.nio</code> doesn't like paths such as
	 * <code>/c:/some/dir/</code> which where created by the deprecated
	 * {@link File#toURL}.
	 *
	 * @param uri the file URI
	 * @return the normalized file path according to the operating system file
	 *         system.
	 */
	String getFilePath(URI uri);

}
