/*******************************************************************************
 * Copyright (c) 2016, 2020 Red Hat Inc. and others
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 * - Mickael Istria (Red Hat Inc.)
 * - Lucas Bullen (Red Hat Inc.)
 *******************************************************************************/
package org.eclipse.ui.tests.datatransfer;

import static org.eclipse.ui.PlatformUI.getWorkbench;
import static org.eclipse.ui.tests.datatransfer.ImportTestUtils.restoreWorkspaceConfiguration;
import static org.eclipse.ui.tests.datatransfer.ImportTestUtils.setWorkspaceAutoBuild;
import static org.eclipse.ui.tests.harness.util.UITestUtil.processEvents;
import static org.eclipse.ui.tests.harness.util.UITestUtil.processEventsUntil;
import static org.eclipse.ui.tests.harness.util.UITestUtil.waitForJobs;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.CharArrayReader;
import java.io.CharArrayWriter;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IProjectDescription;
import org.eclipse.core.resources.IResourceChangeEvent;
import org.eclipse.core.resources.IResourceChangeListener;
import org.eclipse.core.resources.IResourceDelta;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.FileLocator;
import org.eclipse.core.runtime.IAdaptable;
import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.ILogListener;
import org.eclipse.core.runtime.IPath;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.NullProgressMonitor;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.Platform;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.util.IPropertyChangeListener;
import org.eclipse.jface.util.Util;
import org.eclipse.jface.viewers.CheckboxTreeViewer;
import org.eclipse.jface.wizard.ProgressMonitorPart;
import org.eclipse.jface.wizard.WizardDialog;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.swt.widgets.ToolItem;
import org.eclipse.ui.IWorkingSet;
import org.eclipse.ui.IWorkingSetManager;
import org.eclipse.ui.dialogs.FilteredTree;
import org.eclipse.ui.internal.WorkbenchPlugin;
import org.eclipse.ui.internal.wizards.datatransfer.SmartImportJob;
import org.eclipse.ui.internal.wizards.datatransfer.SmartImportRootWizardPage;
import org.eclipse.ui.internal.wizards.datatransfer.SmartImportWizard;
import org.eclipse.ui.tests.datatransfer.contributions.ImportMeProjectConfigurator;
import org.eclipse.ui.tests.harness.util.CloseTestWindowsExtension;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * @since 3.12
 */
@ExtendWith(CloseTestWindowsExtension.class)
public class SmartImportTests {

	private WizardDialog dialog;

	@BeforeEach
	public final void setUp() throws Exception {
		ImportMeProjectConfigurator.configuredProjects.clear();
		clearAll();
		setWorkspaceAutoBuild(true);
	}

	@AfterEach
	public final void tearDown() throws Exception {
		ImportMeProjectConfigurator.configuredProjects.clear();
		clearAll();
		restoreWorkspaceConfiguration();
	}

	private void clearAll() throws CoreException, IOException {
		processEvents();
		boolean closed = true;
		if (dialog != null && dialog.getShell() != null && !dialog.getShell().isDisposed()) {
			closed = dialog.close();
		}
		for (IProject project : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
			IFile projectDescription = project.getFile(IProjectDescription.DESCRIPTION_FILE_NAME);
			IPath projectDescriptionLocation = projectDescription != null ? projectDescription.getRawLocation() : null;

			project.delete(false, false, new NullProgressMonitor());

			// Bug 535940: The project description which may be created from the test run
			// must be removed or further test runs may fail.
			if (projectDescriptionLocation != null) {
				Path projectDescriptionFile = projectDescriptionLocation.toFile().toPath();
				if (Files.exists(projectDescriptionFile)) {
					Files.delete(projectDescriptionFile);
				}
			}
		}
		waitForJobs(100, 300);
		if (!closed) {
			assertTrue(closed, "Wizard dialog was not properly closed!");
		}
	}

	public void runSmartImport(File source) throws OperationCanceledException, InterruptedException {
		SmartImportWizard wizard = new SmartImportWizard();
		wizard.setInitialImportSource(source);
		proceedSmartImportWizard(wizard);
	}

	private void proceedSmartImportWizard(SmartImportWizard wizard) throws InterruptedException {
		Consumer<SmartImportRootWizardPage> doNothing = _ -> {};
		proceedSmartImportWizard(wizard, doNothing);
	}

