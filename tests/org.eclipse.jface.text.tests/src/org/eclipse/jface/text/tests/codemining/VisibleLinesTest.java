/*******************************************************************************
 * Copyright (c) 2026 SAP SE and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.jface.text.tests.codemining;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;

import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.IDocumentListener;
import org.eclipse.jface.text.source.AnnotationModel;
import org.eclipse.jface.text.source.AnnotationPainter;
import org.eclipse.jface.text.source.SourceViewer;
import org.eclipse.jface.text.source.inlined.InlinedAnnotationSupport;

public class VisibleLinesTest {

	private Shell shell;
	private SourceViewer viewer;
	private InlinedAnnotationSupport support;

	@BeforeEach
	public void setUp() {
		shell= new Shell(Display.getDefault());
		shell.setSize(500, 200);
		shell.setLayout(new FillLayout());
		viewer= new SourceViewer(shell, null, SWT.NONE);
		support= new InlinedAnnotationSupport();
		shell.open();
	}

	@AfterEach
	public void tearDown() {
		try {
			if (support != null) {
				support.uninstall();
			}
		} finally {
			shell.dispose();
		}
	}

	@Test
	public void testInstallBeforeDocumentIsSet() throws Exception {
		install();
		drainEvents();
		assertFalse(isInVisibleLines(0), "No offset should be visible before a document is set");
		assertFalse(isInVisibleLines(-1), "A negative offset should not be visible without a document");

		TrackingDocument document= new TrackingDocument();
		viewer.setDocument(document, new AnnotationModel());
		assertTrue(document.listeners.contains(visibleLines()), "The listener should attach when the first document is set");
		assertTrue(isInVisibleLines(0), "The first line should be visible after setting a document");
	}

	@Test
	public void testDocumentRemovedBeforeInitialComputation() throws Exception {
		viewer.setDocument(new Document("line0"), new AnnotationModel());
		install();
		viewer.setDocument(null);
		drainEvents();
		assertFalse(isInVisibleLines(0), "Queued computation should not make offsets visible after document removal");
	}

	@Test
	public void testListenerFollowsDocumentAndIsRemovedOnUninstall() throws Exception {
		TrackingDocument first= new TrackingDocument();
		TrackingDocument second= new TrackingDocument();
		viewer.setDocument(first, new AnnotationModel());
		install();
		Object listener= visibleLines();
		assertTrue(first.listeners.contains(listener), "Installation should attach the listener to the current document");

		viewer.setDocument(second, new AnnotationModel());
		assertFalse(first.listeners.contains(listener), "Replacing the document should detach the listener from the old document");
		assertTrue(second.listeners.contains(listener), "Replacing the document should attach the listener to the new document");
		assertTrue(isInVisibleLines(0), "The first line of the replacement document should be visible");

		viewer.setDocument(null);
		assertFalse(second.listeners.contains(listener), "Removing the document should detach its listener");
		assertFalse(isInVisibleLines(0), "No offset should be visible after removing the document");

		viewer.setDocument(first, new AnnotationModel());
		assertTrue(first.listeners.contains(listener), "Restoring a document should reattach the listener");
		support.uninstall();
		support= null;
		assertFalse(first.listeners.contains(listener), "Uninstalling support should detach the document listener");
		viewer.setDocument(second, new AnnotationModel());
		assertFalse(second.listeners.contains(listener), "Changing the document after uninstall should not reattach the listener");
		// The initial asynchronous computation may still be queued after uninstall.
		drainEvents();
	}

	private void install() {
		support.install(viewer, new AnnotationPainter(viewer, null));
	}

	private Object visibleLines() throws Exception {
		var field= InlinedAnnotationSupport.class.getDeclaredField("visibleLines");
		field.setAccessible(true);
		return field.get(support);
	}

	private boolean isInVisibleLines(int offset) throws Exception {
		var method= InlinedAnnotationSupport.class.getDeclaredMethod("isInVisibleLines", int.class);
		method.setAccessible(true);
		return (boolean) method.invoke(support, offset);
	}

	private void drainEvents() {
		while (shell.getDisplay().readAndDispatch()) {
			// Run the initial asynchronous visible-line computation.
		}
	}

	private static class TrackingDocument extends Document {
		final Set<IDocumentListener> listeners= new HashSet<>();

		TrackingDocument() {
			super("line0\nline1");
		}

		@Override
		public void addDocumentListener(IDocumentListener listener) {
			super.addDocumentListener(listener);
			listeners.add(listener);
		}

		@Override
		public void removeDocumentListener(IDocumentListener listener) {
			super.removeDocumentListener(listener);
			listeners.remove(listener);
		}
	}
}
