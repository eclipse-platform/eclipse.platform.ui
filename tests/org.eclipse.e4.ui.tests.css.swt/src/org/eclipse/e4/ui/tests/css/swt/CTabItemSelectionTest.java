/*******************************************************************************
 * Copyright (c) 2026 Lars Vogel and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Lars Vogel <Lars.Vogel@vogella.com> - initial API and implementation
 *******************************************************************************/
package org.eclipse.e4.ui.tests.css.swt;

import static org.eclipse.e4.ui.tests.css.swt.CssSwtEngine.RED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

/**
 * Pins {@code CTabItem:selected} pseudo behaviour and the
 * {@code CTabFolderElement} selection listener path.
 */
public class CTabItemSelectionTest {

	@RegisterExtension
	CssSwtEngine css = new CssSwtEngine();

	private Shell shell;

	@AfterEach
	public void tearDown() {
		WidgetElement.setEngine(css.getDisplay(), null);
		if (shell != null && !shell.isDisposed()) {
			shell.dispose();
			shell = null;
		}
	}

	private void spinEventLoop() {
		// Drain queued SWT events. Same pattern as CTabItemTest.
		Display display = css.getDisplay();
		for (int i = 0; i < 3; i++) {
			while (display.readAndDispatch()) {
			}
			try {
				Thread.sleep(10);
			} catch (InterruptedException e) {
			}
		}
	}

	private CTabFolder createFolderWithTwoItems(String styleSheet) {
		Display display = css.getDisplay();
		shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());

		CTabFolder folder = new CTabFolder(shell, SWT.NONE);
		CTabItem item0 = new CTabItem(folder, SWT.NONE);
		item0.setText("Item 0");
		CTabItem item1 = new CTabItem(folder, SWT.NONE);
		item1.setText("Item 1");
		folder.setSelection(0);