	private void proceedSmartImportWizard(SmartImportWizard wizard, Consumer<SmartImportRootWizardPage> setSettings)
			throws InterruptedException {
		WizardDialog dialog = new WizardDialog(getWorkbench().getActiveWorkbenchWindow().getShell(), wizard);
		try {
			dialog.setBlockOnOpen(false);
			dialog.open();
			processEvents();
			SmartImportRootWizardPage page = (SmartImportRootWizardPage) wizard
					.getPage(SmartImportRootWizardPage.class.getName());
			setSettings.accept(page);
			final Button okButton = getFinishButton(dialog.buttonBar);
			assertNotNull(okButton);
			processEventsUntil(() -> okButton.isEnabled(), -1);
			finishWizard(wizard);
		} finally {
			if (dialog.getShell() != null && !dialog.getShell().isDisposed()) {
				dialog.close();
			}
		}
	}

	private Button getFinishButton(Control control) {
		if (control instanceof Button b && b.getText().equals(IDialogConstants.FINISH_LABEL)) {
			return b;
		} else if (control instanceof Composite comp) {
			Button res = null;
			for (Control child : comp.getChildren()) {
				res = getFinishButton(child);
				if (res != null) {
					return res;
				}
			}
		}
		return null;
	}

	@Test
	public void testImport6Projects() throws IOException, OperationCanceledException, InterruptedException {
		URL url = FileLocator
				.toFileURL(getClass().getResource("/data/org.eclipse.datatransferArchives/ProjectsArchive.zip"));
		File file = new File(url.getFile());
		runSmartImport(file);
		assertEquals(6, ResourcesPlugin.getWorkspace().getRoot().getProjects().length);
	}

