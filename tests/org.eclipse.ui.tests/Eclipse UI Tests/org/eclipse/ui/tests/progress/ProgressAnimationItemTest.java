/*******************************************************************************
 * Copyright (c) 2015, 2026 Tasktop Technologies and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Tasktop Technologies - initial API and implementation
 *     Red Hat Inc. - Bugs 474127, 474132
 *******************************************************************************/
package org.eclipse.ui.tests.progress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collection;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.IJobChangeListener;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.swt.SWT;
import org.eclipse.swt.accessibility.Accessible;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.ToolBar;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.internal.progress.FinishedJobs;
import org.eclipse.ui.internal.progress.FinishedJobs.KeptJobsListener;
import org.eclipse.ui.internal.progress.JobInfo;
import org.eclipse.ui.internal.progress.JobTreeElement;
import org.eclipse.ui.internal.progress.ProgressAnimationItem;
import org.eclipse.ui.internal.progress.ProgressManager;
import org.eclipse.ui.internal.progress.ProgressRegion;
import org.eclipse.ui.progress.IProgressConstants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ProgressAnimationItemTest {

	private Shell shell;
	private ProgressAnimationItem animationItem;

	@BeforeEach
	public void setUp() {
		Display display = PlatformUI.getWorkbench().getDisplay();
		shell = new Shell(display);
		shell.setSize(400, 300);
		shell.setLayout(new FillLayout());
		shell.open();
		Composite composite = new Composite(shell, SWT.V_SCROLL);
		animationItem = createProgressAnimationItem(composite);
	}

	@AfterEach
	public void tearDown() {
		FinishedJobs.getInstance().clearAll();
		shell.dispose();
	}

	@Test
	public void testSingleJobRefreshOnce() throws Exception {
		createAndScheduleJob();

		ProgressManager.getInstance().notifyListeners();
		refresh();

		assertSingleAccessibleListener();
	}

	@Test
	public void testTwoJobsRefreshOnce() throws Exception {
		createAndScheduleJob();
		createAndScheduleJob();

		ProgressManager.getInstance().notifyListeners();
		refresh();

		assertSingleAccessibleListener();
	}

	@Test
	public void testKept() throws Exception {
		DummyJob job = new DummyJob("testKept", Status.OK_STATUS);
		job.setProperty(IProgressConstants.KEEP_PROPERTY, true);
		AtomicInteger finishedCount = new AtomicInteger();
		AtomicInteger removedCount = new AtomicInteger();

		KeptJobsListener listener = new KeptJobsListener() {

			@Override
			public void finished(JobTreeElement jte) {
				if (jte instanceof JobInfo ji && ji.getJob() == job) {
					finishedCount.incrementAndGet();
				}
			}

			@Override
			public void removed(JobTreeElement jte) {
				if (jte instanceof JobInfo ji && ji.getJob() == job) {
					removedCount.incrementAndGet();
				}
			}

		};
		FinishedJobs.getInstance().addListener(listener);
		try {
			job.schedule();
			job.join();
			ProgressManager.getInstance().notifyListeners();
			assertEquals(1, finishedCount.get());
			assertEquals(0, removedCount.get());

		} finally {
			FinishedJobs.getInstance().removeListener(listener);
		}
	}

	@Test
	public void testRescheduled() throws Exception {
		AtomicInteger runCount = new AtomicInteger();
		AtomicBoolean contains = new AtomicBoolean();
		Job job = new Job("testNotKept") {
			@Override
			protected IStatus run(IProgressMonitor monitor) {
				contains.set(
						Arrays.asList(ProgressManager.getInstance().getJobInfos(false)).stream().map(i -> i.getJob())
						.anyMatch(j -> j == this));
				if (runCount.incrementAndGet() == 1) {
					schedule(); // reschedule once
				}
				return Status.OK_STATUS;
			}
		};
		// join() may return as soon as the job is NONE, before the done listeners
		// have run, including ProgressManager's, which removes the job. Listeners
		// on the job itself are notified after the global ones, so wait for them.
		CountDownLatch bothRunsDone = new CountDownLatch(2);
		job.addJobChangeListener(IJobChangeListener.onDone(_ -> bothRunsDone.countDown()));

		try {
			job.schedule();
			job.join();
			job.join();
			assertTrue(bothRunsDone.await(5, TimeUnit.SECONDS), "job did not finish both runs in time");

			JobInfo[] jobInfos = ProgressManager.getInstance().getJobInfos(false);
			assertTrue(contains.get());
			assertFalse(Arrays.asList(jobInfos).stream().map(i -> i.getJob()).anyMatch(j -> j == job));
			assertEquals(2, runCount.get());

		} finally {
	}
}
	@Test
	public void testSingleJobRefreshTwice() throws Exception {
		createAndScheduleJob();

		ProgressManager.getInstance().notifyListeners();
		refresh();
		refresh();

		assertSingleAccessibleListener();
	}

	private ProgressAnimationItem createProgressAnimationItem(Composite composite) {
		ProgressRegion progressRegion = new ProgressRegion();
		progressRegion.createContents(composite);
		return (ProgressAnimationItem) progressRegion.getAnimationItem();
	}

	private static void createAndScheduleJob() throws InterruptedException {
		DummyJob job = new DummyJob("Keep me", Status.OK_STATUS);
		job.setProperty(IProgressConstants.KEEP_PROPERTY, true);
		job.schedule();
		job.join();
	}

	private void refresh() throws Exception {
		Method m = ProgressAnimationItem.class.getDeclaredMethod("refresh");
		m.setAccessible(true);
		m.invoke(animationItem);
	}

	private void assertSingleAccessibleListener() throws Exception {
		assertEquals(1, getAccessibleListenersSize(getToolBar(animationItem).getAccessible()));
	}

	private ToolBar getToolBar(ProgressAnimationItem animationItem) {
		Composite top = (Composite) animationItem.getControl();
		for (Control child : top.getChildren()) {
			if (child instanceof ToolBar tbar) {
				return tbar;
			}
		}
		return null;
	}

	/**
	 * Loads, using reflection, the internal accessible listeners vector from
	 * inside the Accessible and returns its size. If the collection is null,
	 * returns 0.
	 */
	private static int getAccessibleListenersSize(Accessible accessible) throws Exception {
		Field f = Accessible.class.getDeclaredField("accessibleListeners");
		f.setAccessible(true);
		Collection<?> accessibleListeners = (Collection<?>) f.get(accessible);
		return accessibleListeners == null ? 0 : accessibleListeners.size();
	}

}
