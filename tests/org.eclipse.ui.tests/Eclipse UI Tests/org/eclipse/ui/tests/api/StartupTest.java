/*******************************************************************************
 * Copyright (c) 2003, 2006 IBM Corporation and others.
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
package org.eclipse.ui.tests.api;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.tests.TestPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class StartupTest {

	@Test
	public void testStartup() {
		assertTrue(StartupClass.getEarlyStartupCalled(), "Startup - explicit");
		assertTrue(TestPlugin.getEarlyStartupCalled(), "Startup - implicit");
		assertTrue(StartupClass.getEarlyStartupCompleted(), "Startup - completed before tests");
	}

	@BeforeEach
	public void doSetUp() {
		PlatformUI.getWorkbench();
	}

	@AfterEach
	public void doTearDown() throws Exception {
		// NOTE:  tearDown will run after each test.  Therefore, we
		// only want one test in this suite (or the values set when
		// this plugin started up will be lost).
		StartupClass.reset();
		TestPlugin.clearEarlyStartup();
	}
}
