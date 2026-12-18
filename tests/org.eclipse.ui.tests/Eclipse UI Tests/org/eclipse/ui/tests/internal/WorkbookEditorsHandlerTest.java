/*******************************************************************************
 * Copyright (c) 2022 vogella GmbH.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Fabian Pfaff (vogella GmbH) - initial API and implementation
 ******************************************************************************/

package org.eclipse.ui.tests.internal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.List;

import org.eclipse.core.commands.Command;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.ICommandService;
import org.eclipse.ui.handlers.IHandlerService;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.internal.WorkbookEditorsHandler;
import org.eclipse.ui.part.FileEditorInput;
import org.eclipse.ui.tests.harness.util.CloseTestWindowsExtension;
import org.eclipse.ui.tests.harness.util.FileUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

@ExtendWith(CloseTestWindowsExtension.class)
public class WorkbookEditorsHandlerTest {

	private static final String PROJECT_NAME = "WorkbookEditorsHandlerTest";
	private static final String PROJECT_NAME_1 = PROJECT_NAME + 1;
	private static final String PROJECT_NAME_2 = PROJECT_NAME + 2;
	private IWorkbenchWindow activeWindow;
	private IWorkbenchPage activePage;
	private IProject project1;
	private IProject project2;

	@BeforeEach
	public final void setUp() throws CoreException {
		activeWindow = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
		activePage = activeWindow.getActivePage();
		project1 = FileUtil.createProject(PROJECT_NAME_1);
		project2 = FileUtil.createProject(PROJECT_NAME_2);
	}

	@AfterEach
	public final void tearDown() throws Exception {
		if (project1 != null) {
			project1.delete(true, true, null);
			project1 = null;
		}
		if (project2 != null) {
			project2.delete(true, true, null);
			project2 = null;
		}
		activePage.closeAllEditors(false);
	}

