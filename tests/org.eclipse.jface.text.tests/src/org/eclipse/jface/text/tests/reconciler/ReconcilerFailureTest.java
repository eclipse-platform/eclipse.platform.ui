/*******************************************************************************
 * Copyright (c) 2026 Vogella GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.jface.text.tests.reconciler;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.reconciler.AbstractReconciler;
import org.eclipse.jface.text.reconciler.DirtyRegion;
import org.eclipse.jface.text.reconciler.IReconcilingStrategy;
import org.eclipse.jface.text.tests.TestTextViewer;

/**
 * Tests that a failing reconciler neither stops reconciling nor blocks its uninstallation.
 */
public class ReconcilerFailureTest {

	private static class FailingReconciler extends AbstractReconciler {
		final Semaphore processed= new Semaphore(0);
		volatile Throwable initialFailure;
		volatile Throwable failure;

		@Override
		protected void initialProcess() {
			throwIfSet(initialFailure);
		}

		@Override
		protected void process(DirtyRegion dirtyRegion) {
			processed.release();
			throwIfSet(failure);
		}

		private static void throwIfSet(Throwable t) {
			if (t instanceof RuntimeException e) {
				throw e;
			}
			if (t instanceof Error e) {
				throw e;
			}
		}

		@Override
		protected void reconcilerDocumentChanged(IDocument newDocument) {
		}

		@Override
		public IReconcilingStrategy getReconcilingStrategy(String contentType) {
			return null;
		}
	}

	private final Document document= new Document("foo");

	@Test
	public void testWorkerSurvivesFailingProcess() throws Exception {
		FailingReconciler reconciler= new FailingReconciler();
		reconciler.failure= new IllegalStateException("expected test failure");
		install(reconciler, 10);

		document.replace(0, 0, "a");
		assertTrue(reconciler.processed.tryAcquire(5, TimeUnit.SECONDS));
		reconciler.processed.drainPermits();
		document.replace(0, 0, "b");
		assertTrue(reconciler.processed.tryAcquire(5, TimeUnit.SECONDS));
		assertUninstallReturns(reconciler);
	}

	@Test
	public void testWorkerStartsAfterFailingInitialProcess() throws Exception {
		FailingReconciler reconciler= new FailingReconciler();
		reconciler.initialFailure= new IllegalStateException("expected test failure");
		install(reconciler, 10);

		document.replace(0, 0, "a");
		assertTrue(reconciler.processed.tryAcquire(5, TimeUnit.SECONDS));
		assertUninstallReturns(reconciler);
	}

	@Test
	public void testUninstallReturnsWhenProcessThrows() throws Exception {
		assertUninstallReturnsWithPendingChange(new IllegalStateException("expected test failure"));
	}

	@Test
	public void testUninstallReturnsWhenWorkerDies() throws Exception {
		assertUninstallReturnsWithPendingChange(new Error("expected test failure"));
	}

	private void assertUninstallReturnsWithPendingChange(Throwable failure) throws Exception {
		FailingReconciler reconciler= new FailingReconciler();
		reconciler.failure= failure;
		// the long delay keeps the change queued until uninstall() forces it
		install(reconciler, 60_000);
		document.replace(0, 0, "a");
		assertUninstallReturns(reconciler);
		assertTrue(reconciler.processed.tryAcquire(5, TimeUnit.SECONDS));
	}

	private void install(AbstractReconciler reconciler, int delay) throws InterruptedException {
		reconciler.setDelay(delay);
		TestTextViewer viewer= new TestTextViewer();
		reconciler.install(viewer);
		viewer.setDocument(document);
		reconciler.signalWaitForFinish(); // skip the startup delay
		long end= System.currentTimeMillis() + 5000;
		while (!reconciler.isIdle() && System.currentTimeMillis() < end) {
			Thread.sleep(10);
		}
		assertTrue(reconciler.isIdle());
	}

	private static void assertUninstallReturns(AbstractReconciler reconciler) throws InterruptedException {
		Thread thread= new Thread(reconciler::uninstall);
		thread.setDaemon(true);
		thread.start();
		thread.join(5000);
		assertFalse(thread.isAlive(), "uninstall() is blocked");
	}
}
