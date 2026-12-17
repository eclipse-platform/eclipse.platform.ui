/*******************************************************************************
 * Copyright (c) 2026 Aleksandar Kurtakov and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Aleksandar Kurtakov - initial API and implementation
 *******************************************************************************/
package org.eclipse.urischeme.internal.registration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.eclipse.core.runtime.URIUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class TestUnitFileProvider {

	@Test
	public void testGetFilePathOfUnescapedFileUrl(@TempDir Path tempDir) throws Exception {
		Path home = Files.createDirectory(tempDir.resolve("with space % and ü"));

		String homeLocation = toUnescapedUrlString(home);

		// how RegistrationWindows passes it: escaped by URIUtil.fromString
		assertEquals(home.toString(),
				new FileProvider().getFilePath(URIUtil.toURL(URIUtil.fromString(homeLocation))));
	}

	/**
	 * Spells the path like the deprecated {@link File#toURL()}, which creates
	 * <code>eclipse.home.location</code>: no escaping, a leading slash before a
	 * drive letter and a trailing slash for directories.
	 */
	private static String toUnescapedUrlString(Path directory) {
		String path = directory.toAbsolutePath().toString().replace(File.separatorChar, '/');
		if (!path.startsWith("/")) {
			path = "/" + path;
		}
		return "file:" + path + "/";
	}
}
