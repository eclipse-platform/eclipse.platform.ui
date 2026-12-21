/*******************************************************************************
 * Copyright (c) 2000, 2017 IBM Corporation and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     IBM Corporation - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.tests.datatransfer;

import static org.eclipse.ui.tests.harness.util.UITestUtil.openTestWindow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.eclipse.core.resources.IContainer;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.tests.harness.FileSystemHelper;
import org.eclipse.ui.dialogs.IOverwriteQuery;
import org.eclipse.ui.tests.harness.util.CloseTestWindowsExtension;
import org.eclipse.ui.tests.harness.util.FileUtil;
import org.eclipse.ui.wizards.datatransfer.FileSystemStructureProvider;
import org.eclipse.ui.wizards.datatransfer.ImportOperation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(CloseTestWindowsExtension.class)
public class ImportOperationTest implements IOverwriteQuery {

	private static final String[] directoryNames = { "dir1", "dir2" };

	private static final String[] fileNames = { "file1.txt", "file2.txt" };

	private String localDirectory;

	private IProject project;

	private void createSubDirectory(String parentName, String newDirName)
			throws IOException {
		String newDirPath = parentName + File.separatorChar + newDirName;
		File newDir = new File(newDirPath);
		newDir.mkdir();
		for (int i = 0; i < directoryNames.length; i++) {
			createFile(newDirPath, fileNames[i]);
		}
	}

	private void createFile(String parentName, String filePath)
			throws IOException {
		String newFilePath = parentName + File.separatorChar + filePath;
		File newFile = new File(newFilePath);
		newFile.createNewFile();
	}

	@Override
	public String queryOverwrite(String pathString) {
		//Always return an empty String - we aren't
		//doing anything interesting
		return "";
	}

	@BeforeEach
	public final void setUp() throws Exception {
		Class<?> testClass = Class
				.forName("org.eclipse.ui.tests.datatransfer.ImportOperationTest");
		InputStream stream = testClass.getResourceAsStream("tests.ini");
		Properties properties = new Properties();
		properties.load(stream);
		localDirectory = properties.getProperty("localSource");
		setUpDirectory();
	}

	/**
	 * Set up the directories and files used for the test.
	 */

	private void setUpDirectory() throws IOException {
		File rootDirectory = new File(localDirectory);
		rootDirectory.mkdir();
		localDirectory = rootDirectory.getAbsolutePath();
		for (String directoryName : directoryNames) {
			createSubDirectory(localDirectory, directoryName);
		}
	}

	/**
	 * Tear down. Delete the project we created and all of the
	 * files on the file system.
	 */
	@AfterEach
	public final void tearDown() throws Exception {
		try {
			project.delete(true, true, null);
			File topDirectory = new File(localDirectory);
			FileSystemHelper.clear(topDirectory);
		} finally {
			project = null;
			localDirectory = null;
		}
	}

	@Test
	public void testGetStatus() throws Exception {
		project = FileUtil.createProject("ImportGetStatus");
		File element = new File(localDirectory);
		List<File> importElements = new ArrayList<>();
		importElements.add(element);
		ImportOperation operation = new ImportOperation(project.getFullPath(),
				FileSystemStructureProvider.INSTANCE, this, importElements);

		assertEquals(IStatus.OK, operation.getStatus().getCode());
	}

	@Test
	public void testImportList() throws Exception {
		project = FileUtil.createProject("ImportList");
		File element = new File(localDirectory);
		List<File> importElements = new ArrayList<>();
		importElements.add(element);
		ImportOperation operation = new ImportOperation(project.getFullPath(),
				FileSystemStructureProvider.INSTANCE, this, importElements);
		openTestWindow().run(true, true, operation);

		verifyFiles(directoryNames.length);
	}

	@Test
	public void testImportSource() throws Exception {
		project = FileUtil.createProject("ImportSource");
		ImportOperation operation = new ImportOperation(project.getFullPath(),
				new File(localDirectory), FileSystemStructureProvider.INSTANCE,
				this);
		openTestWindow().run(true, true, operation);
		verifyFiles(directoryNames.length);
	}

	@Test
	public void testImportSourceList() throws Exception {
		project = FileUtil.createProject("ImportSourceList");
		File element = new File(localDirectory + File.separator
				+ directoryNames[0]);
		List<File> importElements = new ArrayList<>();
		importElements.add(element);
		ImportOperation operation = new ImportOperation(project.getFullPath(),
				new File(localDirectory), FileSystemStructureProvider.INSTANCE,
				this, importElements);
		openTestWindow().run(true, true, operation);
		verifyFiles(importElements.size());
	}

	@Test
	public void testSetContext() throws Exception {
		project = FileUtil.createProject("ImportSetContext");
		File element = new File(localDirectory);
		List<File> importElements = new ArrayList<>();
		importElements.add(element);
		ImportOperation operation = new ImportOperation(project.getFullPath(),
				FileSystemStructureProvider.INSTANCE, this, importElements);

		operation.setContext(null);
		operation.setContext(openTestWindow().getShell());
	}

	@Test
	public void testSetCreateContainerStructure() throws Exception {
		project = FileUtil.createProject("ImportSetCreateContainerStructure");
		File element = new File(localDirectory);
		List<File> importElements = new ArrayList<>();
		importElements.add(element);
		ImportOperation operation = new ImportOperation(project.getFullPath(),
				FileSystemStructureProvider.INSTANCE, this, importElements);

		operation.setCreateContainerStructure(false);
		openTestWindow().run(true, true, operation);

		IPath path = IPath.fromOSString(localDirectory);
		IResource targetFolder = project.findMember(path.lastSegment());

		assertInstanceOf(IContainer.class, targetFolder, "Import failed");

		IResource[] resources = ((IContainer) targetFolder).members();
		assertEquals(directoryNames.length, resources.length, "Import failed to import all directories");
		for (IResource resource : resources) {
			assertInstanceOf(IContainer.class, resource, "Import failed");
			verifyFolder((IContainer) resource);
		}
	}

	@Test
	public void testSetFilesToImport() throws Exception {
		project = FileUtil.createProject("ImportSetFilesToImport");
		File element = new File(localDirectory + File.separator
				+ directoryNames[0]);
		ImportOperation operation = new ImportOperation(project.getFullPath(),
				new File(localDirectory), FileSystemStructureProvider.INSTANCE,
				this);
		List<File> importElements = new ArrayList<>();
		importElements.add(element);
		operation.setFilesToImport(importElements);
		openTestWindow().run(true, true, operation);
		verifyFiles(importElements.size());
	}

	@Test
	public void testSetOverwriteResources() throws Exception {
		project = FileUtil.createProject("ImportSetOverwriteResources");
		File element = new File(localDirectory);
		List<File> importElements = new ArrayList<>();
		importElements.add(element);
		ImportOperation operation = new ImportOperation(project.getFullPath(),
				FileSystemStructureProvider.INSTANCE, this, importElements);

		openTestWindow().run(true, true, operation);
		operation.setOverwriteResources(true);
		openTestWindow().run(true, true, operation);
	}

	/**
	 * Verifies that all files were imported.
	 *
	 * @param folderCount number of folders that were imported
	 * @throws CoreException
	 */
	private void verifyFiles(int folderCount) throws CoreException {
		IPath path = IPath.fromOSString(localDirectory);
		IResource targetFolder = project.findMember(path.makeRelative());

		assertInstanceOf(IContainer.class, targetFolder, "Import failed");

		IResource[] resources = ((IContainer) targetFolder).members();
		assertEquals(folderCount, resources.length, "Import failed to import all directories");
		for (IResource resource : resources) {
			assertInstanceOf(IContainer.class, resource, "Import failed");
			verifyFolder((IContainer) resource);
		}
	}

	/**
	 * Verifies that all files were imported into the specified folder.
	 *
	 * @throws CoreException
	 */
	private void verifyFolder(IContainer folder) throws CoreException {
		IResource[] files = folder.members();
		assertEquals(fileNames.length, files.length, "Import failed to import all files");
		for (String fileName : fileNames) {
			int k;
			for (k = 0; k < files.length; k++) {
				if (fileName.equals(files[k].getName())) {
					break;
				}
			}
			assertTrue(k < fileNames.length, "Import failed to import file " + fileName);
		}
	}
}