	@Test
	public void testProjectsAreCreatedInASingleWorkspaceOperation() throws Exception {
		AtomicInteger eventsAddingProjects = new AtomicInteger();
		IResourceChangeListener listener = event -> {
			IResourceDelta delta = event.getDelta();
			if (delta != null && delta.getAffectedChildren(IResourceDelta.ADDED).length > 0) {
				eventsAddingProjects.incrementAndGet();
			}
		};
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportBatch");
		try {
			Set<File> directories = new HashSet<>();
			for (int i = 0; i < 3; i++) {
				String name = "batchProject" + i;
				File projectDirectory = new File(tempDir.toFile(), name);
				projectDirectory.mkdirs();
				Files.writeString(new File(projectDirectory, ".project").toPath(),
						"<?xml version=\"1.0\" encoding=\"UTF-8\"?><projectDescription><name>" + name
								+ "</name></projectDescription>");
				directories.add(projectDirectory);
			}
			SmartImportJob job = new SmartImportJob(tempDir.toFile(), Collections.emptySet(), false, false);
			job.setDirectoriesToImport(directories);
			ResourcesPlugin.getWorkspace().addResourceChangeListener(listener, IResourceChangeEvent.POST_CHANGE);
			IStatus status = job.run(new NullProgressMonitor());
			// a delta the workspace deferred to its notification job must arrive before counting
			ResourcesPlugin.getWorkspace().checkpoint(false);

			assertTrue(status.isOK(), "Import failed: " + status);
			assertEquals(directories.size(), ResourcesPlugin.getWorkspace().getRoot().getProjects().length);
			assertEquals(1, eventsAddingProjects.get(),
					"All projects should be created in a single workspace operation");
		} finally {
			ResourcesPlugin.getWorkspace().removeResourceChangeListener(listener);
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}

	@Test
	public void testImportModularProjectsWithSameName()
			throws IOException, OperationCanceledException, InterruptedException {
		URL url = FileLocator
				.toFileURL(getClass().getResource("/data/org.eclipse.datatransferArchives/project"));
		File file = new File(url.getFile());
		runSmartImport(file);

		// Check expected projects are there
		IProject[] projects = ResourcesPlugin.getWorkspace().getRoot().getProjects();
		assertEquals(10, projects.length);

		Set<String> implProjectNames = new HashSet<>();
		for (IProject project : projects) {
			if (project.getLocation().lastSegment().equals("impl")) {
				implProjectNames.add(project.getName());
			}
		}
		assertEquals(3, implProjectNames.size());
		assertTrue(implProjectNames.contains("impl"));
		assertTrue(implProjectNames.contains("module2_impl"));
		assertTrue(implProjectNames.contains("module3_impl"));
	}

	@Test
	public void testImportProjectWithExistingName()
			throws IOException, OperationCanceledException, InterruptedException {
		URL url = FileLocator
				.toFileURL(getClass()
						.getResource("/data/org.eclipse.datatransferArchives/sameNameProject1/sameNameProject"));
		File file = new File(url.getFile());
		runSmartImport(file);

		// Check expected project is there
		IProject[] projects = ResourcesPlugin.getWorkspace().getRoot().getProjects();
		assertEquals(1, projects.length);

		url = FileLocator
				.toFileURL(getClass()
						.getResource("/data/org.eclipse.datatransferArchives/sameNameProject2/sameNameProject"));
		file = new File(url.getFile());

		SmartImportWizard wizard = new SmartImportWizard();
		wizard.setInitialImportSource(file);
		this.dialog = new WizardDialog(getWorkbench().getActiveWorkbenchWindow().getShell(), wizard);
		dialog.setBlockOnOpen(false);
		dialog.open();
		processEvents();
		processEventsUntil(() -> !dialog.getErrorMessage().isEmpty(), -1);
		SmartImportRootWizardPage page = (SmartImportRootWizardPage) dialog.getCurrentPage();
		CheckboxTreeViewer treeViewer = getTreeViewer((Composite) page.getControl());
		assertNotNull(treeViewer);
		assertEquals(1, treeViewer.getTree().getItemCount());
		assertEquals(0, treeViewer.getCheckedElements().length);
		assertEquals("Project with same name already imported", treeViewer.getTree().getItems()[0].getText(1));
	}

	private CheckboxTreeViewer getTreeViewer(Composite parent) {
		for (Control control : parent.getChildren()) {
			if (control instanceof FilteredTree fTree) {
				return (CheckboxTreeViewer) fTree.getViewer();
			} else if (control instanceof Composite comp) {
				CheckboxTreeViewer res = getTreeViewer(comp);
				if (res != null) {
					return res;
				}
			}
		}
		return null;
	}

	@Test
	public void testConfigurationIgnoreNestedProjects()
			throws IOException, OperationCanceledException, InterruptedException {
		URL url = FileLocator
				.toFileURL(getClass().getResource("/data/org.eclipse.datatransferArchives/projectSingleModule"));
		File file = new File(url.getFile());
		runSmartImport(file);

		// Check expected projects are there
		IProject[] projects = ResourcesPlugin.getWorkspace().getRoot().getProjects();
		assertEquals(2, projects.length);

		IProject rootProject = ResourcesPlugin.getWorkspace().getRoot().getProject("projectSingleModule");
		assertTrue(rootProject.exists(), "Missing root project");
		assertFalse(ImportMeProjectConfigurator.configuredProjects.contains(rootProject),
				"Root project shouldn't have been configured");

		assertEquals(1, ImportMeProjectConfigurator.configuredProjects.size(), "Should have one project configured");
		Set<IProject> modules = new HashSet<>(Arrays.asList(projects));
		modules.remove(rootProject);
		assertEquals(modules.size(), ImportMeProjectConfigurator.configuredProjects.size());
		assertTrue(ImportMeProjectConfigurator.configuredProjects.containsAll(modules),
				"All modules should be configured");
	}

	@Test
	public void testConfigurationCloseImportedProjects() throws Exception {
		String location = ImportTestUtils.copyDataLocation("ImportExistingProjectsWizardTestRebuildProject");
		File file = new File(location);
		SmartImportWizard wizard = new SmartImportWizard();
		wizard.setInitialImportSource(file);
		proceedSmartImportWizard(wizard, page -> page.setCloseProjectsAfterImport(true));

		// Check expected projects are there
		IProject[] projects = ResourcesPlugin.getWorkspace().getRoot().getProjects();

		try {
			assertEquals(2, projects.length);

			IProject rootProject = ResourcesPlugin.getWorkspace().getRoot()
					.getProject("ImportExistingProjectsWizardTestRebuildProject");
			assertTrue(rootProject.exists(), "Missing test project");
			assertFalse(rootProject.isOpen(), "Test project should be closed after import");
		} finally {
			ImportTestUtils.deleteWorkspaceProjects(projects);
		}
	}

	@Test
	public void testConfigurationFullBuildAfterImportedProjects() throws Exception {
		String location = ImportTestUtils.copyDataLocation("ImportExistingProjectsWizardTestRebuildProject");
		File file = new File(location);
		SmartImportWizard wizard = new SmartImportWizard();
		wizard.setInitialImportSource(file);

		ImportTestUtils.TestBuilder.resetCallCount();
		proceedSmartImportWizard(wizard, page -> {
			page.setCloseProjectsAfterImport(false);
		});
		ImportTestUtils.waitForBuild();

		// Check expected projects are there
		IProject[] projects = ResourcesPlugin.getWorkspace().getRoot().getProjects();
		try {
			assertEquals(2, projects.length);

			IProject rootProject = ResourcesPlugin.getWorkspace().getRoot()
					.getProject("ImportExistingProjectsWizardTestRebuildProject");

			assertTrue(rootProject.exists(), "Missing test project");
			ImportTestUtils.TestBuilder.assertFullBuildWasDone();
		} finally {
			ImportTestUtils.deleteWorkspaceProjects(projects);
		}
	}

	@Test
	public void testCancelWizardCancelsJob() {
		// Use the (probably) largest root as import source so that the importer is
		// running long enough that we can cancel it.
		// First version of this test used File.listRoots()[0] but while usually sorted
		// it is not guaranteed. Additional the first root might not what you expect.
		// The Windows test machine returns A:\ as first root which is not suitable for
		// this test.
		File importRoot = new File(Util.isWindows() ? "C:\\" : "/");
		if (!importRoot.isDirectory()) {
			importRoot = File.listRoots()[0];
		}
		ILog.of(SmartImportTests.class).info("Testing job cancel with root: " + importRoot.getAbsolutePath());

		SmartImportWizard wizard = new SmartImportWizard();
		wizard.setInitialImportSource(importRoot);
		this.dialog = new WizardDialog(getWorkbench().getActiveWorkbenchWindow().getShell(), wizard);
		dialog.setBlockOnOpen(false);
		dialog.open();
		SmartImportRootWizardPage page = (SmartImportRootWizardPage) dialog.getCurrentPage();
		ProgressMonitorPart wizardProgressMonitor = page.getWizardProgressMonitor();
		assertNotNull(wizardProgressMonitor, "Wizard should have a progress monitor");
		ToolItem stopButton = getStopButton(wizardProgressMonitor);
		processEventsUntil(() -> stopButton.isEnabled(), 10000);
		assertTrue(wizardProgressMonitor.isVisible(), "Wizard should show progress monitor");
		assertTrue(stopButton.isEnabled(), "Stop button should be enabled");
		Event clickButtonEvent = new Event();
		clickButtonEvent.widget = stopButton;
		clickButtonEvent.item = stopButton;
		clickButtonEvent.type = SWT.Selection;
		clickButtonEvent.doit = true;
		clickButtonEvent.stateMask = SWT.BUTTON1;
		stopButton.notifyListeners(SWT.Selection, clickButtonEvent);
		processEventsUntil(() -> !wizardProgressMonitor.isVisible(), 10000);
		assertFalse(wizardProgressMonitor.isVisible(), "Progress monitor should be hidden within 10 seconds");
	}

	private static ToolItem getStopButton(ProgressMonitorPart part) {
		for (Control control : part.getChildren()) {
			if (control instanceof ToolBar toolbar) {
				for (ToolItem item : toolbar.getItems()) {
					if (item.getToolTipText().equals(JFaceResources.getString("ProgressMonitorPart.cancelToolTip"))) { //$NON-NLS-1$ ))
						return item;
					}
				}
			}
		}
		return null;
	}

	@Test
	public void testInitialWorkingSets() throws Exception {
		IWorkingSetManager workingSetManager = getWorkbench().getWorkingSetManager();
		IWorkingSet workingSet = workingSetManager.createWorkingSet("testWorkingSet", new IAdaptable[0]);
		workingSet.setId("org.eclipse.ui.resourceWorkingSetPage");
		workingSetManager.addWorkingSet(workingSet);
		File directoryToImport = Files
				.createTempDirectory(getClass().getSimpleName() + "_" + System.currentTimeMillis()).toFile();
		try {
			SmartImportWizard wizard = new SmartImportWizard();
			wizard.setInitialImportSource(directoryToImport);
			wizard.setInitialWorkingSets(Collections.singleton(workingSet));
			proceedSmartImportWizard(wizard);
			assertEquals(1, workingSet.getElements().length, "Projects were not added to working set");
		} finally {
			for (File child : directoryToImport.listFiles()) {
				child.delete();
			}
			directoryToImport.delete();
			workingSetManager.removeWorkingSet(workingSet);
		}
	}

	@Test
	public void testChangedWorkingSets() throws Exception {
		IWorkingSetManager workingSetManager = getWorkbench().getWorkingSetManager();
		IWorkingSet workingSet = workingSetManager.createWorkingSet("testWorkingSet", new IAdaptable[0]);
		workingSet.setId("org.eclipse.ui.resourceWorkingSetPage");
		workingSetManager.addWorkingSet(workingSet);
		IWorkingSet workingSet2 = workingSetManager.createWorkingSet("testWorkingSet2", new IAdaptable[0]);
		workingSet2.setId("org.eclipse.ui.resourceWorkingSetPage");
		workingSetManager.addWorkingSet(workingSet2);
		WorkbenchPlugin.getDefault().getDialogSettings().put("workingset_selection_history",
				new String[] { workingSet.getName(), workingSet2.getName() });
		File directoryToImport = Files
				.createTempDirectory(getClass().getSimpleName() + "_" + System.currentTimeMillis()).toFile();
		try {
			SmartImportWizard wizard = new SmartImportWizard();
			wizard.setInitialImportSource(directoryToImport);
			wizard.setInitialWorkingSets(Collections.singleton(workingSet));
			this.dialog = new WizardDialog(getWorkbench().getActiveWorkbenchWindow().getShell(), wizard);
			dialog.setBlockOnOpen(false);
			dialog.open();
			processEvents();
			final Button okButton = getFinishButton(dialog.buttonBar);
			assertNotNull(okButton);
			processEventsUntil(() -> okButton.isEnabled(), -1);
			SmartImportRootWizardPage page = (SmartImportRootWizardPage) dialog.getCurrentPage();
			Combo combo = getComboWithSelection(workingSet.getName(), (Composite) page.getControl());
			combo.select(1);
			Event e = new Event();
			e.widget = combo;
			e.display = combo.getDisplay();
			e.type = SWT.Selection;
			e.text = workingSet2.getName();
			e.index = 1;
			combo.notifyListeners(SWT.Selection, e);
			processEvents();
			processEventsUntil(() -> okButton.isEnabled(), -1);
			finishWizard(wizard);
			assertEquals(Collections.singleton(workingSet2), page.getSelectedWorkingSets(),
					"WorkingSet2 should be selected");
			assertEquals(1, workingSet2.getElements().length, "Projects were not added to working set");
		} finally {
			for (File child : directoryToImport.listFiles()) {
				child.delete();
			}
			directoryToImport.delete();
			workingSetManager.removeWorkingSet(workingSet);
			workingSetManager.removeWorkingSet(workingSet2);
		}
	}

	private void finishWizard(SmartImportWizard wizard) throws InterruptedException {
		wizard.performFinish();
		wizard.getCurrentImportJob().join();
	}

	/**
	 * Bug 559600 - [SmartImport] Label provider throws exception if results contain
	 * filesystem root
	 */
	@Test
	public void testBug559600() throws Exception {
		AtomicInteger errors = new AtomicInteger();
		ILogListener errorListener = (status, _) -> {
			if (status.getSeverity() == IStatus.ERROR) {
				errors.incrementAndGet();
			}
		};

		CharArrayWriter existingDialogSettings = new CharArrayWriter();
		SmartImportWizard wizard = new SmartImportWizard();
		try {
			Platform.addLogListener(errorListener);
			wizard.getDialogSettings().save(existingDialogSettings);
			wizard.setInitialImportSource(File.listRoots()[0]);
			wizard.getDialogSettings().put("SmartImportRootWizardPage.STORE_HIDE_ALREADY_OPEN", true);
			wizard.getDialogSettings().put("SmartImportRootWizardPage.STORE_NESTED_PROJECTS", false);
			this.dialog = new WizardDialog(getWorkbench().getActiveWorkbenchWindow().getShell(), wizard);
			dialog.setBlockOnOpen(false);
			dialog.open();
			SmartImportRootWizardPage page = (SmartImportRootWizardPage) dialog.getCurrentPage();
			ProgressMonitorPart wizardProgressMonitor = page.getWizardProgressMonitor();
			processEventsUntil(() -> !wizardProgressMonitor.isVisible(), 10000);
			assertEquals(0, errors.get(), "Label provider (or something else) produced error");
			assertFalse(wizardProgressMonitor.isVisible(), "Searching projects should be done within 10 seconds");
		} finally {
			dialog.close();
			Platform.removeLogListener(errorListener);
			wizard.getDialogSettings().load(new CharArrayReader(existingDialogSettings.toCharArray()));
		}
	}

	private static Combo getComboWithSelection(String selection, Composite parent) {
		for (Control control : parent.getChildren()) {
			if (control instanceof Combo combo && combo.getText().equals(selection)) {
				return combo;
			} else if (control instanceof Composite comp) {
				Combo res = getComboWithSelection(selection, comp);
				if (res != null) {
					return res;
				}
			}
		}
		return null;
	}

	@Test
	public void testSmartImportSkipsDotFolders() throws Exception {
		// Create a temp directory with a project inside a .git folder
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportSkipDotTest");
		try {
			// Create a normal project with ImportMe marker file
			File normalProject = new File(tempDir.toFile(), "normalProject");
			normalProject.mkdirs();
			new File(normalProject, "importme").createNewFile();

			// Create a project inside a .git folder (should be skipped)
			File dotGitFolder = new File(tempDir.toFile(), ".git");
			File hiddenProject = new File(dotGitFolder, "hiddenProject");
			hiddenProject.mkdirs();
			new File(hiddenProject, "importme").createNewFile();

			SmartImportWizard wizard = new SmartImportWizard();
			wizard.setInitialImportSource(tempDir.toFile());
			proceedSmartImportWizard(wizard);

			IProject[] projects = ResourcesPlugin.getWorkspace().getRoot().getProjects();
			for (IProject project : projects) {
				assertFalse(project.getLocation().toFile().getAbsolutePath().contains(".git"),
						"Project inside .git folder should not be imported");
			}
		} finally {
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}

	/** Records the directories the proposal scan reports as sub tasks. */
	private static final class DirectoryRecordingMonitor extends NullProgressMonitor {
		final List<String> scanned = new CopyOnWriteArrayList<>();

		@Override
		public void subTask(String name) {
			scanned.add(name);
		}
	}

	@Test
	public void testSmartImportJobSkipsDotFoldersInProposals() throws Exception {
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportProposalTest");
		try {
			// Create a normal Eclipse project
			File normalProject = new File(tempDir.toFile(), "normalProject");
			normalProject.mkdirs();
			Files.writeString(new File(normalProject, ".project").toPath(),
					"<?xml version=\"1.0\" encoding=\"UTF-8\"?><projectDescription><name>normalProject</name></projectDescription>");

			// Create an Eclipse project inside a .git folder
			File dotGitFolder = new File(tempDir.toFile(), ".git");
			File hiddenProject = new File(dotGitFolder, "modules/hiddenProject");
			hiddenProject.mkdirs();
			Files.writeString(new File(hiddenProject, ".project").toPath(),
					"<?xml version=\"1.0\" encoding=\"UTF-8\"?><projectDescription><name>hiddenProject</name></projectDescription>");

			// Default skipDotFolders=true: .git projects should be filtered out
			SmartImportJob jobSkip = new SmartImportJob(tempDir.toFile(), Collections.emptySet(), true, true);
			DirectoryRecordingMonitor monitor = new DirectoryRecordingMonitor();
			Map<File, ?> proposalsSkip = jobSkip.getImportProposals(monitor);
			for (File proposed : proposalsSkip.keySet()) {
				assertFalse(proposed.getAbsolutePath().contains(".git"),
						"Proposal inside .git folder should be filtered out by default");
			}
			assertTrue(monitor.scanned.stream().anyMatch(task -> task.contains("normalProject")),
					"Normal project should have been scanned");
			assertFalse(monitor.scanned.stream().anyMatch(task -> task.contains(".git")),
					"Dot folder should not be scanned at all");
		} finally {
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}

	@Test
	public void testAutoBuildingRestoredAfterFailedImport() throws Exception {
		assertTrue(ResourcesPlugin.getWorkspace().isAutoBuilding(), "Test expects auto-building to be enabled");
		// a regular file as import root makes the project creation fail
		java.nio.file.Path notADirectory = Files.createTempFile("smartImportFailure", ".txt");
		try {
			SmartImportJob job = new SmartImportJob(notADirectory.toFile(), Collections.emptySet(), true, true);
			IStatus status = job.run(new NullProgressMonitor());
			assertEquals(IStatus.ERROR, status.getSeverity(), "Import was expected to fail");
			assertTrue(ResourcesPlugin.getWorkspace().isAutoBuilding(),
					"Auto-building must be restored after a failed import");
		} finally {
			Files.deleteIfExists(notADirectory);
		}
	}

	/**
	 * Without working sets the import must not touch the working set manager,
	 * otherwise the job requires a running workbench for nothing.
	 */
	@Test
	public void testImportWithoutWorkingSetsLeavesWorkingSetManagerUntouched() throws Exception {
		IWorkingSetManager workingSetManager = getWorkbench().getWorkingSetManager();
		IWorkingSet workingSet = workingSetManager.createWorkingSet("testWorkingSet", new IAdaptable[0]);
		workingSet.setId("org.eclipse.ui.resourceWorkingSetPage");
		workingSetManager.addWorkingSet(workingSet);
		AtomicInteger workingSetEvents = new AtomicInteger();
		IPropertyChangeListener workingSetListener = _ -> workingSetEvents.incrementAndGet();
		workingSetManager.addPropertyChangeListener(workingSetListener);
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportNoWorkingSets");
		try {
			SmartImportJob job = new SmartImportJob(tempDir.toFile(), Collections.emptySet(), false, false);
			// null and empty both mean "no working set involved"
			job.setWorkingSets(null);
			IStatus status = job.run(new NullProgressMonitor());

			assertEquals(IStatus.OK, status.getSeverity(), "Import should have succeeded");
			IProject project = ResourcesPlugin.getWorkspace().getRoot().getProject(tempDir.toFile().getName());
			assertTrue(project.exists(), "Project should have been imported");
			assertEquals(0, workingSetEvents.get(), "Working set manager must not be modified without working sets");
			assertEquals(0, workingSet.getElements().length, "Project must not be added to any working set");
		} finally {
			workingSetManager.removePropertyChangeListener(workingSetListener);
			workingSetManager.removeWorkingSet(workingSet);
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}

	/**
	 * Creates a directory containing an 'importme' marker file.
	 */
	private static File createImportableDirectory(File parent, String path) throws IOException {
		File directory = new File(parent, path);
		assertTrue(directory.mkdirs(), "Could not create " + directory);
		new File(directory, "importme").createNewFile();
		return directory;
	}

	/**
	 * Layout used by the build output detection tests:
	 *
	 * <pre>
	 * maven/pom.xml, maven/importme, maven/target/generated/importme
	 * pomless/importme, pomless/target/nested/importme
	 * </pre>
	 */
	private static void createBuildOutputLayout(File root) throws IOException {
		File mavenProject = createImportableDirectory(root, "maven");
		new File(mavenProject, "pom.xml").createNewFile();
		createImportableDirectory(mavenProject, "target/generated");

		// a Tycho pomless bundle has no pom.xml but still gets a target folder
		File pomlessProject = createImportableDirectory(root, "pomless");
		createImportableDirectory(pomlessProject, "target/nested");
	}

	@Test
	public void testSmartImportJobSkipsBuildOutputFolders() throws Exception {
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportBuildOutputTest");
		try {
			createBuildOutputLayout(tempDir.toFile());

			SmartImportJob job = new SmartImportJob(tempDir.toFile(), Collections.emptySet(), true, true);
			DirectoryRecordingMonitor monitor = new DirectoryRecordingMonitor();
			Set<File> proposals = job.getImportProposals(monitor).keySet();

			assertTrue(monitor.scanned.stream().anyMatch(task -> task.contains("pomless")),
					"Project folders should have been scanned");
			assertFalse(monitor.scanned.stream().anyMatch(task -> task.contains("target")),
					"Build output folders should not be scanned at all");
			assertTrue(proposals.containsAll(Arrays.asList(new File(tempDir.toFile(), "maven"),
							new File(tempDir.toFile(), "pomless"))),
					"The projects themselves must still be proposed");
			assertFalse(proposals.contains(new File(tempDir.toFile(), "maven/target/generated")),
					"Content of 'target' must not be proposed");
			assertFalse(proposals.contains(new File(tempDir.toFile(), "pomless/target/nested")),
					"Content of 'target' must not be proposed even without a sibling pom.xml");
		} finally {
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}

	@Test
	public void testSmartImportJobSkippedFolderPatternsAreConfigurable() throws Exception {
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportBuildOutputTest");
		try {
			createBuildOutputLayout(tempDir.toFile());

			SmartImportJob job = new SmartImportJob(tempDir.toFile(), Collections.emptySet(), true, true);
			job.setSkippedFolderPatterns(List.of("gen*"));
			Set<File> proposals = job.getImportProposals(new NullProgressMonitor()).keySet();

			assertTrue(proposals.contains(new File(tempDir.toFile(), "pomless/target/nested")),
					"'target' must be searched again once removed from the patterns");
			assertFalse(proposals.contains(new File(tempDir.toFile(), "maven/target/generated")),
					"Wildcards must be supported");
		} finally {
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}

	@Test
	public void testSmartImportJobWithoutSkippedFolderPatternsSearchesEverywhere() throws Exception {
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportBuildOutputTest");
		try {
			createBuildOutputLayout(tempDir.toFile());

			SmartImportJob job = new SmartImportJob(tempDir.toFile(), Collections.emptySet(), true, true);
			job.setSkippedFolderPatterns(List.of());
			Set<File> proposals = job.getImportProposals(new NullProgressMonitor()).keySet();

			assertTrue(proposals.containsAll(Arrays.asList(new File(tempDir.toFile(), "maven/target/generated"),
							new File(tempDir.toFile(), "pomless/target/nested"))),
					"An empty list must disable the filter");
		} finally {
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}

	@Test
	public void testSmartImportJobSearchesRootBelowBuildOutputFolder() throws Exception {
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportBuildOutputTest");
		try {
			File root = new File(tempDir.toFile(), "build/checkout");
			createBuildOutputLayout(root);

			SmartImportJob job = new SmartImportJob(root, Collections.emptySet(), true, true);
			Set<File> proposals = job.getImportProposals(new NullProgressMonitor()).keySet();

			assertTrue(proposals.contains(new File(root, "maven")),
					"Only folders below the import root may be filtered");
		} finally {
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}

	@Test
	public void testSmartImportSkipsBuildOutputFoldersDuringCrawl() throws Exception {
		java.nio.file.Path tempDir = Files.createTempDirectory("smartImportBuildOutputTest");
		try {
			createBuildOutputLayout(tempDir.toFile());

			SmartImportWizard wizard = new SmartImportWizard();
			wizard.setInitialImportSource(tempDir.toFile());
			proceedSmartImportWizard(wizard);

			Set<String> importedNames = new HashSet<>();
			for (IProject project : ResourcesPlugin.getWorkspace().getRoot().getProjects()) {
				importedNames.add(project.getName());
				assertFalse(project.getLocation().toFile().getAbsolutePath()
								.contains(File.separator + "target" + File.separator),
					"No project below a 'target' folder may be imported");
			}
			assertTrue(importedNames.containsAll(Arrays.asList("maven", "pomless")),
					"The projects themselves must be imported: " + importedNames);
		} finally {
			org.eclipse.core.tests.harness.FileSystemHelper.clear(tempDir.toFile());
		}
	}
}
