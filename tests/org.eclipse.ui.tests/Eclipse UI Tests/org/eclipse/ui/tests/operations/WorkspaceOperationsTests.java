/*******************************************************************************
 * Copyright (c) 2005, 2020 IBM Corporation and others.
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
 *     Patrik Suzzi <psuzzi@gmail.com> - Bug 489250
 *     Vladimir Piskarev <pisv@1c.ru> - Bug 559539
 *******************************************************************************/

package org.eclipse.ui.tests.operations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.eclipse.core.commands.ExecutionException;
import org.eclipse.core.commands.operations.IOperationHistory;
import org.eclipse.core.commands.operations.IUndoContext;
import org.eclipse.core.filesystem.EFS;
import org.eclipse.core.filesystem.IFileStore;
import org.eclipse.core.filesystem.URIUtil;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.IWorkspaceRoot;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.tests.harness.FileSystemHelper;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.undo.AbstractWorkspaceOperation;
import org.eclipse.ui.ide.undo.CopyProjectOperation;
import org.eclipse.ui.ide.undo.CopyResourcesOperation;
import org.eclipse.ui.ide.undo.CreateFileOperation;
import org.eclipse.ui.ide.undo.CreateFolderOperation;
import org.eclipse.ui.ide.undo.CreateMarkersOperation;
import org.eclipse.ui.ide.undo.CreateProjectOperation;
import org.eclipse.ui.ide.undo.DeleteMarkersOperation;
import org.eclipse.ui.ide.undo.DeleteResourcesOperation;
import org.eclipse.ui.ide.undo.MoveProjectOperation;
import org.eclipse.ui.ide.undo.MoveResourcesOperation;
import org.eclipse.ui.ide.undo.UpdateMarkersOperation;
import org.eclipse.ui.internal.operations.AdvancedValidationUserApprover;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests the undo of various workspace operations. Uses the following workspace
 * structure to perform the tests
 *
 * <pre>
 *  TEST_PROJECT_NAME
 *  **TEST_FOLDER_NAME
 *  ****TEST_SUBFOLDER_NAME
 *  ******TEST_FILEINSUBFOLDER_NAME
 *  ****TEST_EMPTYFILE_NAME
 *  ****TEST_RANDOMFILE_NAME
 *  ****TEST_LINKEDFILE_NAME (linked to random location)
 *  ****TEST_LINKEDFOLDER_NAME (linked to random location)
 *  **TEST_FILEINPROJECT_NAME
 *  TEST_TARGETPROJECT_NAME
 * </pre>
 *
 * @since 3.3
 */
public class WorkspaceOperationsTests {

	IProject testProject, targetProject;

	IFolder testFolder, testSubFolder, testLinkedFolder;

	IFile emptyTestFile, testFileWithContent, testLinkedFile,
			testFileInSubFolder, testFileInProject;

	private final Set<IFileStore> storesToDelete = new HashSet<>();

	IOperationHistory history;

	IUndoContext context;

	private static Map<String, String> initialAttributes = new HashMap<>();
	static {
		initialAttributes.put("Attr1", "Attr1 1.0");
		initialAttributes.put("Attr2", "Attr2 1.0");
		initialAttributes.put("Attr3", "Attr3 1.0");
		initialAttributes.put("Attr4", "Attr4 1.0");
		initialAttributes.put("Attr5", "Attr5 1.0");
		initialAttributes.put("Attr6", "Attr6 1.0");
	}

	private static Map<String, String> updatedAttributes = new HashMap<>();
	static {
		updatedAttributes.put("Attr1", "Attr1 1.1");
		updatedAttributes.put("Attr2", "Attr2 1.1");
		updatedAttributes.put("Attr3", "Attr3 1.1");
		updatedAttributes.put("Attr4", "Attr4 1.1");
		updatedAttributes.put("Attr5", "Attr5 1.1");
		updatedAttributes.put("Attr7", "Attr7 1.0");
	}

	private static Map<String, String> mergedUpdatedAttributes = new HashMap<>();
	static {
		mergedUpdatedAttributes.put("Attr1", "Attr1 1.1");
		mergedUpdatedAttributes.put("Attr2", "Attr2 1.1");
		mergedUpdatedAttributes.put("Attr3", "Attr3 1.1");
		mergedUpdatedAttributes.put("Attr4", "Attr4 1.1");
		mergedUpdatedAttributes.put("Attr5", "Attr5 1.1");
		mergedUpdatedAttributes.put("Attr6", "Attr6 1.0");
		mergedUpdatedAttributes.put("Attr7", "Attr7 1.0");
	}

	private static List<String> fileNameExcludes = new ArrayList<>();
	static {
		fileNameExcludes.add(".project");
	}

	private static String CUSTOM_TYPE = "TestMarkerType";

	private static String FILE_CONTENTS_EMPTY = "";

	private static String TEST_PROJECT_NAME = "WorkspaceOperationsTests_Project";

	private static String TEST_TARGET_PROJECT_NAME = "WorkspaceOperationsTests_MoveCopyTarget";

	private static String TEST_FOLDER_NAME = "WorkspaceOperationsTests_Folder";

	private static String TEST_SUBFOLDER_NAME = "WorkspaceOperationsTests_SubFolder";

	private static String TEST_LINKEDFOLDER_NAME = "WorkspaceOperationsTests_LinkedFolder";

	private static String TEST_LINKEDFILE_NAME = "WorkspaceOperationTests_LinkedFile";

	private static String TEST_EMPTYFILE_NAME = "WorkspaceOperationsTests_EmptyFile";

	private static String TEST_RANDOMFILE_NAME = "WorkspaceOperationsTests_RandomContentFile.txt";

	private static String TEST_FILEINPROJECT_NAME = "WorkspaceOperationsTests_FileInProject";

	private static String TEST_FILEINSUBFOLDER_NAME = "WorkspaceOperationsTests_FileInSubFolder";

	private static String TEST_NEWPROJECT_NAME = "WorkspaceOperationTests_NewProject";

	private static String TEST_NEWFOLDER_NAME = "WorkspaceOperationTests_NewFolder";

	private static String TEST_NEWFILE_NAME = "WorkspaceOperationTests_NewFile";

	private static String TEST_NESTEDFOLDER_ROOT_PARENT_NAME = "scooby";

	private static String TEST_NESTEDFOLDER_PARENT_NAME = "scooby/dooby/doo";

	private static String TEST_NEWNESTEDFOLDER_NAME = "scooby/dooby/doo/WorkspaceOperationTests_NewFolder";

	private static String TEST_NEWNESTEDFILE_NAME = "scooby/dooby/doo/WorkspaceOperationTests_NewFile";

	// Insider knowledge of WorkspaceUndoMonitor's change threshhold
	private static int NUM_CHANGES = 10;

	class FileSnapshot extends ResourceSnapshot {
		String content;

		URI location;

		MarkerSnapshot[] markerSnapshots;

		FileSnapshot(IFile file) throws CoreException {
			content = readContent(file);
			name = file.getName();
			if (file.isLinked()) {
				location = file.getLocationURI();
			}
			IMarker[] markers = file.findMarkers(null, true,
					IResource.DEPTH_INFINITE);
			markerSnapshots = new MarkerSnapshot[markers.length];
			for (int i = 0; i < markers.length; i++) {
				markerSnapshots[i] = new MarkerSnapshot(markers[i]);
			}
		}

		@Override
		boolean isValid(IResource parent) throws CoreException {
			IResource resource = getWorkspaceRoot().findMember(
					parent.getFullPath().append(name));
			if (resource == null || !(resource instanceof IFile file)) {
				return false;
			}
			boolean contentMatch = readContent(file).equals(content);
			if (file.isLinked()) {
				contentMatch = contentMatch
						&& file.getLocationURI().equals(location);
			}
			if (!contentMatch) {
				return false;
			}
			for (MarkerSnapshot markerSnapshot : markerSnapshots) {
				if (!markerSnapshot.existsOn(resource)) {
					return false;
				}
			}
			return true;
		}
	}

	class FolderSnapshot extends ResourceSnapshot {
		URI location;

		ResourceSnapshot[] memberSnapshots;

		FolderSnapshot(IFolder folder) throws CoreException {
			name = folder.getName();
			if (folder.isLinked()) {
				location = folder.getLocationURI();
			}
			IResource[] members = folder.members();
			memberSnapshots = new ResourceSnapshot[members.length];
			for (int i = 0; i < members.length; i++) {
				memberSnapshots[i] = snapshotFromResource(members[i]);
			}
		}

		@Override
		boolean isValid(IResource parent) throws CoreException {
			IResource resource = getWorkspaceRoot().findMember(
					parent.getFullPath().append(name));
			if (resource == null || !(resource instanceof IFolder folder)) {
				return false;
			}
			if (folder.isLinked()) {
				if (!folder.getLocationURI().equals(location)) {
					return false;
				}
			}
			for (ResourceSnapshot memberSnapshot : memberSnapshots) {
				if (!fileNameExcludes.contains(memberSnapshot.name)) {
					if (!memberSnapshot.isValid(folder)) {
						return false;
					}
				}
			}
			return true;
		}
	}

	static class MarkerSnapshot {
		String type;

		Map<String, Object> attributes;

		MarkerSnapshot(IMarker marker) throws CoreException {
			type = marker.getType();
			attributes = marker.getAttributes();
		}

		boolean existsOn(IResource resource) throws CoreException {
			// comparison is based on equality of attributes, since id will
			// change on create/delete/recreate sequence
			IMarker[] markers = resource.findMarkers(type, false,
					IResource.DEPTH_ZERO);
			for (IMarker marker : markers) {
				if (marker.getAttributes().equals(attributes)) {
					return true;
				}
			}
			return false;
		}
	}

	class ProjectSnapshot extends ResourceSnapshot {
		ResourceSnapshot[] memberSnapshots;

		ProjectSnapshot(IProject project) throws CoreException {
			name = project.getName();
			boolean open = project.isOpen();
			if (!open) {
				project.open(null);
			}
			IResource[] members = project.members();
			memberSnapshots = new ResourceSnapshot[members.length];
			for (int i = 0; i < members.length; i++) {
				memberSnapshots[i] = snapshotFromResource(members[i]);
			}
			if (!open) {
				project.close(null);
			}

		}

		@Override
		boolean isValid(IResource parent) throws CoreException {
			IResource resource = getWorkspaceRoot().findMember(
					parent.getFullPath().append(name));
			if (resource == null || !(resource instanceof IProject project)) {
				return false;
			}
			// Must open it to validate the content
			boolean open = project.isOpen();
			if (!open) {
				project.open(null);
			}

			for (ResourceSnapshot memberSnapshot : memberSnapshots) {
				if (!fileNameExcludes.contains(memberSnapshot.name)) {
					if (!memberSnapshot.isValid(resource)) {
						return false;
					}
				}
			}

			if (!open) {
				project.close(null);
			}

			return true;
		}

