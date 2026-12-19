/*******************************************************************************
 * Copyright (c) 2004, 2005 IBM Corporation and others.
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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.swt.widgets.Display;
import org.eclipse.test.performance.PerformanceTestCaseJunit5;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.tests.rcp.util.WorkbenchAdvisorObserver;
import org.junit.jupiter.api.Test;

/**
 * @since 3.1
 */
class PlatformUIPerfTest extends PerformanceTestCaseJunit5 {

	@Test
	void testCreateAndDisposeDisplayX100() {
		for (int i = 0; i < 10; ++i ) {
			startMeasuring();
			for (int j = 0; j < 100; ++j) {
				Display display = PlatformUI.createDisplay();
				display.dispose();
				assertTrue(display.isDisposed());
			}
			stopMeasuring();
		}

		commitMeasurements();
		assertPerformance();
	}

	@Test
	void testRunAndShutdownWorkbench() {
		Display display = PlatformUI.createDisplay();

		for (int i = 0; i < 10; ++i ) {
			startMeasuring();
			int code = PlatformUI.createAndRunWorkbench(display, new WorkbenchAdvisorObserver(2));
			stopMeasuring();

			assertEquals(PlatformUI.RETURN_OK, code);
		}

		display.dispose();
		assertTrue(display.isDisposed());

		commitMeasurements();
		assertPerformance();
	}
}
