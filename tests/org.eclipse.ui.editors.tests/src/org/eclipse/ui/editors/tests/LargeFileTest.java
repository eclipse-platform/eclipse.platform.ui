/*******************************************************************************
 * Copyright (c) 2019 Thomas Wolf and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.ui.editors.tests;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedWriter;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.eclipse.core.filesystem.EFS;
import org.eclipse.core.filesystem.IFileStore;

import org.eclipse.core.resources.IFile;
import org.eclipse.core.resources.IFolder;
import org.eclipse.core.resources.IMarker;
import org.eclipse.core.resources.IResource;

import org.eclipse.core.filebuffers.tests.ResourceHelper;

import org.eclipse.jface.preference.IPreferenceStore;

import org.eclipse.ui.IEditorPart;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.eclipse.ui.internal.editors.text.EditorsPlugin;
import org.eclipse.ui.intro.IIntroPart;

import org.eclipse.ui.texteditor.AbstractTextEditor;
import org.eclipse.ui.texteditor.ITextEditor;

/**
 * Tests opening large files in a text editor.
 */
public class LargeFileTest {

	private IFile fLargeFile;

	private IPreferenceStore preferenceStore;

	boolean initialWordWrap;

	@BeforeEach
	void setUp() throws Exception {
		IIntroPart intro = PlatformUI.getWorkbench().getIntroManager().getIntro();
		if (intro != null) {
			PlatformUI.getWorkbench().getIntroManager().closeIntro(intro);
		}
		IFolder folder = ResourceHelper.createFolder("LargeFileTestProject/test/");
		fLargeFile = ResourceHelper.createFile(folder, "large.txt", "");
		IFileStore store = EFS.getLocalFileSystem().getStore(fLargeFile.getLocationURI());
		try (BufferedWriter writer = new BufferedWriter(
				new OutputStreamWriter(store.openOutputStream(EFS.NONE, null), StandardCharsets.UTF_8))) {
			for (int i = 1; i <= 40000; i++) {
				writer.write("This is line # " + i);
				writer.newLine();
			}
		}
		fLargeFile.refreshLocal(IResource.DEPTH_ZERO, null);
		preferenceStore = EditorsPlugin.getDefault().getPreferenceStore();
		initialWordWrap = preferenceStore.getBoolean(AbstractTextEditor.PREFERENCE_WORD_WRAP_ENABLED);
	}

	@AfterEach
	void tearDown() throws Exception {
		fLargeFile.deleteMarkers(IMarker.BOOKMARK, true, IResource.DEPTH_INFINITE);
		ResourceHelper.deleteProject("LargeFileTestProject");
		fLargeFile= null;
		preferenceStore.setValue(AbstractTextEditor.PREFERENCE_WORD_WRAP_ENABLED, initialWordWrap);
		TestUtil.cleanUp();
	}

	private static final int RUNS = 5;

	// The freeze this test guards against took about 15 seconds
	private static final long ALLOWED_EXTRA_NANOS = TimeUnit.SECONDS.toNanos(2);

	@Test
	void openLargeFileWithAnnotation() throws Exception {
		IWorkbench workbench= PlatformUI.getWorkbench();
		IWorkbenchPage page= workbench.getActiveWorkbenchWindow().getActivePage();
		// Set word-wrap (makes the StyledText have variable line height)
		preferenceStore.setValue(AbstractTextEditor.PREFERENCE_WORD_WRAP_ENABLED, true);
		// The first opening is slower, so it is not measured
		openAndClose(workbench, page);
		long baseline = fastestOpenAndClose(workbench, page);
		// Create a marker on the file
		Map<String, Object> attributes = Map.of(IMarker.LOCATION, "line 1", //
				IMarker.MESSAGE, "Just a test marker", //
				IMarker.LINE_NUMBER, 1, //
				IMarker.CHAR_START, 8, //
				IMarker.CHAR_END, 12 ,//
				IMarker.USER_EDITABLE, false
				);

		fLargeFile.createMarker(IMarker.BOOKMARK, attributes);
		TestUtil.runEventLoop();
		// Open it again
		long withMarker = fastestOpenAndClose(workbench, page);
		assertTrue(withMarker <= Math.max(2 * baseline, baseline + ALLOWED_EXTRA_NANOS),
				"Opening large file took too long: " + (withMarker / 1000000.0f) + "ms with marker vs. "
						+ (baseline / 1000000.0f) + "ms without");
	}

	private long fastestOpenAndClose(IWorkbench workbench, IWorkbenchPage page) throws Exception {
		// The fastest run filters out pauses of the test machine
		long fastest = Long.MAX_VALUE;
		for (int i = 0; i < RUNS; i++) {
			fastest = Math.min(fastest, openAndClose(workbench, page));
		}
		return fastest;
	}

	private long openAndClose(IWorkbench workbench, IWorkbenchPage page) throws Exception {
		long[] duration = { System.nanoTime() };
		IEditorPart part = IDE.openEditor(page, fLargeFile);
		workbench.getDisplay().asyncExec(() -> {
			duration[0] = System.nanoTime() - duration[0];
		});
		TestUtil.runEventLoop();
		assertTrue(part instanceof ITextEditor, "Expected a text editor");
		page.closeEditor(part, false);
		TestUtil.runEventLoop();
		return duration[0];
	}
}