		boolean isValid() throws CoreException {
			return isValid(getWorkspaceRoot());
		}
	}

	abstract static class ResourceSnapshot {
		String name;

		abstract boolean isValid(IResource parent) throws CoreException;

		IWorkspaceRoot getWorkspaceRoot() {
			return ResourcesPlugin.getWorkspace().getRoot();
		}
	}

	@BeforeEach
	public void doSetUp() throws Exception {
		// Suppress validation UI
		AdvancedValidationUserApprover.AUTOMATED_MODE = true;
		// Project
		testProject = getWorkspace().getRoot().getProject(TEST_PROJECT_NAME);
		testProject.create(getMonitor());
		testProject.open(getMonitor());
		assertTrue(testProject.exists());
		// Project for move/copy target location
		targetProject = getWorkspace().getRoot().getProject(
				TEST_TARGET_PROJECT_NAME);
		targetProject.create(getMonitor());
		targetProject.open(getMonitor());
		assertTrue(targetProject.exists());
		// Folder in Project
		testFolder = testProject.getFolder(TEST_FOLDER_NAME);
		testFolder.create(true, true, getMonitor());
		assertTrue(testFolder.exists());
		// File in Project
		testFileInProject = testProject.getFile(TEST_FILEINPROJECT_NAME);
		testFileInProject.create(getContents(getRandomString()), true,
				getMonitor());
		assertTrue(testFileInProject.exists());
		// Subfolder in top level folder
		testSubFolder = testFolder.getFolder(TEST_SUBFOLDER_NAME);
		testSubFolder.create(true, true, getMonitor());
		assertTrue(testSubFolder.exists());
		// Files in top level folder
		emptyTestFile = testFolder.getFile(TEST_EMPTYFILE_NAME);
		emptyTestFile.create(getContents(FILE_CONTENTS_EMPTY), true,
				getMonitor());
		testFileWithContent = testFolder.getFile(TEST_RANDOMFILE_NAME);
		testFileWithContent.create(getContents(getRandomString()), true,
				getMonitor());
		// File in subfolder
		testFileInSubFolder = testSubFolder.getFile(TEST_FILEINSUBFOLDER_NAME);
		testFileInSubFolder.create(getContents(getRandomString()), true,
				getMonitor());
		assertTrue(testFileInProject.exists());

		// Create links by first creating the backing content...
		IFileStore folderStore = getTempStore();
		IFileStore fileStore = getTempStore();
		IPath folderLocation = URIUtil.toPath(folderStore.toURI());
		IPath fileLocation = URIUtil.toPath(fileStore.toURI());
		folderStore.mkdir(EFS.NONE, getMonitor());
		fileStore.openOutputStream(EFS.NONE, getMonitor()).close();
		// Then create the workspace objects
		testLinkedFolder = testFolder.getFolder(TEST_LINKEDFOLDER_NAME);
		testLinkedFolder.createLink(folderLocation, IResource.NONE,
				getMonitor());
		assertTrue(testLinkedFolder.exists());
		testLinkedFile = testFolder.getFile(TEST_LINKEDFILE_NAME);
		testLinkedFile.createLink(fileLocation, IResource.NONE, getMonitor());

		history = PlatformUI.getWorkbench().getOperationSupport()
				.getOperationHistory();
		context = PlatformUI.getWorkbench().getOperationSupport()
				.getUndoContext();

	}

	@AfterEach
	public void doTearDown() throws Exception {
		testProject = (IProject) getWorkspaceRoot().findMember(
				TEST_PROJECT_NAME);
		if (testProject != null) {
			testProject.close(getMonitor());
			testProject.delete(true, true, getMonitor());
		}
		targetProject = (IProject) getWorkspaceRoot().findMember(
				TEST_TARGET_PROJECT_NAME);
		if (targetProject != null) {
			targetProject.close(getMonitor());
			targetProject.delete(true, true, getMonitor());
		}
		IProject newProject = (IProject) getWorkspaceRoot().findMember(
				TEST_NEWPROJECT_NAME);
		if (newProject != null) {
			newProject.close(getMonitor());
			newProject.delete(true, true, getMonitor());
		}
		final IFileStore[] toDelete = storesToDelete
				.toArray(new IFileStore[storesToDelete.size()]);
		storesToDelete.clear();
		for (IFileStore element : toDelete) {
			clear(element);
		}
		AdvancedValidationUserApprover.AUTOMATED_MODE = false;

		testProject = null;
		targetProject = null;
		testFolder = null;
		testSubFolder = null;
		testLinkedFolder = null;
		emptyTestFile = null;
		testFileWithContent = null;
		testLinkedFile = null;
		testFileInSubFolder = null;
		testFileInProject = null;
	}

	private IWorkspace getWorkspace() {
		return ResourcesPlugin.getWorkspace();
	}

	private IWorkspaceRoot getWorkspaceRoot() {
		return ResourcesPlugin.getWorkspace().getRoot();
	}

