/*******************************************************************************
 * Copyright (c) 2000, 2006 IBM Corporation and others.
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
package org.eclipse.ui.tests.navigator;

import static org.eclipse.ui.tests.harness.util.UITestUtil.openTestWindow;

import java.io.ByteArrayInputStream;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IWorkspace;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.ui.IPageLayout;
import org.eclipse.ui.IViewPart;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PartInitException;
import org.eclipse.ui.tests.harness.util.CloseTestWindowsRule;
import org.eclipse.ui.tests.harness.util.FileUtil;
import org.junit.Rule;
import org.junit.rules.RuleChain;
import org.junit.rules.TestRule;
import org.junit.runners.model.Statement;

/**
 * The AbstractNavigatorTest is the abstract superclass
 * of tests that use a populated Resource Navigator.
 */
public abstract class AbstractNavigatorTest {

	private static final AtomicInteger PROJECT_COUNTER = new AtomicInteger();

	public final CloseTestWindowsRule closeTestWindowsRule = new CloseTestWindowsRule();

	private final TestRule cleanupWorkspaceRule = (base, description) -> new Statement() {
		@Override
		public void evaluate() throws Throwable {
			Throwable testFailure = null;
			try {
				base.evaluate();
			} catch (Throwable t) {
				testFailure = t;
				throw t;
			} finally {
				try {
					cleanupWorkspace();
				} catch (Throwable cleanupFailure) {
					if (testFailure != null) {
						testFailure.addSuppressed(cleanupFailure);
					} else {
						throw cleanupFailure;
					}
				}
			}
		}
	};

	@Rule
	public final TestRule rules = RuleChain.outerRule(cleanupWorkspaceRule).around(closeTestWindowsRule);

	protected IProject testProject;

	protected IFolder testFolder;

	protected IFile testFile;

	protected IViewPart navigator;

	protected final void createTestProject() throws CoreException {
		if (testProject == null) {
			IWorkspace workspace = ResourcesPlugin.getWorkspace();
			String projectName = "TestProject_" + getClass().getSimpleName() + "_" + PROJECT_COUNTER.incrementAndGet();
			testProject = workspace.getRoot().getProject(projectName);
			if (testProject.exists()) {
				FileUtil.delete(testProject);
			}
			testProject.create(null);
			testProject.open(null);
		}
	}

	protected final void createTestFolder() throws CoreException {
		if (testFolder == null) {
			createTestProject();
			testFolder = testProject.getFolder("TestFolder");
			testFolder.create(false, false, null);
		}
	}

	protected final void createTestFile() throws CoreException {
		if (testFile == null) {
			createTestFolder();
			testFile = testFolder.getFile("Foo.txt");
			testFile.create(
					new ByteArrayInputStream("Some content.".getBytes()),
					false, null);
		}
	}

	/** Shows the Navigator in a new test window. */
	protected void showNav() throws PartInitException {
		IWorkbenchWindow window = openTestWindow();
		navigator = window.getActivePage().showView(IPageLayout.ID_PROJECT_EXPLORER);
	}

	public final void cleanupWorkspace() throws Exception {
		if (testProject != null) {
			try {
				if (testProject.exists()) {
					FileUtil.delete(testProject);
				}
			} finally {
				testProject = null;
				testFolder = null;
				testFile = null;
			}
		}
		navigator = null;
	}

}