	@Test
	public void testSingleFile() throws Exception {
		String fileName = "example.txt";
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project1), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals(fileName, handler.tableItemTexts.get(0), "Display text should match file name");
		assertEquals(fileName, handler.tableItemTexts.get(0),
				"Selection should be on current editor if only one editor is open");
	}

	@Test
	public void testSingleFileWithEditorSplit() throws Exception {
		String fileName = "example.txt";
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project1), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final Command splitCmd = cmdService.getCommand("org.eclipse.ui.window.splitEditor");
		splitCmd.executeWithChecks(handlerService.createExecutionEvent(splitCmd, null));

		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals(fileName, handler.tableItemTexts.get(0), "Display text should match file name");
		assertEquals(fileName, handler.tableItemTexts.get(1), "Display text should match file name");
		assertEquals(fileName, handler.tableItemTexts.get(1),
				"Selection should be the editor that was active before the currently active editor");
	}

	@Test
	public void testMultipleFilesWithNameCollisionAndEditorSplit() throws Exception {
		String fileName = "example.txt";
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project1), true);
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project2), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final Command splitCmd = cmdService.getCommand("org.eclipse.ui.window.splitEditor");
		splitCmd.executeWithChecks(handlerService.createExecutionEvent(splitCmd, null));

		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		// Test without verifying order because order after editor split differs between
		// operating systems right now (only in tests)
		List<String> tableItemTexts = handler.tableItemTexts;
		assertTrue(tableItemTexts.stream().anyMatch(text -> text.equals(PROJECT_NAME_2 + File.separator + fileName)),
				"Text should have folder prepended because of name clash (split editor)");
		assertTrue(tableItemTexts.stream().anyMatch(text -> text.equals(PROJECT_NAME_1 + File.separator + fileName)),
				"Text should have folder prepended because of name clash");
		long referencesToSplitFile = tableItemTexts.stream()
				.filter(text -> text.equals(PROJECT_NAME_2 + File.separator + fileName)).count();
		assertEquals(2, referencesToSplitFile,
				"File in Editor that has been split should show up two times in the popup");
		long referencesOtherFile = tableItemTexts.stream()
				.filter(text -> text.equals(PROJECT_NAME_1 + File.separator + fileName)).count();
		assertEquals(1, referencesOtherFile, "File in editor that has not been split should show up once in the popup");
		assertEquals(3, tableItemTexts.size(), "Popup should contain three editor references");
	}

	@Test
	public void testSingleFileWithEditorClonedTwice() throws Exception {
		String fileName = "example.txt";
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project1), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final Command splitCmd = cmdService.getCommand("org.eclipse.ui.window.newEditor");
		splitCmd.executeWithChecks(handlerService.createExecutionEvent(splitCmd, null));
		splitCmd.executeWithChecks(handlerService.createExecutionEvent(splitCmd, null));

		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals(fileName, handler.tableItemTexts.get(0), "Display text should match file name");
		assertEquals(fileName, handler.tableItemTexts.get(1), "Display text should match file name");
		assertEquals(fileName, handler.tableItemTexts.get(2), "Display text should match file name");
		assertEquals(fileName, handler.tableItemTexts.get(1),
				"Selection should be the editor that was active before the currently active editor");
	}

	@Test
	public void testFileWithNameConflictWithEditorClonedTwice() throws Exception {
		String fileName = "example.txt";
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project1), true);
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project2), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final Command splitCmd = cmdService.getCommand("org.eclipse.ui.window.newEditor");
		splitCmd.executeWithChecks(handlerService.createExecutionEvent(splitCmd, null));
		splitCmd.executeWithChecks(handlerService.createExecutionEvent(splitCmd, null));

		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals(PROJECT_NAME_2 + File.separator + fileName, handler.tableItemTexts.get(0),
				"Display text should match file name");
		assertEquals(PROJECT_NAME_2 + File.separator + fileName, handler.tableItemTexts.get(1),
				"Display text should match file name");
		assertEquals(PROJECT_NAME_2 + File.separator + fileName, handler.tableItemTexts.get(2),
				"Display text should match file name");
		assertEquals(PROJECT_NAME_1 + File.separator + fileName, handler.tableItemTexts.get(3),
				"Display text should match file name");
		assertEquals(PROJECT_NAME_2 + File.separator + fileName, handler.tableItemTexts.get(1),
				"Selection should be the editor that was active before the currently active editor");
	}

	@Test
	public void testMultipleFilesWithNoNameConflict() throws Exception {
		String fileName = "example.txt";
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project1), true);
		String fileName2 = "example2.txt";
		IDE.openEditor(activePage, FileUtil.createFile(fileName2, project1), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals(fileName2, handler.tableItemTexts.get(0), "Display text should match file name");
		assertEquals(fileName, handler.tableItemTexts.get(1), "Display text should match file name");
		assertEquals(fileName, handler.tableItemTexts.get(1),
				"Selection should be the editor that was active before the currently active editor");
	}

	@Test
	public void testTwoFilesWithNameClash() throws Exception {
		String fileName = "example.txt";
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project1), true);
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project2), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals(PROJECT_NAME_2 + File.separator + fileName, handler.tableItemTexts.get(0),
				"Text should have folder prepended because of name clash");
		assertEquals(PROJECT_NAME_1 + File.separator + fileName, handler.tableItemTexts.get(1),
				"Text should have folder prepended because of name clash");
		assertEquals(PROJECT_NAME_1 + File.separator + fileName, handler.tableItemTexts.get(1),
				"Selection should be the editor that was active before the currently active editor");
	}

	@Test
	public void testMultipleFilesWithOneNameClash() throws Exception {
		String fileName = "example.txt";
		String otherFileName = "other.txt";
		IDE.openEditor(activePage, FileUtil.createFile(otherFileName, project1), true);
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project1), true);
		IDE.openEditor(activePage, FileUtil.createFile(fileName, project2), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals(PROJECT_NAME_2 + File.separator + fileName, handler.tableItemTexts.get(0),
				"Text should have folder prepended because of name clash");
		assertEquals(PROJECT_NAME_1 + File.separator + fileName, handler.tableItemTexts.get(1),
				"Text should have folder prepended because of name clash");
		assertEquals(otherFileName, handler.tableItemTexts.get(2), "Display name should equal to file name");
		assertEquals(PROJECT_NAME_1 + File.separator + fileName, handler.tableItemTexts.get(1),
				"Selection should be the editor that was active before the currently active editor");
	}

	@Test
	public void testMultipleFilesWithSharedParentFolders() throws Exception {
		String fileName = "example.txt";
		String path1 = "test1/foo/bar/baz/";
		String path2 = "test2/foo/bar/baz/";
		FileUtil.createFolder(project1.getFolder(path1), true, false, null);
		FileUtil.createFolder(project1.getFolder(path2), true, false, null);
		IDE.openEditor(activePage, FileUtil.createFile(path1 + fileName, project1), true);
		IDE.openEditor(activePage, FileUtil.createFile(path2 + fileName, project1), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals("test2" + File.separator + "..." + File.separator + fileName, handler.tableItemTexts.get(0),
				"Text should have first differing folder and the mark for collapsed matching folders prepended");
		assertEquals("test1" + File.separator + "..." + File.separator + fileName, handler.tableItemTexts.get(1),
				"Text should have first differing folder and the mark for collapsed matching folders prepended");
		assertEquals("test1" + File.separator + "..." + File.separator + fileName, handler.tableItemTexts.get(1),
				"Selection should be the editor that was active before the currently active editor");
	}

	@Test
	public void testMultipleFilesWithSharedParentFoldersButNotAllShareTheSameParentFolders() throws Exception {
		String fileName = "example.txt";
		String path1 = "test1/foo/bar/baz/";
		String path2 = "test2/foo/bar/baz/";
		String path3 = "test2/foo/bar/";
		FileUtil.createFolder(project1.getFolder(path1), true, false, null);
		FileUtil.createFolder(project1.getFolder(path2), true, false, null);
		IDE.openEditor(activePage, FileUtil.createFile(path1 + fileName, project1),
				true);
		IDE.openEditor(activePage, FileUtil.createFile(path2 + fileName, project1),
				true);
		IDE.openEditor(activePage, FileUtil.createFile(path3 + fileName, project1), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals("bar" + File.separator + fileName, handler.tableItemTexts.get(0),
				"Text should have parent folder prepended");
		assertEquals(String.join(File.separator, "test2", "...", fileName), handler.tableItemTexts.get(1),
				"Text should have first differing folder and the mark for collapsed matching folders prepended");
		assertEquals(String.join(File.separator, "test1", "...", fileName), handler.tableItemTexts.get(2),
				"Text should have first differing folder and the mark for collapsed matching folders prepended");
		assertEquals(1, handler.selectionTexts.size(), "There should only ever be one selected editor");
		assertEquals(String.join(File.separator, "test2", "...", fileName), handler.tableItemTexts.get(1),
				"Selection should be the editor that was active before the currently active editor");
	}

	@Test
	public void testTwoFilesWithNameClashButEditorInputNameIsDiffereentThanFileName() throws Exception {
		String fileName = "example.txt";
		String editorInputName = "Example";
		class EditorInputWithCustomName extends FileEditorInput {

			public EditorInputWithCustomName(IFile file) {
				super(file);
			}

			@Override
			public String getName() {
				return editorInputName;
			}
		}

		IFile file1 = FileUtil.createFile(fileName, project1);
		IFile file2 = FileUtil.createFile(fileName, project2);
		IDE.openEditor(activePage, new EditorInputWithCustomName(file1),
				IDE.getEditorDescriptor(file1, true, true).getId(), true);
		IDE.openEditor(activePage, new EditorInputWithCustomName(file2),
				IDE.getEditorDescriptor(file2, true, true).getId(), true);
		ICommandService cmdService = PlatformUI.getWorkbench().getService(ICommandService.class);
		final Command cmd = cmdService.getCommand("org.eclipse.ui.window.openEditorDropDown");
		WorkbookEditorsHandlerTestable handler = new WorkbookEditorsHandlerTestable();
		cmd.setHandler(handler);
		IHandlerService handlerService = PlatformUI.getWorkbench().getService(IHandlerService.class);
		final ExecutionEvent event = handlerService.createExecutionEvent(cmd, null);

		handler.execute(event);

		assertEquals(editorInputName, handler.tableItemTexts.get(0), "Display text should match name of editor input");
		assertEquals(editorInputName, handler.tableItemTexts.get(1), "Display text should match name of editor input");
	}

	class WorkbookEditorsHandlerTestable extends WorkbookEditorsHandler {
		List<String> selectionTexts;
		List<String> tableItemTexts;

		/**
		 * This method was solely chosen as an overwrite target because it gets passed
		 * the Table, which we need to get the relevant data for our assertions.
		 */
		@Override
		protected void addKeyListener(Table table, Shell dialog) {
			super.addKeyListener(table, dialog);
			tableItemTexts = Arrays.stream(table.getItems()).map(TableItem::getText).toList();
			selectionTexts = Arrays.stream(table.getSelection()).map(TableItem::getText).toList();
		}

		/**
		 * Don't block the UI thread. Otherwise our tests would hang indefinitely.
		 */
		@Override
		protected void keepOpen(Display display, Shell dialog) {
			dialog.close();
		}
	}

}