	/*
	 * reads file content and returns string
	 */
	private String readContent(IFile file) throws CoreException {
		InputStream is = file.getContents();
		String encoding = file.getCharset();
		if (is == null) {
			return null;
		}
		StringBuilder buffer = new StringBuilder();
		char[] part = new char[2048];
		int read = 0;
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, encoding))) {

			while ((read = reader.read(part)) != -1) {
				buffer.append(part, 0, read);
			}

			return buffer.toString();

		} catch (IOException ex) {
		}
		return null;
	}

	private ResourceSnapshot snapshotFromResource(IResource resource)
			throws CoreException {
		if (resource instanceof IFile file) {
			return new FileSnapshot(file);
		}
		if (resource instanceof IFolder folder) {
			return new FolderSnapshot(folder);
		}
		if (resource instanceof IProject project) {
			return new ProjectSnapshot(project);
		}
		fail("Unknown resource type");
		// making compiler happy
		return new FileSnapshot((IFile) resource);
	}

	private IProgressMonitor getMonitor() {
		return null;
	}

	private String getRandomString() {
		switch ((int) Math.round(Math.random() * 10)) {
		case 0:
			return "este e' o meu conteudo (portuguese)";
		case 1:
			return "ho ho ho";
		case 2:
			return "I'll be back";
		case 3:
			return "don't worry, be happy";
		case 4:
			return "there is no imagination for more sentences";
		case 5:
			return "customize yours";
		case 6:
			return "foo";
		case 7:
			return "bar";
		case 8:
			return "foobar";
		case 9:
			return "case 9";
		default:
			return "these are my contents";
		}
	}

	/**
	 * Returns a FileStore instance backed by storage in a temporary location.
	 * The returned store will not exist, but will belong to an existing parent.
	 * The tearDown method in this class will ensure the location is deleted
	 * after the test is completed.
	 */
	private IFileStore getTempStore() {
		IFileStore store = EFS.getLocalFileSystem().getStore(
				FileSystemHelper.getRandomLocation(FileSystemHelper
						.getTempDir()));
		storesToDelete.add(store);
		return store;
	}

	/**
	 * Returns the URI for a unique, existent folder backed by storage in a
	 * temporary location. The tearDown method in this class will ensure the
	 * location is deleted after the test is completed.
	 */
	private URI getTempProjectDir() throws CoreException {
		IFileStore store = getTempStore();
		store.mkdir(EFS.NONE, getMonitor());
		return store.toURI();
	}

	private void clear(IFileStore store) {
		try {
			store.delete(EFS.NONE, null);
		} catch (CoreException e) {
		}
	}

	private InputStream getContents(String text) {
		return new ByteArrayInputStream(text.getBytes());
	}

	private Map<String, String> getInitialMarkerAttributes() {
		HashMap<String, String> map = new HashMap<>();
		map.putAll(initialAttributes);
		return map;
	}

	private Map<String, String> getUpdatedMarkerAttributes() {
		HashMap<String, String> map = new HashMap<>();
		map.putAll(updatedAttributes);
		return map;
	}

	private IProjectDescription getNewProjectDescription() {
		return getWorkspace().newProjectDescription(TEST_NEWPROJECT_NAME);
	}

	private void execute(AbstractWorkspaceOperation operation)
			throws ExecutionException {
		operation.setQuietCompute(true);
		assertTrue(operation.canExecute(), "Operation can be executed");
		IStatus status = history.execute(operation, getMonitor(), null);
		assertTrue(status.isOK(), "Execution should be OK status");
	}

	private void executeExpectFail(AbstractWorkspaceOperation operation)
			throws ExecutionException {
		operation.setQuietCompute(true);
		IStatus status = history.execute(operation, getMonitor(), null);
		assertFalse(status.isOK(), "Execution should not have OK status");
	}

	private void undo() throws ExecutionException {
		assertTrue(history.canUndo(context), "Operation can be undone");
		IStatus status = history.undo(context, getMonitor(), null);
		assertTrue(status.isOK(), "Undo should be OK status");
	}

	private void undoExpectFail(AbstractWorkspaceOperation operation)
			throws ExecutionException {
		operation.setQuietCompute(true);
		IStatus status = history.undo(context, getMonitor(), null);
		assertFalse(status.isOK(), "Undo should not have OK status");
	}

	private void redo() throws ExecutionException {
		assertTrue(history.canRedo(context), "Operation can be redone");
		IStatus status = history.redo(context, getMonitor(), null);
		assertTrue(status.isOK(), "Redo should be OK status");
	}

	private void validateCreatedMarkers(int expectedCount, IMarker[] markers,
			Map[] expectedAttributes, String[] expectedTypes)
			throws CoreException {

		assertTrue(markers.length == expectedCount,
				MessageFormat.format("{0} markers should have been created", Integer.valueOf(expectedCount)));

		for (int i = 0; i < markers.length; i++) {
			IMarker createdMarker = markers[i];
			assertTrue(createdMarker.exists(), "Marker should exist");
			assertTrue(createdMarker.getAttributes().equals(expectedAttributes[i]),
					"Marker should have expected attributes");
			assertTrue(createdMarker.getType().equals(expectedTypes[i]), "Marker should have expected type");
		}
	}

	@Test
	public void testCreateSingleMarkerUndoRedo() throws ExecutionException,
			CoreException {
		String[] types = new String[] { IMarker.BOOKMARK };
		Map[] attrs = new Map[] { getInitialMarkerAttributes() };
		CreateMarkersOperation op = new CreateMarkersOperation(
				IMarker.BOOKMARK, getInitialMarkerAttributes(), emptyTestFile,
				"Create Single Marker Test");
		execute(op);
		IMarker[] markers = op.getMarkers();
		validateCreatedMarkers(1, markers, attrs, types);
		undo();
		assertFalse(markers[0].exists(), "Marker should no longer exist");
		redo();
		markers = op.getMarkers();
		validateCreatedMarkers(1, markers, attrs, types);
	}

	@Test
	public void testCreateMultipleMarkersSingleTypeUndoRedo()
			throws ExecutionException, CoreException {
		String[] types = new String[] { CUSTOM_TYPE, CUSTOM_TYPE, CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getUpdatedMarkerAttributes(), getInitialMarkerAttributes() };

		CreateMarkersOperation op = new CreateMarkersOperation(CUSTOM_TYPE,
				attrs, new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile },
				"Create Multiple Markers Single Type Test");
		execute(op);
		IMarker[] markers = op.getMarkers();
		validateCreatedMarkers(3, markers, attrs, types);
		undo();
		for (IMarker createdMarker : markers) {
			assertFalse(createdMarker.exists(), "Marker should no longer exist");
		}
		redo();
		markers = op.getMarkers();
		validateCreatedMarkers(3, markers, attrs, types);
	}

	@Test
	public void testCreateMultipleMarkerTypesUndoRedo()
			throws ExecutionException, CoreException {
		String[] types = new String[] { IMarker.BOOKMARK, IMarker.TASK,
				CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getUpdatedMarkerAttributes(), getInitialMarkerAttributes() };

		CreateMarkersOperation op = new CreateMarkersOperation(types, attrs,
				new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile }, "Create Multiple Marker Types Test");
		execute(op);
		IMarker[] markers = op.getMarkers();
		validateCreatedMarkers(3, markers, attrs, types);
		undo();
		for (IMarker createdMarker : markers) {
			assertFalse(createdMarker.exists(), "Marker should no longer exist");
		}
		redo();
		markers = op.getMarkers();
		validateCreatedMarkers(3, markers, attrs, types);
	}

	@Test
	public void testUpdateSingleMarkerUndoRedo() throws ExecutionException,
			CoreException {
		CreateMarkersOperation op = new CreateMarkersOperation(
				IMarker.BOOKMARK, getInitialMarkerAttributes(),
				testFileWithContent, "Create Marker Test");
		execute(op);
		UpdateMarkersOperation updateOp = new UpdateMarkersOperation(op
				.getMarkers()[0], getUpdatedMarkerAttributes(),
				"Update Single Marker", false);
		execute(updateOp);
		validateCreatedMarkers(1, updateOp.getMarkers(),
				new Map[] { getUpdatedMarkerAttributes() },
				new String[] { IMarker.BOOKMARK });
		undo();
		validateCreatedMarkers(1, updateOp.getMarkers(),
				new Map[] { getInitialMarkerAttributes() },
				new String[] { IMarker.BOOKMARK });
		redo();
		validateCreatedMarkers(1, updateOp.getMarkers(),
				new Map[] { getUpdatedMarkerAttributes() },
				new String[] { IMarker.BOOKMARK });

	}

	@Test
	public void testUpdateMultipleMarkerUndoRedo() throws ExecutionException,
			CoreException {
		String[] types = new String[] { IMarker.BOOKMARK, IMarker.TASK,
				CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getInitialMarkerAttributes(), getInitialMarkerAttributes() };
		CreateMarkersOperation op = new CreateMarkersOperation(types, attrs,
				new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile },
				"Create Multiple Markers Same Type Test");
		execute(op);
		UpdateMarkersOperation updateOp = new UpdateMarkersOperation(op
				.getMarkers(), getUpdatedMarkerAttributes(),
				"Update Multiple Markers", false);
		execute(updateOp);
		validateCreatedMarkers(3, updateOp.getMarkers(), new Map[] {
				getUpdatedMarkerAttributes(), getUpdatedMarkerAttributes(),
				getUpdatedMarkerAttributes() }, types);
		undo();
		validateCreatedMarkers(3, updateOp.getMarkers(), attrs, types);
		redo();
		validateCreatedMarkers(3, updateOp.getMarkers(), new Map[] {
				getUpdatedMarkerAttributes(), getUpdatedMarkerAttributes(),
				getUpdatedMarkerAttributes() }, types);

	}

	@Test
	public void testUpdateAndMergeSingleMarkerUndoRedo()
			throws ExecutionException, CoreException {
		CreateMarkersOperation op = new CreateMarkersOperation(
				IMarker.BOOKMARK, getInitialMarkerAttributes(), testLinkedFile,
				"Create Marker Test");
		execute(op);
		UpdateMarkersOperation updateOp = new UpdateMarkersOperation(op
				.getMarkers()[0], getUpdatedMarkerAttributes(),
				"Update And Merge Single Marker", true);
		execute(updateOp);
		validateCreatedMarkers(1, updateOp.getMarkers(),
				new Map[] { mergedUpdatedAttributes },
				new String[] { IMarker.BOOKMARK });
		undo();
		validateCreatedMarkers(1, updateOp.getMarkers(),
				new Map[] { getInitialMarkerAttributes() },
				new String[] { IMarker.BOOKMARK });
		redo();
		validateCreatedMarkers(1, updateOp.getMarkers(),
				new Map[] { mergedUpdatedAttributes },
				new String[] { IMarker.BOOKMARK });

	}

	@Test
	public void testUpdateAndMergeMultipleMarkerUndoRedo()
			throws ExecutionException, CoreException {
		String[] types = new String[] { IMarker.BOOKMARK, IMarker.TASK,
				CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getInitialMarkerAttributes(), getInitialMarkerAttributes() };
		CreateMarkersOperation op = new CreateMarkersOperation(types, attrs,
				new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile },
				"Create Multiple Markers Same Type Test");
		execute(op);
		UpdateMarkersOperation updateOp = new UpdateMarkersOperation(op
				.getMarkers(), getUpdatedMarkerAttributes(),
				"Update and Merge Multiple Markers", true);
		execute(updateOp);
		validateCreatedMarkers(3, updateOp.getMarkers(), new Map[] {
				mergedUpdatedAttributes, mergedUpdatedAttributes,
				mergedUpdatedAttributes }, types);
		undo();
		validateCreatedMarkers(3, updateOp.getMarkers(), attrs, types);
		redo();
		validateCreatedMarkers(3, updateOp.getMarkers(), new Map[] {
				mergedUpdatedAttributes, mergedUpdatedAttributes,
				mergedUpdatedAttributes }, types);
	}

	@Test
	public void testDeleteMarkersUndoRedo() throws ExecutionException,
			CoreException {
		String[] types = new String[] { IMarker.BOOKMARK, IMarker.TASK,
				CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getUpdatedMarkerAttributes(), getInitialMarkerAttributes() };
		CreateMarkersOperation op = new CreateMarkersOperation(types, attrs,
				new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile },
				"Create Multiple Markers Same Type Test");
		execute(op);
		IMarker[] markers = op.getMarkers();
		DeleteMarkersOperation deleteOp = new DeleteMarkersOperation(markers,
				"Delete Markers Test");
		execute(deleteOp);
		for (IMarker createdMarker : markers) {
			assertFalse(createdMarker.exists(), "Marker should no longer exist");
		}
		undo();
		markers = deleteOp.getMarkers();
		validateCreatedMarkers(3, markers, attrs, types);
		redo();
		for (IMarker createdMarker : markers) {
			assertFalse(createdMarker.exists(), "Marker should no longer exist");
		}
	}

	/*
	 * Test that the undo is invalid because one of the markers was deleted.
	 */
	@Test
	public void testCreateMarkerUndoInvalid() throws ExecutionException,
			CoreException {
		String[] types = new String[] { IMarker.BOOKMARK, IMarker.TASK,
				CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getUpdatedMarkerAttributes(), getInitialMarkerAttributes() };
		CreateMarkersOperation op = new CreateMarkersOperation(types, attrs,
				new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile },
				"Create Multiple Markers Same Type Test");
		execute(op);
		IMarker[] markers = op.getMarkers();
		markers[1].delete();
		// Must compute status first because we don't perform expensive
		// validations in canUndo(). However we should remember the validity
		// once we've computed the status.
		op.computeUndoableStatus(null);
		assertFalse(op.canUndo(), "Undo should be invalid, marker no longer exists");
	}

	/*
	 * Test that the undo is invalid because one of the resources was deleted.
	 */
	@Test
	public void testCreateMarkerUndoInvalid2() throws ExecutionException,
			CoreException {
		String[] types = new String[] { IMarker.BOOKMARK, IMarker.TASK,
				CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getUpdatedMarkerAttributes(), getInitialMarkerAttributes() };
		CreateMarkersOperation op = new CreateMarkersOperation(types, attrs,
				new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile },
				"Create Multiple Markers Same Type Test");
		execute(op);
		emptyTestFile.delete(true, getMonitor());
		// Must compute status first because we don't perform expensive
		// validations in canUndo(). However we should remember the validity
		// once we've computed the status.
		op.computeUndoableStatus(null);
		assertFalse(op.canUndo(), "Undo should be invalid, resource no longer exists");
	}

	@Test
	public void testUpdateMarkersInvalid() throws ExecutionException,
			CoreException {
		String[] types = new String[] { IMarker.BOOKMARK, IMarker.TASK,
				CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getInitialMarkerAttributes(), getInitialMarkerAttributes() };
		CreateMarkersOperation op = new CreateMarkersOperation(types, attrs,
				new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile },
				"Create Multiple Markers Same Type Test");
		execute(op);
		UpdateMarkersOperation updateOp = new UpdateMarkersOperation(op
				.getMarkers(), getUpdatedMarkerAttributes(),
				"Update and Merge Multiple Markers", true);
		execute(updateOp);
		IMarker[] markers = updateOp.getMarkers();
		markers[0].delete();
		// Must compute status first because we don't perform expensive
		// validations in canUndo(). However we should remember the validity
		// once we've computed the status.
		updateOp.computeUndoableStatus(null);

		assertFalse(updateOp.canUndo(), "Undo should be invalid, marker no longer exists");
	}

	@Test
	public void testUpdateMarkersInvalid2() throws ExecutionException,
			CoreException {
		String[] types = new String[] { IMarker.BOOKMARK, IMarker.TASK,
				CUSTOM_TYPE };
		Map[] attrs = new Map[] { getInitialMarkerAttributes(),
				getInitialMarkerAttributes(), getInitialMarkerAttributes() };
		CreateMarkersOperation op = new CreateMarkersOperation(types, attrs,
				new IFile[] { emptyTestFile, testFileWithContent,
						testLinkedFile },
				"Create Multiple Markers Same Type Test");
		execute(op);
		UpdateMarkersOperation updateOp = new UpdateMarkersOperation(op
				.getMarkers(), getUpdatedMarkerAttributes(),
				"Update and Merge Multiple Markers", true);
		execute(updateOp);
		testFileWithContent.delete(true, getMonitor());
		// Must compute status first because we don't perform expensive
		// validations in canUndo(). However we should remember the validity
		// once we've computed the status.
		updateOp.computeUndoableStatus(null);

		assertFalse(updateOp.canUndo(), "Undo should be invalid, marker no longer exists");
	}

	@Test
	public void testProjectCreateUndoRedo() throws ExecutionException,
			CoreException {
		CreateProjectOperation op = new CreateProjectOperation(
				getNewProjectDescription(), "testProjectCreate");
		execute(op);
		IProject project = getWorkspaceRoot().getProject(TEST_NEWPROJECT_NAME);
		assertTrue(project.exists(), "Project creation failed");
		ProjectSnapshot snap = new ProjectSnapshot(project);
		undo();
		assertFalse(project.exists(), "Project deletion failed");
		redo();
		assertTrue(project.exists(), "Project recreation failed");
		assertTrue(snap.isValid(), "Project not restored properly");
	}

	@Test
	public void testProjectMoveUndoRedo() throws ExecutionException,
			CoreException {
		URI projectTargetLocation = URIUtil.toURI(URIUtil.toPath(
				getTempProjectDir()).append(TEST_PROJECT_NAME));
		MoveProjectOperation op = new MoveProjectOperation(testProject,
				projectTargetLocation, "testProjectMove");
		ProjectSnapshot snap = new ProjectSnapshot(testProject);
		execute(op);
		assertNotNull(testProject.getDescription().getLocationURI(), "Project move failed");
		assertTrue(snap.isValid(), "Project contents were altered");
		undo();
		assertNull(testProject.getDescription().getLocationURI(), "Project move undo failed");
		assertTrue(snap.isValid(), "Project contents were altered");
		redo();
		assertEquals(testProject.getDescription().getLocationURI(), projectTargetLocation, "Project move redo failed");
		assertTrue(snap.isValid(), "Project contents were altered");
	}

	@Test
	public void testProjectMoveInvalidLocationUndoRedo()
			throws ExecutionException {
		// invalid target - already used by another project
		MoveProjectOperation op = new MoveProjectOperation(testProject,
				targetProject.getLocationURI(),
				"testProjectMoveInvalidLocation");
		executeExpectFail(op);
	}

	@Test
	public void testProjectCopyUndoRedo() throws ExecutionException,
			CoreException {
		CopyProjectOperation op = new CopyProjectOperation(testProject,
				TEST_NEWPROJECT_NAME, null, "testProjectCopy");
		ProjectSnapshot snap = new ProjectSnapshot(testProject);
		execute(op);
		IProject copiedProject = getWorkspaceRoot().getProject(
				TEST_NEWPROJECT_NAME);
		assertTrue(copiedProject.exists(), "Project copy failed");
		assertTrue(snap.isValid(), "Source project was altered");
		snap.name = TEST_NEWPROJECT_NAME;
		assertTrue(snap.isValid(), "Project copy does not match");
		undo();
		assertFalse(copiedProject.exists(), "Copy undo failed");
		redo();
		assertTrue(snap.isValid(), "Project not restored properly on redo");
		snap.name = TEST_PROJECT_NAME;
		assertTrue(snap.isValid(), "Source project was altered");
	}

	@Test
	public void testProjectClosedCopyUndoRedo() throws ExecutionException,
			CoreException {
		testProject.close(getMonitor());
		testProjectCopyUndoRedo();
	}

	@Test
	public void testProjectCopyAndChangeLocationUndoRedo()
			throws ExecutionException, CoreException {
		URI projectTargetLocation = URIUtil.toURI(URIUtil.toPath(
				getTempProjectDir()).append(TEST_PROJECT_NAME));
		CopyProjectOperation op = new CopyProjectOperation(testProject,
				TEST_NEWPROJECT_NAME, projectTargetLocation,
				"testProjectCopyToNewLocation");
		ProjectSnapshot snap = new ProjectSnapshot(testProject);
		execute(op);
		IProject copiedProject = getWorkspaceRoot().getProject(
				TEST_NEWPROJECT_NAME);
		assertTrue(copiedProject.exists(), "Project copy failed");
		assertEquals(copiedProject.getDescription().getLocationURI(), projectTargetLocation,
				"Project location copy failed");
		assertTrue(snap.isValid(), "Source project was altered");
		snap.name = TEST_NEWPROJECT_NAME;
		assertTrue(snap.isValid(), "Project copy does not match");
		undo();
		assertFalse(copiedProject.exists(), "Copy undo failed");
		redo();
		assertTrue(snap.isValid(), "Project not restored properly on redo");
		assertEquals(copiedProject.getDescription().getLocationURI(), projectTargetLocation,
				"Project location not restored properly");
		snap.name = TEST_PROJECT_NAME;
		assertTrue(snap.isValid(), "Source project was altered");
	}

	@Test
	public void testProjectClosedCopyAndChangeLocationUndoRedo()
			throws ExecutionException, CoreException {
		testProject.close(getMonitor());
		testProjectCopyAndChangeLocationUndoRedo();
	}

	@Test
	public void testProjectCopyAndChangeToInvalidLocationUndoRedo()
			throws ExecutionException {
		// invalid target - already used by another project
		CopyProjectOperation op = new CopyProjectOperation(testProject,
				TEST_NEWPROJECT_NAME, targetProject.getLocationURI(),
				"testProjectCopyInvalidLocation");
		executeExpectFail(op);
	}

	@Test
	public void testProjectRenameUndoRedo() throws ExecutionException,
			CoreException {
		MoveResourcesOperation op = new MoveResourcesOperation(testProject,
				IPath.fromOSString(TEST_NEWPROJECT_NAME), "testProjectRename");
		ProjectSnapshot snap = new ProjectSnapshot(testProject);
		execute(op);
		IProject renamedProject = getWorkspaceRoot().getProject(
				TEST_NEWPROJECT_NAME);
		assertTrue(renamedProject.exists(), "Project rename failed");
		snap.name = TEST_NEWPROJECT_NAME;
		assertTrue(snap.isValid(), "Project content was altered on rename");
		undo();
		snap.name = TEST_PROJECT_NAME;
		assertTrue(snap.isValid(), "Project content was altered on undo rename");
		assertFalse(renamedProject.exists(), "Undo rename failed");
		redo();
		snap.name = TEST_NEWPROJECT_NAME;
		assertTrue(snap.isValid(), "Project content was altered on redo rename");
	}

	@Test
	public void testProjectDeleteUndoRedo() throws ExecutionException, CoreException {
		ProjectSnapshot snap = new ProjectSnapshot(testProject);

		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testProject }, "testProjectDelete", false);
		execute(op);
		assertFalse(testProject.exists(), "Project delete failed");
		undo();
		assertTrue(testProject.exists(), "Project recreation failed");
		// force a refresh so that the project is in sync with the file system.  Normally the
		// project opens in the background, so without this refresh we may or may not have
		// the contents yet.
		testProject.refreshLocal(IResource.DEPTH_INFINITE, getMonitor());
		assertTrue(snap.isValid(), "Project content was altered on undo");
		redo();
		assertFalse(testProject.exists(), "Redo delete failed");
		// We undo again so that the project will exist during teardown and
		// get cleaned up. Otherwise some content is left on disk.
		undo();
	}

	@Test
	public void test223956() throws ExecutionException, CoreException {
		// put a marker on a file contained in the test project
		Map[] attrs = new Map[] { getInitialMarkerAttributes()};
		CreateMarkersOperation markerCreate = new CreateMarkersOperation(new String[] { IMarker.BOOKMARK }, attrs,
				new IFile[] { testFileWithContent},
				"Test bug 223956");
		execute(markerCreate);
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testProject }, "testProjectDelete", false);
		execute(op);
		assertFalse(testProject.exists(), "Project delete failed");
		undo();
		assertTrue(testProject.exists(), "Project recreation failed");
		assertTrue(testProject.findMarkers(IMarker.BOOKMARK, false, IResource.DEPTH_ZERO).length == 0,
				"Marker should not exist at project level");
		assertTrue(testFileWithContent.findMarkers(IMarker.BOOKMARK, false, IResource.DEPTH_ZERO).length == 1,
				"Marker should have been restored in child file");
	}

	@Test
	public void test201441() throws ExecutionException, CoreException {
		String utf8 = "UTF-8";
		// set the charset on the project explicitly
		testProject.setDefaultCharset(utf8, getMonitor());
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testProject }, "testProjectDelete", false);
		execute(op);
		assertFalse(testProject.exists(), "Project delete failed");
		undo();
		assertTrue(testProject.exists(), "Project recreation failed");
		assertEquals(testProject.getDefaultCharset(), utf8, "Character set not restored");
	}

	@Test
	public void testProjectClosedDeleteUndoRedo() throws ExecutionException,
			CoreException {
		testProject.close(getMonitor());
		testProjectDeleteUndoRedo();
	}

	@Test
	public void testProjectDeleteWithContentUndoRedo()
			throws ExecutionException {
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testProject }, "testProjectDelete", true);
		// we don't snapshot since content will be deleted
		execute(op);
		assertFalse(testProject.exists(), "Project delete failed");
		undo();
		assertTrue(testProject.exists(), "Project was recreated");
		redo();
		assertFalse(testProject.exists(), "Redo delete failed");
	}

	@Test
	public void testProjectClosedDeleteWithContentUndoRedo()
			throws ExecutionException, CoreException {
		testProject.close(getMonitor());
		testProjectDeleteWithContentUndoRedo();
	}

	@Test
	public void testFolderCreateLeafUndoRedo() throws ExecutionException {
		IFolder folder = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(TEST_NEWFOLDER_NAME));
		CreateFolderOperation op = new CreateFolderOperation(folder, null,
				"testFolderCreateLeaf");
		assertFalse(folder.exists(), "Folder should not exist before test is run");
		execute(op);
		assertTrue(folder.exists(), "Folder creation failed");
		undo();
		assertFalse(folder.exists(), "Folder deletion failed");
		redo();
		assertTrue(folder.exists(), "Folder recreation failed");
	}

	@Test
	public void testFolderCreateNestedInProjectUndoRedo()
			throws ExecutionException {
		// uses a nested path to force creation of nonexistent parents
		IFolder folder = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(TEST_NEWNESTEDFOLDER_NAME));
		CreateFolderOperation op = new CreateFolderOperation(folder, null,
				"testFolderCreateNested");
		assertFalse(folder.exists(), "Folder should not exist before test is run");
		execute(op);
		assertTrue(folder.exists(), "Folder creation failed");
		undo();
		assertFalse(folder.exists(), "Folder deletion failed");
		// Ensure all created parents are gone, too
		IPath path = IPath.fromOSString(TEST_NEWNESTEDFOLDER_NAME);
		path.removeLastSegments(path.segmentCount() - 1);
		IFolder parent = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(path));
		assertFalse(parent.exists(), "Deletion of created parents failed");

		redo();
		assertTrue(folder.exists(), "Folder recreation failed");
	}

	@Test
	public void testFolderCreateNestedInFolderUndoRedo()
			throws ExecutionException {
		// Uses a nested path to force creation of nonexistent parents.
		// Parent is a folder, not a project.
		IFolder folder = getWorkspaceRoot().getFolder(
				testFolder.getFullPath().append(TEST_NEWNESTEDFOLDER_NAME));
		CreateFolderOperation op = new CreateFolderOperation(folder, null,
				"testFolderCreateNestedInFolder");
		assertFalse(folder.exists(), "Folder should not exist before test is run");
		execute(op);
		assertTrue(folder.exists(), "Folder creation failed");

		undo();
		assertFalse(folder.exists(), "Folder deletion failed");
		// Ensure all created parents are gone, too
		IPath path = IPath.fromOSString(TEST_NEWNESTEDFOLDER_NAME);
		path.removeLastSegments(path.segmentCount() - 1);
		IFolder parent = getWorkspaceRoot().getFolder(
				testFolder.getFullPath().append(path));
		assertFalse(parent.exists(), "Deletion of created parents failed");

		redo();
		assertTrue(folder.exists(), "Folder recreation failed");
	}

	@Test
	public void testDeleteNestedResourcesUndoRedo()
			throws ExecutionException {
		// Creates nested folders and then tests that mass deletion of these records only the
		// deepest.
		IFolder folder = getWorkspaceRoot().getFolder(
				testFolder.getFullPath().append(TEST_NEWNESTEDFOLDER_NAME));
		IFolder parent = getWorkspaceRoot().getFolder(testFolder.getFullPath().append(TEST_NESTEDFOLDER_PARENT_NAME));
		IFolder root = getWorkspaceRoot().getFolder(testFolder.getFullPath().append(TEST_NESTEDFOLDER_ROOT_PARENT_NAME));

		AbstractWorkspaceOperation op = new CreateFolderOperation(folder, null,
				"testFolderCreateNestedInFolder");
		execute(op);
		assertTrue(folder.exists(), "Folder creation failed");
		assertTrue(parent.exists(), "Folder creation failed");
		assertTrue(root.exists(), "Folder creation failed");

		op = new DeleteResourcesOperation(new IResource[] {folder, parent, root}, "testDeleteNestedResourcesUndoRedo", true);
		execute(op);
		assertFalse(folder.exists(), "Folder deletion failed");
		assertFalse(parent.exists(), "Folder deletion failed");
		assertFalse(root.exists(), "Folder deletion failed");

		undo();
		assertTrue(folder.exists(), "Folder creation failed");
		assertTrue(parent.exists(), "Folder creation failed");
		assertTrue(root.exists(), "Folder creation failed");

	}

	@Test
	public void testFolderCreateLinkedUndoRedo() throws ExecutionException {
		IFolder folder = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(TEST_NEWFOLDER_NAME));
		CreateFolderOperation op = new CreateFolderOperation(folder,
				testSubFolder.getLocationURI(), "testFolderCreateLink");
		assertFalse(folder.exists(), "Folder should not exist before test is run");
		execute(op);
		assertTrue(folder.exists(), "Folder creation failed");
		assertTrue(folder.isLinked(), "Folder was not created as a link");
		undo();
		assertFalse(folder.exists(), "Folder deletion failed");
		redo();
		assertTrue(folder.exists(), "Folder recreation failed");
		assertTrue(folder.isLinked(), "Folder was not recreated as a link");
	}

	@Test
	public void testFolderCreateLinkedNestedUndoRedo()
			throws ExecutionException {
		// Use nested name with uncreated parents
		IFolder folder = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(TEST_NEWNESTEDFOLDER_NAME));
		CreateFolderOperation op = new CreateFolderOperation(folder,
				testSubFolder.getLocationURI(), "testFolderCreateNestedLink");
		assertFalse(folder.exists(), "Folder should not exist before test is run");
		execute(op);
		assertTrue(folder.exists(), "Folder creation failed");
		assertTrue(folder.isLinked(), "Folder was not created as a link");
		undo();
		assertFalse(folder.exists(), "Folder deletion failed");
		// Ensure all created parents are gone, too
		IPath path = IPath.fromOSString(TEST_NEWNESTEDFOLDER_NAME);
		path.removeLastSegments(path.segmentCount() - 1);
		IFolder parent = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(path));
		assertFalse(parent.exists(), "Parents should have been removed");
		// Redo
		redo();
		assertTrue(folder.exists(), "Folder recreation failed");
		assertTrue(folder.isLinked(), "Folder was not recreated as a link");
	}

	@Test
	public void testFolderMoveUndoRedo() throws ExecutionException,
			CoreException {
		IPath targetPath = targetProject.getFullPath().append(
				testFolder.getName());
		MoveResourcesOperation op = new MoveResourcesOperation(testFolder,
				targetPath, "testFolderMove");
		FolderSnapshot snap = new FolderSnapshot(testFolder);
		execute(op);
		IFolder movedFolder = getWorkspaceRoot().getFolder(targetPath);
		assertTrue(movedFolder.exists(), "Folder move failed");
		assertTrue(snap.isValid(targetProject), "Folder content was altered");

		undo();
		movedFolder = getWorkspaceRoot().getFolder(targetPath);
		assertFalse(movedFolder.exists(), "Move undo failed");
		assertTrue(snap.isValid(testProject), "Folder content was altered on undo");

		redo();
		movedFolder = getWorkspaceRoot().getFolder(targetPath);
		assertTrue(movedFolder.exists(), "Folder move failed");
		assertTrue(snap.isValid(targetProject), "Folder content was altered");
	}

	@Test
	public void testRedundantSubFolderMoveUndoRedo() throws ExecutionException,
			CoreException {
		IPath targetPath = targetProject.getFullPath();
		IPath targetPathWithName = targetPath.append(testFolder.getName());
		MoveResourcesOperation op = new MoveResourcesOperation(new IResource[] {
				testFolder, testSubFolder }, targetPath,
				"testRedundantSubFolderMove");
		FolderSnapshot snap = new FolderSnapshot(testFolder);
		execute(op);
		IFolder movedFolder = getWorkspaceRoot().getFolder(targetPathWithName);
		assertTrue(movedFolder.exists(), "Folder move failed");
		assertTrue(snap.isValid(targetProject), "Folder content was altered");

		undo();
		movedFolder = getWorkspaceRoot().getFolder(targetPathWithName);
		assertFalse(movedFolder.exists(), "Move undo failed");
		assertTrue(snap.isValid(testProject), "Folder content was altered on undo");

		redo();
		movedFolder = getWorkspaceRoot().getFolder(targetPathWithName);
		assertTrue(movedFolder.exists(), "Folder move failed");
		assertTrue(snap.isValid(targetProject), "Folder content was altered");
	}

	@Test
	public void testRedundantFolderFileMoveUndoRedo()
			throws ExecutionException, CoreException {
		IPath targetPath = targetProject.getFullPath();
		IPath targetPathWithName = targetPath.append(testFolder.getName());
		MoveResourcesOperation op = new MoveResourcesOperation(new IResource[] {
				testFolder, testFileWithContent }, targetPath,
				"testRedundantFolderFileMove");
		FolderSnapshot snap = new FolderSnapshot(testFolder);
		execute(op);
		IFolder movedFolder = getWorkspaceRoot().getFolder(targetPathWithName);
		assertTrue(movedFolder.exists(), "Folder move failed");
		assertTrue(snap.isValid(targetProject), "Folder content was altered");

		undo();
		movedFolder = getWorkspaceRoot().getFolder(targetPathWithName);
		assertFalse(movedFolder.exists(), "Move undo failed");
		assertTrue(snap.isValid(testProject), "Folder content was altered on undo");

		redo();
		movedFolder = getWorkspaceRoot().getFolder(targetPathWithName);
		assertTrue(movedFolder.exists(), "Folder move failed");
		assertTrue(snap.isValid(targetProject), "Folder content was altered");
	}

	@Test
	public void testFolderCopyUndoRedo() throws ExecutionException,
			CoreException {
		// copying with same name to a new project
		CopyResourcesOperation op = new CopyResourcesOperation(
				new IResource[] { testFolder }, targetProject.getFullPath(),
				"testFolderCopy");
		FolderSnapshot snap = new FolderSnapshot(testFolder);
		execute(op);
		IFolder copiedFolder = targetProject.getFolder(testFolder.getName());
		assertTrue(copiedFolder.exists(), "Folder copy failed");
		assertTrue(snap.isValid(testProject), "Source folder was altered");
		assertTrue(snap.isValid(targetProject), "Folder copy does not match");

		undo();
		assertFalse(copiedFolder.exists(), "Copy undo failed");

		redo();
		assertTrue(snap.isValid(targetProject), "Folder not restored properly on redo");
		assertTrue(snap.isValid(testProject), "Source folder was altered");
	}

	@Test
	public void testFolderCopyLinkUndoRedo() throws ExecutionException,
			CoreException {
		// copying with same name to a new project
		CopyResourcesOperation op = new CopyResourcesOperation(
				new IResource[] { testLinkedFolder }, targetProject
						.getFullPath(), "testLinkedFolderCopy");
		FolderSnapshot snap = new FolderSnapshot(testLinkedFolder);
		execute(op);
		IFolder copiedFolder = targetProject.getFolder(testLinkedFolder
				.getName());
		assertTrue(copiedFolder.exists(), "Folder copy failed");
		assertTrue(snap.isValid(testFolder), "Source folder was altered");
		assertTrue(snap.isValid(targetProject), "Folder copy does not match");

		undo();
		assertFalse(copiedFolder.exists(), "Copy undo failed");

		redo();
		assertTrue(snap.isValid(targetProject), "Folder not restored properly on redo");
		assertTrue(snap.isValid(testFolder), "Source folder was altered");
	}

	@Test
	public void testFolderCopyRenameUndoRedo() throws ExecutionException,
			CoreException {
		// copying with a different name to the same project
		CopyResourcesOperation op = new CopyResourcesOperation(testFolder,
				testProject.getFullPath().append(TEST_NEWFOLDER_NAME),
				"testFolderCopyRename");
		FolderSnapshot snap = new FolderSnapshot(testFolder);
		execute(op);

		IFolder copiedFolder = testProject.getFolder(TEST_NEWFOLDER_NAME);
		assertTrue(copiedFolder.exists(), "Folder copy failed");
		assertTrue(snap.isValid(testProject), "Source folder was altered");
		snap.name = TEST_NEWFOLDER_NAME;
		assertTrue(snap.isValid(testProject), "Folder copy does not match");

		undo();
		assertFalse(copiedFolder.exists(), "Copy undo failed");

		redo();
		assertTrue(snap.isValid(testProject), "Folder not restored properly on redo");
		snap.name = TEST_FOLDER_NAME;
		assertTrue(snap.isValid(testProject), "Source folder was altered");

	}

	@Test
	public void testFolderRenameUndoRedo() throws ExecutionException,
			CoreException {
		MoveResourcesOperation op = new MoveResourcesOperation(testFolder,
				testProject.getFullPath().append(TEST_NEWFOLDER_NAME),
				"testFolderRename");
		FolderSnapshot snap = new FolderSnapshot(testFolder);
		execute(op);
		IFolder renamedFolder = testProject.getFolder(TEST_NEWFOLDER_NAME);
		assertTrue(renamedFolder.exists(), "Project rename failed");
		snap.name = TEST_NEWFOLDER_NAME;
		assertTrue(snap.isValid(testProject), "Folder content was altered on rename");

		undo();
		snap.name = TEST_FOLDER_NAME;
		assertTrue(snap.isValid(testProject), "Folder content was altered on undo rename");
		assertFalse(renamedFolder.exists(), "Undo rename failed");

		redo();
		snap.name = TEST_NEWFOLDER_NAME;
		assertTrue(snap.isValid(testProject), "Folder content was altered on redo rename");
	}

	@Test
	public void testFolderDeleteUndoRedo() throws ExecutionException,
			CoreException {
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testSubFolder }, "testFolderDelete", false);
		FolderSnapshot snap = new FolderSnapshot(testSubFolder);
		execute(op);
		assertFalse(testSubFolder.exists(), "Folder delete failed");
		undo();
		assertTrue(testSubFolder.exists(), "Folder recreation failed");
		assertTrue(snap.isValid(testSubFolder.getParent()), "Folder content was altered on undo");
		redo();
		assertFalse(testSubFolder.exists(), "Redo delete failed");
	}

	@Test
	public void testNestedRedundantFolderDeleteUndoRedo()
			throws ExecutionException, CoreException {
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testFolder, testSubFolder },
				"testNestedRedundantFolderDelete", false);
		FolderSnapshot snap = new FolderSnapshot(testFolder);
		execute(op);
		assertFalse(testFolder.exists(), "Folder delete failed");
		undo();
		assertTrue(testFolder.exists(), "Folder recreation failed");
		assertTrue(testSubFolder.exists(), "SubFolder recreation failed");
		assertTrue(snap.isValid(testFolder.getParent()), "Folder content was altered on undo");
		redo();
		assertFalse(testFolder.exists(), "Redo delete failed");
	}

	@Test
	public void testNestedRedundantFileDeleteUndoRedo()
			throws ExecutionException, CoreException {
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testFolder, testFileWithContent },
				"testNestedRedundantFileDelete", false);
		FolderSnapshot snap = new FolderSnapshot(testFolder);
		execute(op);
		assertFalse(testFolder.exists(), "Folder delete failed");
		undo();
		assertTrue(testFolder.exists(), "Folder recreation failed");
		assertTrue(testSubFolder.exists(), "SubFolder recreation failed");
		assertTrue(testFileWithContent.exists(), "File recreation failed");
		assertTrue(snap.isValid(testFolder.getParent()), "Folder content was altered on undo");
		redo();
		assertFalse(testFolder.exists(), "Redo delete failed");
	}

	@Test
	public void testFolderDeleteLinkedUndoRedo() throws ExecutionException,
			CoreException {
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testLinkedFolder }, "testFolderDeleteLinked",
				false);
		FolderSnapshot snap = new FolderSnapshot(testLinkedFolder);
		execute(op);
		assertFalse(testLinkedFolder.exists(), "Folder delete failed");
		undo();
		assertTrue(testLinkedFolder.exists(), "Folder recreation failed");
		assertTrue(snap.isValid(testLinkedFolder.getParent()), "Folder content was altered on undo");
		redo();
		assertFalse(testLinkedFolder.exists(), "Redo delete failed");
	}

	@Test
	public void testFileCreateLeafUndoRedo() throws ExecutionException,
			CoreException {
		IFile file = getWorkspaceRoot().getFile(
				testProject.getFullPath().append(TEST_NEWFILE_NAME));
		CreateFileOperation op = new CreateFileOperation(file, null,
				getContents(getRandomString()), "testFileCreateLeaf");
		assertFalse(file.exists(), "File should not exist before test is run");
		execute(op);
		assertTrue(file.exists(), "File creation failed");
		FileSnapshot snapshot = new FileSnapshot(file);
		undo();
		assertFalse(file.exists(), "File deletion failed");
		redo();
		assertTrue(file.exists(), "File recreation failed");
		assertTrue(snapshot.isValid(file.getParent()), "File content improperly restored");
	}

	@Test
	public void testFileCreateNestedInProjectUndoRedo()
			throws ExecutionException, CoreException {
		// Uses file name with non-existent folder parents
		IFile file = getWorkspaceRoot().getFile(
				testProject.getFullPath().append(TEST_NEWNESTEDFILE_NAME));
		CreateFileOperation op = new CreateFileOperation(file, null,
				getContents(getRandomString()), "testFileCreateNestedInProject");
		assertFalse(file.exists(), "File should not exist before test is run");
		execute(op);
		assertTrue(file.exists(), "File creation failed");
		FileSnapshot snapshot = new FileSnapshot(file);

		undo();
		assertFalse(file.exists(), "File deletion failed");
		// Ensure all created parents are gone, too
		IPath path = IPath.fromOSString(TEST_NEWNESTEDFILE_NAME);
		path.removeLastSegments(path.segmentCount() - 1);
		IFolder parent = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(path));
		assertFalse(parent.exists(), "Deletion of created parents failed");

		redo();
		assertTrue(file.exists(), "File recreation failed");
		assertTrue(snapshot.isValid(file.getParent()), "File content improperly restored");
	}

	@Test
	public void testFileCreateNestedInFolderUndoRedo()
			throws ExecutionException, CoreException {
		// Uses file name with non-existent folder parents.
		// Uses subfolder as a parent
		IFile file = getWorkspaceRoot().getFile(
				testSubFolder.getFullPath().append(TEST_NEWNESTEDFILE_NAME));
		CreateFileOperation op = new CreateFileOperation(file, null,
				getContents(getRandomString()),
				"testFileCreateNestedInSubfolder");
		assertFalse(file.exists(), "File should not exist before test is run");
		execute(op);
		assertTrue(file.exists(), "File creation failed");
		FileSnapshot snapshot = new FileSnapshot(file);

		undo();
		assertFalse(file.exists(), "File deletion failed");
		// Ensure all created parents are gone, too
		IPath path = IPath.fromOSString(TEST_NEWNESTEDFILE_NAME);
		path.removeLastSegments(path.segmentCount() - 1);
		IFolder parent = getWorkspaceRoot().getFolder(
				testSubFolder.getFullPath().append(path));
		assertFalse(parent.exists(), "Deletion of created parents failed");

		redo();
		assertTrue(file.exists(), "File recreation failed");
		assertTrue(snapshot.isValid(file.getParent()), "File content improperly restored");
	}

	@Test
	public void testFileCreateLinkedUndoRedo() throws ExecutionException,
			CoreException {
		IFile file = getWorkspaceRoot().getFile(
				testProject.getFullPath().append(TEST_NEWFILE_NAME));
		CreateFileOperation op = new CreateFileOperation(file,
				testFileWithContent.getLocationURI(), null,
				"testFileCreateLink");
		assertFalse(file.exists(), "File should not exist before test is run");

		execute(op);
		assertTrue(file.exists(), "File creation failed");
		assertTrue(file.isLinked(), "File was not created as link");
		assertEquals(readContent(file), readContent(testFileWithContent), "Linked content not equal");

		undo();
		assertFalse(file.exists(), "File deletion failed");

		redo();
		assertTrue(file.isLinked(), "File was not created as link");
		assertEquals(readContent(file), readContent(testFileWithContent), "Linked content not equal");
	}

	@Test
	public void testFileCreateLinkedNestedUndoRedo() throws ExecutionException,
			CoreException {
		IFile file = getWorkspaceRoot().getFile(
				testProject.getFullPath().append(TEST_NEWNESTEDFILE_NAME));
		CreateFileOperation op = new CreateFileOperation(file,
				testFileWithContent.getLocationURI(), null,
				"testFileCreateLinkNested");
		assertFalse(file.exists(), "File should not exist before test is run");

		execute(op);
		assertTrue(file.exists(), "File creation failed");
		assertTrue(file.isLinked(), "File was not created as link");
		assertEquals(readContent(file), readContent(testFileWithContent), "Linked content not equal");

		undo();
		assertFalse(file.exists(), "File deletion failed");
		// Ensure all created parents are gone, too
		IPath path = IPath.fromOSString(TEST_NEWNESTEDFILE_NAME);
		path.removeLastSegments(path.segmentCount() - 1);
		IFolder parent = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(path));
		assertFalse(parent.exists(), "Deletion of created parents failed");

		redo();
		assertTrue(file.isLinked(), "File was not created as link");
		assertEquals(readContent(file), readContent(testFileWithContent), "Linked content not equal");
	}

	@Test
	public void testFileMoveUndoRedo() throws ExecutionException, CoreException {
		// Moving from a folder in one project to the top level of another
		// project
		IPath targetPath = targetProject.getFullPath().append(
				testFileWithContent.getName());
		MoveResourcesOperation op = new MoveResourcesOperation(
				testFileWithContent, targetPath, "testFileMove");
		FileSnapshot snap = new FileSnapshot(testFileWithContent);
		execute(op);
		IFile movedFile = getWorkspaceRoot().getFile(targetPath);
		assertTrue(movedFile.exists(), "File move failed");
		assertTrue(snap.isValid(targetProject), "File content was altered");

		undo();
		movedFile = getWorkspaceRoot().getFile(targetPath);
		assertFalse(movedFile.exists(), "Move undo failed");
		assertTrue(snap.isValid(testFolder), "File content was altered on undo");

		redo();
		movedFile = getWorkspaceRoot().getFile(targetPath);
		assertTrue(movedFile.exists(), "File move failed");
		assertTrue(snap.isValid(targetProject), "File content was altered");
	}

	@Test
	public void testFileMoveAndOverwriteUndoRedo() throws ExecutionException,
			CoreException {
		// Moving a file from a folder inside that the same folder on top of an
		// existent file
		IPath sourcePath = emptyTestFile.getFullPath();
		IPath targetPath = testFileWithContent.getFullPath();
		MoveResourcesOperation op = new MoveResourcesOperation(emptyTestFile,
				targetPath, "testFileMoveOverwrite");
		FileSnapshot source = new FileSnapshot(emptyTestFile);
		FileSnapshot overwritten = new FileSnapshot(testFileWithContent);
		execute(op);
		IFile sourceFile = getWorkspaceRoot().getFile(sourcePath);
		assertFalse(sourceFile.exists(), "File move failed");
		source.name = TEST_RANDOMFILE_NAME;
		assertTrue(source.isValid(testFolder), "Source content was altered at target");

		undo();
		assertTrue(sourceFile.exists(), "File restore failed");
		assertTrue(overwritten.isValid(testFolder), "Overwritten file was not restored");
		source.name = TEST_EMPTYFILE_NAME;
		assertTrue(source.isValid(testFolder), "Source file content was not restored");

		redo();
		sourceFile = getWorkspaceRoot().getFile(sourcePath);
		assertFalse(sourceFile.exists(), "File move failed");
		source.name = TEST_RANDOMFILE_NAME;
		assertTrue(source.isValid(testFolder), "Source content was altered at target");
	}

	@Test
	public void testFileCopyUndoRedo() throws ExecutionException, CoreException {
		// copying with same name to a new project
		CopyResourcesOperation op = new CopyResourcesOperation(
				new IResource[] { testFileWithContent }, targetProject
						.getFullPath(), "testFileCopy");
		FileSnapshot snap = new FileSnapshot(testFileWithContent);
		execute(op);
		IFile copiedFile = targetProject.getFile(testFileWithContent.getName());
		assertTrue(copiedFile.exists(), "File copy failed");
		assertTrue(snap.isValid(testFolder), "Source file was altered");
		assertTrue(snap.isValid(targetProject), "File copy does not match");

		undo();
		assertFalse(copiedFile.exists(), "Copy undo failed");

		redo();
		assertTrue(snap.isValid(targetProject), "File not restored properly on redo");
		assertTrue(snap.isValid(testFolder), "Source file was altered");
	}

	@Test
	public void testFileCopyLinkUndoRedo() throws ExecutionException,
			CoreException {
		// copying with same name to a new project
		CopyResourcesOperation op = new CopyResourcesOperation(
				new IResource[] { testLinkedFile },
				targetProject.getFullPath(), "testFileLinkCopy");
		FileSnapshot snap = new FileSnapshot(testLinkedFile);
		execute(op);
		IFile copiedFile = targetProject.getFile(testLinkedFile.getName());
		assertTrue(copiedFile.exists(), "File copy failed");
		assertTrue(snap.isValid(testFolder), "Source file was altered");
		assertTrue(snap.isValid(targetProject), "File copy does not match");

		undo();
		assertFalse(copiedFile.exists(), "Copy undo failed");

		redo();
		assertTrue(snap.isValid(targetProject), "File not restored properly on redo");
		assertTrue(snap.isValid(testFolder), "Source file was altered");
	}

	@Test
	public void testFileCopyRenameUndoRedo() throws ExecutionException,
			CoreException {
		// copying with a different name to the same project
		CopyResourcesOperation op = new CopyResourcesOperation(
				testFileWithContent, testProject.getFullPath().append(
						TEST_NEWFILE_NAME), "testFileCopyRename");
		FileSnapshot snap = new FileSnapshot(testFileWithContent);
		execute(op);

		IFile copiedFile = testProject.getFile(TEST_NEWFILE_NAME);
		assertTrue(copiedFile.exists(), "File copy failed");
		assertTrue(snap.isValid(testFolder), "Source folder was altered");
		snap.name = TEST_NEWFILE_NAME;
		assertTrue(snap.isValid(testProject), "File copy does not match");

		undo();
		assertFalse(copiedFile.exists(), "Copy undo failed");

		redo();
		assertTrue(snap.isValid(testProject), "File not restored properly on redo");
		snap.name = TEST_RANDOMFILE_NAME;
		assertTrue(snap.isValid(testFolder), "Source folder was altered");
	}

	@Test
	public void testFileCopyAndOverwriteUndoRedo() throws ExecutionException,
			CoreException {
		// Copying from a file in a folder to the same folder on top of an
		// existent file
		IPath targetPath = testFileWithContent.getFullPath();
		CopyResourcesOperation op = new CopyResourcesOperation(emptyTestFile,
				targetPath, "testFileMoveOverwrite");
		FileSnapshot source = new FileSnapshot(emptyTestFile);
		FileSnapshot overwritten = new FileSnapshot(testFileWithContent);
		execute(op);
		assertTrue(source.isValid(testFolder), "Source content was altered");
		source.name = TEST_RANDOMFILE_NAME;
		assertTrue(source.isValid(testFolder), "Source content was altered at target");

		undo();
		assertTrue(overwritten.isValid(testFolder), "Overwritten file was not restored");
		source.name = TEST_EMPTYFILE_NAME;
		assertTrue(source.isValid(testFolder), "Source file content was not restored");

		redo();
		source.name = TEST_RANDOMFILE_NAME;
		assertTrue(source.isValid(testFolder), "Source content was altered at target");
	}

	@Test
	public void testFileRenameUndoRedo() throws ExecutionException,
			CoreException {
		MoveResourcesOperation op = new MoveResourcesOperation(
				testFileInProject, testProject.getFullPath().append(
						TEST_NEWFILE_NAME), "testFileRename");
		FileSnapshot snap = new FileSnapshot(testFileInProject);
		execute(op);
		IFile renamedFile = testProject.getFile(TEST_NEWFILE_NAME);
		assertTrue(renamedFile.exists(), "File rename failed");
		snap.name = TEST_NEWFILE_NAME;
		assertTrue(snap.isValid(testProject), "File content was altered on rename");

		undo();
		snap.name = TEST_FILEINPROJECT_NAME;
		assertTrue(snap.isValid(testProject), "File content was altered on undo rename");
		assertFalse(renamedFile.exists(), "Undo rename failed");

		redo();
		snap.name = TEST_NEWFILE_NAME;
		assertTrue(snap.isValid(testProject), "File content was altered on redo rename");
	}

	@Test
	public void testFileDeleteUndoRedo() throws ExecutionException,
			CoreException {
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testFileWithContent }, "testFileDelete",
				false);
		FileSnapshot snap = new FileSnapshot(testFileWithContent);
		execute(op);
		assertFalse(testFileWithContent.exists(), "File delete failed");
		undo();
		assertTrue(testFileWithContent.exists(), "File recreation failed");
		assertTrue(snap.isValid(testFileWithContent.getParent()), "File content was altered on undo");
		redo();
		assertFalse(testFileWithContent.exists(), "Redo delete failed");
	}

	@Test
	public void testFileLinkedDeleteUndoRedo() throws ExecutionException,
			CoreException {
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testLinkedFile }, "testLinkedFileDelete",
				false);
		FileSnapshot snap = new FileSnapshot(testLinkedFile);
		execute(op);
		assertFalse(testLinkedFile.exists(), "File delete failed");
		undo();
		assertTrue(testLinkedFile.exists(), "File recreation failed");
		assertTrue(snap.isValid(testLinkedFile.getParent()), "File content was altered on undo");
		redo();
		assertFalse(testLinkedFile.exists(), "Redo delete failed");
	}

	@Test
	public void testFileAndFolderMoveSameDests() throws ExecutionException,
			CoreException {
		IPath targetPath = targetProject.getFullPath();
		MoveResourcesOperation op = new MoveResourcesOperation(new IResource[] {
				testSubFolder, testFileWithContent }, targetPath,
				"testFileAndFolderMove");
		FolderSnapshot snapFolder = new FolderSnapshot(testSubFolder);
		FileSnapshot snapFile = new FileSnapshot(testFileWithContent);
		execute(op);
		IFolder movedFolder = getWorkspaceRoot().getFolder(
				targetPath.append(TEST_SUBFOLDER_NAME));
		assertTrue(movedFolder.exists(), "Folder move failed");
		assertTrue(snapFolder.isValid(targetProject), "Folder content was altered");
		IFile movedFile = getWorkspaceRoot().getFile(
				targetPath.append(TEST_RANDOMFILE_NAME));
		assertTrue(movedFile.exists(), "File move failed");
		assertTrue(snapFile.isValid(targetProject), "File content was altered");

		undo();
		movedFolder = getWorkspaceRoot().getFolder(
				targetPath.append(TEST_SUBFOLDER_NAME));
		assertFalse(movedFolder.exists(), "Move undo failed");
		assertTrue(snapFolder.isValid(testFolder), "Folder content was altered on undo");
		movedFile = getWorkspaceRoot().getFile(
				targetPath.append(TEST_RANDOMFILE_NAME));
		assertFalse(movedFolder.exists(), "Move undo failed");
		assertTrue(snapFile.isValid(testFolder), "File content was altered on undo");

		redo();
		movedFolder = getWorkspaceRoot().getFolder(
				targetPath.append(TEST_SUBFOLDER_NAME));
		assertTrue(movedFolder.exists(), "Folder move failed");
		assertTrue(snapFolder.isValid(targetProject), "Folder content was altered");
		movedFile = getWorkspaceRoot().getFile(
				targetPath.append(TEST_RANDOMFILE_NAME));
		assertTrue(movedFile.exists(), "File move failed");
		assertTrue(snapFile.isValid(targetProject), "File content was altered");
	}

	@Test
	public void testFileAndFolderCopyDifferentDests()
			throws ExecutionException, CoreException {
		// copying a file and folder to different destination projects,
		// assigning new names to a new project
		// The folder gets a new name, the file retains the old name
		CopyResourcesOperation op = new CopyResourcesOperation(new IResource[] {
				testSubFolder, testFileWithContent }, new IPath[] {
				testProject.getFullPath().append(TEST_NEWFOLDER_NAME),
				targetProject.getFullPath().append(
						testFileWithContent.getName()) },
				"testFileAndFolderDifferentDests");
		FolderSnapshot snapFolder = new FolderSnapshot(testSubFolder);
		FileSnapshot snapFile = new FileSnapshot(testFileWithContent);
		execute(op);
		IFolder copiedFolder = testProject.getFolder(TEST_NEWFOLDER_NAME);
		assertTrue(copiedFolder.exists(), "Folder copy failed");
		assertTrue(snapFolder.isValid(testFolder), "Source folder was altered");
		snapFolder.name = TEST_NEWFOLDER_NAME;
		assertTrue(snapFolder.isValid(testProject), "Folder copy does not match");
		IFile copiedFile = targetProject.getFile(testFileWithContent.getName());
		assertTrue(copiedFile.exists(), "File copy failed");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered");
		assertTrue(snapFile.isValid(targetProject), "File copy does not match");

		undo();
		assertFalse(copiedFolder.exists(), "Copy folder undo failed");
		assertFalse(copiedFile.exists(), "Copy file undo failed");
		snapFolder.name = testSubFolder.getName();
		assertTrue(snapFile.isValid(testFolder), "Source file was altered during undo");
		assertTrue(snapFolder.isValid(testFolder), "Source folder was altered during undo");

		redo();
		assertTrue(snapFolder.isValid(testFolder), "Source folder was altered during redo");
		snapFolder.name = TEST_NEWFOLDER_NAME;
		assertTrue(snapFolder.isValid(testProject), "Folder copy does not match on redo");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered during redo");
		assertTrue(snapFile.isValid(targetProject), "File copy does not match on redo");
	}

	@Test
	public void testFileAndFolderCopyDifferentNames()
			throws ExecutionException, CoreException {
		// copying a file and folder to a new project, assigning new names to a
		// new project
		CopyResourcesOperation op = new CopyResourcesOperation(new IResource[] {
				testSubFolder, testFileWithContent }, new IPath[] {
				targetProject.getFullPath().append(TEST_NEWFOLDER_NAME),
				targetProject.getFullPath().append(TEST_NEWFILE_NAME) },
				"testFileAndFolderDifferentNames");
		FolderSnapshot snapFolder = new FolderSnapshot(testSubFolder);
		FileSnapshot snapFile = new FileSnapshot(testFileWithContent);
		execute(op);
		IFolder copiedFolder = targetProject.getFolder(TEST_NEWFOLDER_NAME);
		assertTrue(copiedFolder.exists(), "Folder copy failed");
		assertTrue(snapFolder.isValid(testFolder), "Source folder was altered");
		snapFolder.name = TEST_NEWFOLDER_NAME;
		assertTrue(snapFolder.isValid(targetProject), "Folder copy does not match");
		IFile copiedFile = targetProject.getFile(TEST_NEWFILE_NAME);
		assertTrue(copiedFile.exists(), "File copy failed");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered");
		snapFile.name = TEST_NEWFILE_NAME;
		assertTrue(snapFile.isValid(targetProject), "File copy does not match");

		undo();
		assertFalse(copiedFolder.exists(), "Copy folder undo failed");
		assertFalse(copiedFile.exists(), "Copy file undo failed");
		snapFolder.name = testSubFolder.getName();
		assertTrue(snapFolder.isValid(testFolder), "Source file was altered during undo");
		snapFile.name = testFileWithContent.getName();
		assertTrue(snapFile.isValid(testFolder), "Source folder was altered during undo");

		redo();
		assertTrue(snapFolder.isValid(testFolder), "Source folder was altered during redo");
		snapFolder.name = TEST_NEWFOLDER_NAME;
		assertTrue(snapFolder.isValid(targetProject), "Folder copy does not match on redo");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered during redo");
		snapFile.name = TEST_NEWFILE_NAME;
		assertTrue(snapFile.isValid(targetProject), "File copy does not match on redo");
	}

	@Test
	public void testRedundantFileAndFolderCopy() throws CoreException,
			ExecutionException {
		// copying a file which is a child of a folder, keeping same name to a
		// new project
		CopyResourcesOperation op = new CopyResourcesOperation(new IResource[] {
				testFolder, testFileWithContent }, targetProject.getFullPath(),
				"testRedundantFileAndFolderCopy");
		FolderSnapshot snapFolder = new FolderSnapshot(testFolder);
		FileSnapshot snapFile = new FileSnapshot(testFileWithContent);
		execute(op);
		IFolder copiedFolder = targetProject.getFolder(testFolder.getName());
		assertTrue(copiedFolder.exists(), "Folder copy failed");
		assertTrue(snapFolder.isValid(testProject), "Source folder was altered");
		assertTrue(snapFolder.isValid(targetProject), "Folder copy does not match");
		IFile copiedFile = targetProject.getFile(testFileWithContent.getName());
		assertFalse(copiedFile.exists(), "Nested file should not have been copied to new location");
		copiedFile = testFolder.getFile(testFileWithContent.getName());
		assertTrue(copiedFile.exists(), "Nested file should have been copied to existing parent");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered");

		undo();
		assertFalse(copiedFolder.exists(), "Copy folder undo failed");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered during undo");
		assertTrue(snapFolder.isValid(testProject), "Source folder was altered during undo");

		redo();
		assertTrue(snapFolder.isValid(testProject), "Source folder was altered during redo");
		assertTrue(snapFolder.isValid(targetProject), "Folder copy does not match on redo");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered during redo");
	}

	@Test
	public void testFileAndFolderCopySameDests() throws ExecutionException,
			CoreException {
		// copying a file and folder, keeping same name to a new project
		CopyResourcesOperation op = new CopyResourcesOperation(new IResource[] {
				testSubFolder, testFileWithContent }, targetProject
				.getFullPath(), "testFileAndFolderCopy");
		FolderSnapshot snapFolder = new FolderSnapshot(testSubFolder);
		FileSnapshot snapFile = new FileSnapshot(testFileWithContent);
		execute(op);
		IFolder copiedFolder = targetProject.getFolder(testSubFolder.getName());
		assertTrue(copiedFolder.exists(), "Folder copy failed");
		assertTrue(snapFolder.isValid(testFolder), "Source folder was altered");
		assertTrue(snapFolder.isValid(targetProject), "Folder copy does not match");
		IFile copiedFile = targetProject.getFile(testFileWithContent.getName());
		assertTrue(copiedFile.exists(), "File copy failed");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered");
		assertTrue(snapFile.isValid(targetProject), "File copy does not match");

		undo();
		assertFalse(copiedFolder.exists(), "Copy folder undo failed");
		assertFalse(copiedFile.exists(), "Copy file undo failed");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered during undo");
		assertTrue(snapFolder.isValid(testFolder), "Source folder was altered during undo");

		redo();
		assertTrue(snapFolder.isValid(testFolder), "Source folder was altered during redo");
		assertTrue(snapFolder.isValid(targetProject), "Folder copy does not match on redo");
		assertTrue(snapFile.isValid(testFolder), "Source file was altered during redo");
		assertTrue(snapFile.isValid(targetProject), "File copy does not match on redo");
	}

	@Test
	public void testWorkspaceUndoMonitor() throws ExecutionException,
			CoreException {
		// First we copy the project to the target location
		// This gives us lots of stuff to delete in order to manufacture some
		// workspace changes
		CopyProjectOperation op = new CopyProjectOperation(testProject,
				TEST_NEWPROJECT_NAME, null, "testProjectCopy");
		execute(op);
		// Now we are going to create a new file
		IFile file = getWorkspaceRoot().getFile(
				testProject.getFullPath().append(TEST_NEWFILE_NAME));
		CreateFileOperation op2 = new CreateFileOperation(file, null,
				getContents(getRandomString()), "testFileCreateLeaf");
		execute(op2);
		assertTrue(op2.canUndo(), "Operation should be valid");
		int changes = 0;
		// back door delete the new file
		file.delete(true, getMonitor());
		changes++;
		// don't count marker changes (bug 559539)
		for (int i = 0; i < NUM_CHANGES; i++) {
			IMarker marker = emptyTestFile.createMarker(IMarker.BOOKMARK);
			marker.setAttributes(initialAttributes);
			marker.delete();
		}
		// op still doesn't know it's invalid because undo monitor hasn't
		// had changes to force checking it.
		assertTrue(op2.canUndo(), "Operation should be valid");

		// Now perform a bunch of changes
		emptyTestFile.delete(true, getMonitor());
		changes++;
		testFileInProject.delete(true, getMonitor());
		changes++;
		testFileInSubFolder.delete(true, getMonitor());
		changes++;
		testFileWithContent.delete(true, getMonitor());
		changes++;
		testLinkedFile.delete(true, getMonitor());
		changes++;
		testLinkedFolder.delete(true, getMonitor());
		changes++;
		testSubFolder.delete(true, getMonitor());
		changes++;
		testFolder.delete(true, getMonitor());
		changes++;
		testFolder = testProject.getFolder(TEST_FOLDER_NAME);
		testFolder.create(true, true, getMonitor());
		changes++;
		testFileInProject = testProject.getFile(TEST_FILEINPROJECT_NAME);
		testFileInProject.create(getContents(getRandomString()), true,
				getMonitor());
		changes++;
		testSubFolder = testFolder.getFolder(TEST_SUBFOLDER_NAME);
		testSubFolder.create(true, true, getMonitor());
		changes++;
		emptyTestFile = testFolder.getFile(TEST_EMPTYFILE_NAME);
		emptyTestFile.create(getContents(FILE_CONTENTS_EMPTY), true,
				getMonitor());
		changes++;

		assertTrue(changes >= NUM_CHANGES, "Need to make at least the minimum number of changes");
		assertFalse(op2.canUndo(), "Operation should be invalid");
	}

	@Test
	public void testProjectCopyUndoInvalid() throws ExecutionException,
			CoreException {
		// Create a new copy of a project
		CopyProjectOperation op = new CopyProjectOperation(testProject,
				TEST_NEWPROJECT_NAME, null, "testProjectCopyUndoInvalid");
		execute(op);
		// Now we "back door" delete one of the files in the source project
		emptyTestFile.delete(true, getMonitor());
		// The operation should know that undoing is dangerous
		undoExpectFail(op);
	}

	@Test
	public void test162655() throws ExecutionException, CoreException {
		DeleteResourcesOperation op = new DeleteResourcesOperation(
				new IResource[] { testProject }, "testProjectDelete", false);
		execute(op);
		assertFalse(testProject.exists(), "Project delete failed");

		// recreate outside the scope of undo
		testProject = getWorkspace().getRoot().getProject(TEST_PROJECT_NAME);
		testProject.create(getMonitor());
		testProject.open(getMonitor());
		assertTrue(testProject.exists(), "Project creation failed");

		// Now that project exists again, the undo should fail.
		undoExpectFail(op);
	}

	@Test
	public void test250125() throws ExecutionException {
		IFolder folder = getWorkspaceRoot().getFolder(
				testProject.getFullPath().append(TEST_NEWFOLDER_NAME));
		CreateFolderOperation op = new CreateFolderOperation(folder, null,
				"testFolderCreateLeaf");
		assertFalse(folder.exists(), "Folder should not exist before test is run");
		IFile file = getWorkspaceRoot().getFile(folder.getFullPath().append(TEST_NEWFILE_NAME));
		CreateFileOperation fileOp = new CreateFileOperation(file, null, null, "file operation");
		assertFalse(file.exists(), "File should not exist yet");
		assertTrue(op.computeExecutionStatus(getMonitor()).isOK(), "op state is valid");
		assertTrue(fileOp.computeExecutionStatus(getMonitor()).isOK(), "op state is valid");
		execute(op);
		assertTrue(folder.exists(), "Folder should exist");
		// Now that the folder is created, the file op which also was to create the container
		// should be invalid
		assertFalse(fileOp.computeExecutionStatus(getMonitor()).isOK(), "op state should be invalid");
	}
}
