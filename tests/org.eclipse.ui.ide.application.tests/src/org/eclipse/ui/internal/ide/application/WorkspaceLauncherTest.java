/*******************************************************************************
 * Copyright (c) 2026 Eclipse Foundation and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Eclipse Foundation - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.internal.ide.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.eclipse.core.runtime.ILogListener;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.swt.SWTError;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.ide.IWorkspaceLauncher;
import org.eclipse.ui.internal.ide.ChooseWorkspaceData;
import org.eclipse.ui.internal.ide.WorkspaceLauncherRegistry;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WorkspaceLauncherTest {

	private String previousSystemProperty;
	private String previousPreference;

	@BeforeEach
	void saveState() {
		previousSystemProperty = System.getProperty(WorkspaceLauncherRegistry.SYSTEM_PROPERTY);
		previousPreference = WorkspaceLauncherRegistry.getPreferenceLauncherId();
		System.clearProperty(WorkspaceLauncherRegistry.SYSTEM_PROPERTY);
		WorkspaceLauncherRegistry.setPreferenceLauncherId(null);
	}

	@AfterEach
	void restoreState() throws Exception {
		if (previousSystemProperty != null) {
			System.setProperty(WorkspaceLauncherRegistry.SYSTEM_PROPERTY, previousSystemProperty);
		} else {
			System.clearProperty(WorkspaceLauncherRegistry.SYSTEM_PROPERTY);
		}
		WorkspaceLauncherRegistry.setPreferenceLauncherId(previousPreference);
		IEclipsePreferences node = WorkspaceLauncherRegistry.getPreferences();
		// an empty node holds nothing worth keeping, so drop it from the user's home directory
		if (node.keys().length == 0 && node.childrenNames().length == 0) {
			IEclipsePreferences parent = (IEclipsePreferences) node.parent();
			node.removeNode();
			parent.flush();
		}
	}

	@Test
	void resolutionOrder() {
		assertNull(WorkspaceLauncherRegistry.resolveLauncherId(null, null, null));
		assertNull(WorkspaceLauncherRegistry.resolveLauncherId(" ", "", null));
		assertEquals("com.example.product",
				WorkspaceLauncherRegistry.resolveLauncherId(null, null, "com.example.product"));
		assertEquals("com.example.pref",
				WorkspaceLauncherRegistry.resolveLauncherId(null, "com.example.pref", "com.example.product"));
		assertEquals("com.example.cli",
				WorkspaceLauncherRegistry.resolveLauncherId("com.example.cli", "com.example.pref", "com.example.product"));
	}

	@Test
	void preferenceOverridesProductProperty() {
		WorkspaceLauncherRegistry.setPreferenceLauncherId("com.example.pref");
		assertEquals("com.example.pref", WorkspaceLauncherRegistry.getPreferenceLauncherId());
		assertEquals("com.example.pref", WorkspaceLauncherRegistry.selectLauncherId(null,
				WorkspaceLauncherRegistry.getPreferenceLauncherId(), "com.example.product", id -> true));
		assertEquals(WorkspaceLauncherRegistry.CLASSIC_ID, WorkspaceLauncherRegistry.selectLauncherId(null,
				WorkspaceLauncherRegistry.CLASSIC_ID, "com.example.product", id -> false));
	}

	@Test
	void missingPreferredLauncherFallsBackToProductProperty() throws Exception {
		assertEquals("com.example.product", WorkspaceLauncherRegistry.selectLauncherId(null,
				"com.example.other", "com.example.product", id -> false));
		assertNull(WorkspaceLauncherRegistry.selectLauncherId(null, "com.example.other", null, id -> false));
		assertEquals("com.example.cli", WorkspaceLauncherRegistry.selectLauncherId("com.example.cli",
				"com.example.pref", "com.example.product", id -> false));

		WorkspaceLauncherRegistry.setPreferenceLauncherId("com.example.nonexistent");
		assertEquals(WorkspaceLauncherRegistry.resolveLauncherId(WorkspaceLauncherRegistry.getProductLauncherId()),
				WorkspaceLauncherRegistry.getConfiguredLauncherId());
		List<IStatus> logged = new ArrayList<>();
		ILogListener listener = (status, plugin) -> logged.add(status);
		Platform.addLogListener(listener);
		try {
			assertNull(WorkspaceLauncherRegistry.createConfiguredLauncher());
		} finally {
			Platform.removeLogListener(listener);
		}
		assertTrue(logged.isEmpty(), () -> logged.toString());
	}

	@Test
	void systemPropertyOverridesPreference() {
		WorkspaceLauncherRegistry.setPreferenceLauncherId("com.example.pref");
		System.setProperty(WorkspaceLauncherRegistry.SYSTEM_PROPERTY, "com.example.cli");
		assertTrue(WorkspaceLauncherRegistry.isOverriddenBySystemProperty());
		assertEquals("com.example.cli", WorkspaceLauncherRegistry.getConfiguredLauncherId());
	}

	@Test
	void classicIdSelectsClassicDialog() throws Exception {
		WorkspaceLauncherRegistry.setPreferenceLauncherId(WorkspaceLauncherRegistry.CLASSIC_ID);
		assertNull(WorkspaceLauncherRegistry.createConfiguredLauncher());
	}

	@Test
	void unknownLauncherIdFallsBackToClassic() throws Exception {
		System.setProperty(WorkspaceLauncherRegistry.SYSTEM_PROPERTY, "com.example.nonexistent");
		assertNull(WorkspaceLauncherRegistry.createConfiguredLauncher());

		AtomicBoolean classicOpened = new AtomicBoolean();
		new TestIDEApplication(classicOpened).promptForWorkspace(null, new ChooseWorkspaceData("/tmp/default-ws"),
				false, WorkspaceLauncherRegistry::createConfiguredLauncher);
		assertTrue(classicOpened.get());
	}

	@Test
	void customLauncherSelectsWorkspace() {
		AtomicBoolean classicOpened = new AtomicBoolean();
		ChooseWorkspaceData data = new ChooseWorkspaceData("/tmp/default-ws");

		new TestIDEApplication(classicOpened).promptForWorkspace(null, data, false, () -> (shell, launchData, force) -> {
			launchData.workspaceSelected("/tmp/custom-ws");
			return true;
		});

		assertEquals("/tmp/custom-ws", data.getSelection());
		assertFalse(classicOpened.get());
	}

	@Test
	void customLauncherCancelClearsSelection() {
		AtomicBoolean classicOpened = new AtomicBoolean();
		ChooseWorkspaceData data = new ChooseWorkspaceData("/tmp/default-ws");

		new TestIDEApplication(classicOpened).promptForWorkspace(null, data, true, () -> (shell, launchData, force) -> {
			launchData.workspaceSelected("/tmp/stale");
			return false;
		});

		assertNull(data.getSelection());
		assertFalse(classicOpened.get());
	}

	@Test
	void failingLauncherFallsBackToClassic() {
		IWorkspaceLauncher throwing = (shell, launchData, force) -> {
			throw new IllegalStateException("boom");
		};
		IWorkspaceLauncher swtError = (shell, launchData, force) -> {
			throw new SWTError("no browser");
		};
		for (IWorkspaceLauncher launcher : new IWorkspaceLauncher[] { throwing, swtError }) {
			AtomicBoolean classicOpened = new AtomicBoolean();
			new TestIDEApplication(classicOpened).promptForWorkspace(null, new ChooseWorkspaceData("/tmp/default-ws"),
					false, () -> launcher);
			assertTrue(classicOpened.get());
		}
	}

	@Test
	void launcherCreationFailureFallsBackToClassic() {
		AtomicBoolean classicOpened = new AtomicBoolean();
		new TestIDEApplication(classicOpened).promptForWorkspace(null, new ChooseWorkspaceData("/tmp/default-ws"),
				false, () -> {
					throw new NoClassDefFoundError("missing");
				});
		assertTrue(classicOpened.get());
	}

	private static final class TestIDEApplication extends IDEApplication {
		private final AtomicBoolean classicOpened;

		TestIDEApplication(AtomicBoolean classicOpened) {
			this.classicOpened = classicOpened;
		}

		@Override
		void openClassicChooseWorkspaceDialog(Shell shell, ChooseWorkspaceData launchData, boolean force) {
			classicOpened.set(true);
		}
	}
}
