/*******************************************************************************
 * Copyright (c) 2004, 2009 IBM Corporation and others.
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
package org.eclipse.ui.tests.rcp.performance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.swt.widgets.Display;
import org.eclipse.test.performance.Dimension;
import org.eclipse.test.performance.Performance;
import org.eclipse.test.performance.PerformanceMeter;
import org.eclipse.test.performance.PerformanceTestCaseJunit5;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.application.WorkbenchAdvisor;
import org.eclipse.ui.tests.rcp.util.OpenWorkbenchIntervalMonitor;
import org.eclipse.ui.tests.rcp.util.RestoreWorkbenchIntervalMonitor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

/**
 * @since 3.1
 */
class EmptyWorkbenchPerfTest extends PerformanceTestCaseJunit5 {

	private static final int REPEAT_COUNT = 25;

	@Test
	void testOpen(TestInfo testInfo) {
		Display display = PlatformUI.createDisplay();
		Performance perf = Performance.getDefault();
		String baseScenarioId = perf.getDefaultScenarioId(getClass(), testInfo.getDisplayName());
		PerformanceMeter startupMeter = perf.createPerformanceMeter( baseScenarioId + " [open]");
		PerformanceMeter shutdownMeter = perf.createPerformanceMeter( baseScenarioId + " [close]");

		tagAsSummary("Open RCP App", Dimension.CPU_TIME);
		for (int i = 0; i < REPEAT_COUNT; ++i ) {
			startupMeter.start();
			int code = PlatformUI.createAndRunWorkbench(display,
					new OpenWorkbenchIntervalMonitor(startupMeter, shutdownMeter));
			shutdownMeter.stop();
			assertEquals(PlatformUI.RETURN_OK, code);
		}

		display.dispose();
		assertTrue(display.isDisposed());
		startupMeter.commit();
		perf.assertPerformance(startupMeter);

		// The shutdown timer is currently < 50ms on all test machine. Due to the granularity of timers
		// and inherent Java variability, values below 100ms usually can not be interpreted.
		// Rather, check for the absolute value to be below threshold of 120ms.
		// If the test goes above it, it probably needs to be investigated.
		perf.assertPerformanceInAbsoluteBand(shutdownMeter, Dimension.CPU_TIME, 0, 120);

		startupMeter.dispose();
		shutdownMeter.dispose();
	}

	@Test
	public void testRestore(TestInfo testInfo) {
		Display display = PlatformUI.createDisplay();
		Performance perf = Performance.getDefault();
		String baseScenarioId = perf.getDefaultScenarioId(getClass(), testInfo.getDisplayName());
		PerformanceMeter startupMeter = perf.createPerformanceMeter( baseScenarioId + " [open]");
		PerformanceMeter shutdownMeter = perf.createPerformanceMeter( baseScenarioId + " [close]");

		// create an advisor that will just start the workbench long enough to create
		// something to be restored later
		PerformanceMeter startupMeter0 = perf.createPerformanceMeter( baseScenarioId + " [0][open]");
		PerformanceMeter shutdownMeter0 = perf.createPerformanceMeter( baseScenarioId + " [0][close]");
		WorkbenchAdvisor wa = new RestoreWorkbenchIntervalMonitor(startupMeter0, shutdownMeter0, true);
		int code = PlatformUI.createAndRunWorkbench(display, wa);
		assertEquals(PlatformUI.RETURN_RESTART, code);
		assertFalse(display.isDisposed());
		startupMeter0.dispose();
		shutdownMeter0.dispose();

		tagAsSummary("Restore RCP App", Dimension.CPU_TIME);

		// the rest is a bunch of code to restore the workbench and monitor performance
		// while doing so
		for (int i = 0; i < REPEAT_COUNT; ++i ) {
			startupMeter.start();
			code = PlatformUI.createAndRunWorkbench(display,
					new RestoreWorkbenchIntervalMonitor(startupMeter, shutdownMeter, false));
			shutdownMeter.stop();
			assertEquals(PlatformUI.RETURN_OK, code);
		}

		display.dispose();
		assertTrue(display.isDisposed());

		startupMeter.commit();
		perf.assertPerformance(startupMeter);

		// The shutdown timer is currently < 50ms on all test machine. Due to the granularity of timers
		// and inherit Java variability, values below 100ms usually can not be interpreted.
		// Rather, check for the absolute value to be below threshold of 120ms.
		// If the test goes above it, it probably needs to be investigated.
		perf.assertPerformanceInAbsoluteBand(shutdownMeter, Dimension.CPU_TIME, 0, 120);

		startupMeter.dispose();
		shutdownMeter.dispose();
	}
}