		CSSEngine engine = css.createEngine(styleSheet);
		engine.applyStyles(shell, true);
		shell.open();
		return folder;
	}

	@Test
	void testSelectedTabReceivesStyledSelectionForeground() {
		// :selected for CTabItem maps to per-item CTabItem#getSelectionForeground()
		// without mutating the parent CTabFolder.
		CTabFolder folder = createFolderWithTwoItems("CTabItem:selected { color: #FF0000 }");
		spinEventLoop();

		for (CTabItem item : folder.getItems()) {
			assertEquals(RED, item.getSelectionForeground().getRGB());
		}
	}

	@Test
	void testSelectionListenerReappliesStylesOnSelectionEvent() {
		CTabFolder folder = createFolderWithTwoItems(
				"CTabItem { color: #0000FF }\n" + "CTabItem:selected { color: #FF0000 }");
		spinEventLoop();
		for (CTabItem item : folder.getItems()) {
			assertEquals(RED, item.getSelectionForeground().getRGB());
			assertEquals(new RGB(0, 0, 255), item.getForeground().getRGB());
		}

		// Switch the selection. CTabFolder#setSelection on its own does not
		// fire the SWT selection listener, so we explicitly dispatch the
		// SWT.Selection event the way an end-user click would. This
		// exercises CTabFolderElement#selectionListener which invokes
		// applyStyles(folder, true) for us.
		CTabItem item1 = folder.getItem(1);
		folder.setSelection(item1);
		Event event = new Event();
		event.widget = folder;
		event.item = item1;
		folder.notifyListeners(SWT.Selection, event);
		spinEventLoop();

		for (CTabItem item : folder.getItems()) {
			assertEquals(RED, item.getSelectionForeground().getRGB());
			assertEquals(new RGB(0, 0, 255), item.getForeground().getRGB());
		}
	}

	@Test
	void testNonSelectedRuleColorIsNotRed() {
		CTabFolder folder = createFolderWithTwoItems(
				"CTabItem { color: #0000FF }\n" + "CTabItem:selected { color: #FF0000 }");
		spinEventLoop();

		// The non-selected foreground (plain CTabItem rule) is blue, not red.
		for (CTabItem item : folder.getItems()) {
			assertNotEquals(RED, item.getForeground().getRGB());
			assertEquals(new RGB(0, 0, 255), item.getForeground().getRGB());
		}
	}

	@Test
	void testSelectionListenerPreservesDistinctCssItemForegrounds() {
		Display display = css.getDisplay();
		shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());

		CTabFolder folder = new CTabFolder(shell, SWT.NONE);
		CTabItem item0 = new CTabItem(folder, SWT.NONE);
		item0.setText("Busy");
		WidgetElement.setCSSClass(item0, "busy");
		CTabItem item1 = new CTabItem(folder, SWT.NONE);
		item1.setText("Accent");
		WidgetElement.setCSSClass(item1, "accent");
		folder.setSelection(0);

		RGB originalFolderFg = folder.getForeground().getRGB();
		RGB originalFolderSelFg = folder.getSelectionForeground().getRGB();

		CSSEngine engine = css.createEngine("""
				CTabItem.busy { color: #888888; }
				CTabItem.busy:selected { color: #aaaaaa; }
				CTabItem.accent { color: #0000ff; }
				CTabItem.accent:selected { color: #ff0000; }
				""");
		WidgetElement.setEngine(display, engine);
		engine.applyStyles(shell, true);
		shell.open();
		spinEventLoop();

		folder.setSelection(item1);
		Event event = new Event();
		event.widget = folder;
		event.item = item1;
		folder.notifyListeners(SWT.Selection, event);
		spinEventLoop();

		assertEquals(new RGB(0x88, 0x88, 0x88), item0.getForeground().getRGB());
		assertEquals(new RGB(0xaa, 0xaa, 0xaa), item0.getSelectionForeground().getRGB());
		assertEquals(new RGB(0, 0, 255), item1.getForeground().getRGB());
		assertEquals(RED, item1.getSelectionForeground().getRGB());
		assertEquals(originalFolderFg, folder.getForeground().getRGB());
		assertEquals(originalFolderSelFg, folder.getSelectionForeground().getRGB());
	}

	@Test
	void testSelectionListenerPreservesProgrammaticItemForegrounds() {
		Display display = css.getDisplay();
		shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());

		CTabFolder folder = new CTabFolder(shell, SWT.NONE);
		CTabItem item0 = new CTabItem(folder, SWT.NONE);
		item0.setText("Item 0");
		CTabItem item1 = new CTabItem(folder, SWT.NONE);
		item1.setText("Item 1");
		folder.setSelection(0);

		Color progFg = new Color(10, 120, 10);
		Color progSelFg = new Color(20, 180, 20);
		try {
			item0.setForeground(progFg);
			item0.setSelectionForeground(progSelFg);

			CSSEngine engine = css.createEngine("CTabFolder { color: #333333; }");
			WidgetElement.setEngine(display, engine);
			engine.applyStyles(shell, true);
			shell.open();
			spinEventLoop();

			folder.setSelection(item1);
			Event event = new Event();
			event.widget = folder;
			event.item = item1;
			folder.notifyListeners(SWT.Selection, event);
			spinEventLoop();

			assertEquals(progFg.getRGB(), item0.getForeground().getRGB());
			assertEquals(progSelFg.getRGB(), item0.getSelectionForeground().getRGB());
			assertEquals(new RGB(0x33, 0x33, 0x33), item1.getForeground().getRGB());
		} finally {
			progFg.dispose();
			progSelFg.dispose();
		}
	}

	@Test
	void testSelectionListenerPreservesProgrammaticItemBackgrounds() {
		Display display = css.getDisplay();
		shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());

		// Nest CTabFolder inside a Composite to match the workbench hierarchy and
		// verify dark-theme-style wildcard rules excluding CTabItem do not clobber items.
		Composite container = new Composite(shell, SWT.NONE);
		container.setLayout(new FillLayout());
		CTabFolder folder = new CTabFolder(container, SWT.NONE);
		CTabItem item0 = new CTabItem(folder, SWT.NONE);
		item0.setText("Item 0");
		CTabItem item1 = new CTabItem(folder, SWT.NONE);
		item1.setText("Item 1");
		folder.setSelection(0);

		Color progBg = new Color(180, 230, 180);
		Color progSelBg = new Color(80, 170, 80);
		try {
			item0.setBackground(progBg);
			item0.setSelectionBackground(progSelBg);

			CSSEngine engine = css.createEngine("""
					Composite > * > *:not(CTabItem) { background-color: #48484c; }
					CTabFolder { background-color: #313538; }
					CTabItem { color: #bbbbbb; }
					CTabItem:selected { color: #ffffff; }
					""");
			engine.applyStyles(shell, true);
			shell.open();
			spinEventLoop();

			assertEquals(progBg.getRGB(), item0.getBackground().getRGB());
			assertEquals(progSelBg.getRGB(), item0.getSelectionBackground().getRGB());
			assertNull(item1.getBackground());
			assertNull(item1.getSelectionBackground());

			// Trigger CTabFolderElement's selection listener via SWT.Selection
			folder.setSelection(item1);
			Event event = new Event();
			event.widget = folder;
			event.item = item1;
			folder.notifyListeners(SWT.Selection, event);
			spinEventLoop();

			assertEquals(progBg.getRGB(), item0.getBackground().getRGB());
			assertEquals(progSelBg.getRGB(), item0.getSelectionBackground().getRGB());
			assertNull(item1.getBackground());
			assertNull(item1.getSelectionBackground());
		} finally {
			progBg.dispose();
			progSelBg.dispose();
		}
	}

	@Test
	void testSelectionListenerPreservesDistinctCssItemBackgrounds() {
		Display display = css.getDisplay();
		shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());

		CTabFolder folder = new CTabFolder(shell, SWT.NONE);
		CTabItem item0 = new CTabItem(folder, SWT.NONE);
		item0.setText("Prod");
		WidgetElement.setCSSClass(item0, "prod");
		CTabItem item1 = new CTabItem(folder, SWT.NONE);
		item1.setText("Dev");
		WidgetElement.setCSSClass(item1, "dev");
		folder.setSelection(0);

		RGB originalFolderBg = folder.getBackground().getRGB();
		RGB originalFolderSelBg = folder.getSelectionBackground().getRGB();

		CSSEngine engine = css.createEngine("""
				CTabItem.prod { background-color: #ffcccc; }
				CTabItem.prod:selected { background-color: #ff0000; }
				CTabItem.dev { background-color: #ccffcc; }
				CTabItem.dev:selected { background-color: #00ff00; }
				""");
		engine.applyStyles(shell, true);
		shell.open();
		spinEventLoop();

		folder.setSelection(item1);
		Event event = new Event();
		event.widget = folder;
		event.item = item1;
		folder.notifyListeners(SWT.Selection, event);
		spinEventLoop();

		assertEquals(new RGB(255, 204, 204), item0.getBackground().getRGB());
		assertEquals(new RGB(255, 0, 0), item0.getSelectionBackground().getRGB());
		assertEquals(new RGB(204, 255, 204), item1.getBackground().getRGB());
		assertEquals(new RGB(0, 255, 0), item1.getSelectionBackground().getRGB());
		assertEquals(originalFolderBg, folder.getBackground().getRGB());
		assertEquals(originalFolderSelBg, folder.getSelectionBackground().getRGB());
	}
}
