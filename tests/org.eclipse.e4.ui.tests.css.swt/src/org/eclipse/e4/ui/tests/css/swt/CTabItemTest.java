/*******************************************************************************
 * Copyright (c) 2009, 2014 Remy Chi Jian Suen and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Remy Chi Jian Suen <remy.suen@gmail.com> - initial API and implementation
 *     Thibault Le Ouay <thibaultleouay@gmail.com> - Bug 443094
 ******************************************************************************/
package org.eclipse.e4.ui.tests.css.swt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.dom.CTabItemElement;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

public class CTabItemTest {

	@RegisterExtension
	CssSwtEngine css = new CssSwtEngine();

	private Shell shell;

	@AfterEach
	public void tearDown() {
		if (shell != null) {
			shell.dispose();
			shell = null;
		}
	}

	private void spinEventLoop() {
		// Workaround for https://bugs.eclipse.org/418101 and https://bugs.eclipse.org/403234 :
		// Add some delay to allow asynchronous events to come in, but don't get trapped in an endless Display#sleep().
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

	private CTabFolder createFolder(Composite composite) {
		CTabFolder folderToTest = new CTabFolder(composite, SWT.BORDER);
		for (int i = 0; i < 4; i++) {
			final CTabItem item = new CTabItem(folderToTest, SWT.NONE);
			item.setText("Item " + i);

			Button control = new Button(folderToTest, SWT.PUSH);
			item.setControl(control);
		}
		folderToTest.setSelection(0);
		return folderToTest;
	}

	private CTabFolder createTestTabFolder(boolean open) {

		// Create widgets
		Display display = css.getDisplay();
		shell = new Shell(display, SWT.SHELL_TRIM);
		FillLayout layout = new FillLayout();
		shell.setLayout(layout);

		CTabFolder folderToTest = createFolder(shell);

		if (open) {
			shell.open();
		}
		return folderToTest;
	}

	private CTabFolder createTestTabFolder(String styleSheet) {
		return createTestTabFolder(styleSheet, true);
	}

	protected CTabFolder createTestTabFolder(String styleSheet, boolean open) {
		CTabFolder folder = createTestTabFolder(open);

		CSSEngine engine = css.createEngine(styleSheet);

		// Apply styles
		engine.applyStyles(folder.getShell(), true);

		return folder;
	}

	@Test
	void testUnresolvedFontDefinitionKeepsHeightOfEachItem() {
		CTabFolder folder = createTestTabFolder(false);
		CTabItem small = folder.getItem(0);
		CTabItem large = folder.getItem(1);
		Font smallFont = new Font(css.getDisplay(), "Arial", 9, SWT.NORMAL);
		Font largeFont = new Font(css.getDisplay(), "Arial", 14, SWT.NORMAL);
		small.setFont(smallFont);
		large.setFont(largeFont);
		CSSEngine engine = css.createEngine("CTabItem { font-family: '#UNKNOWN-FONT-DEFINITION'; }");

		engine.applyStyles(folder.getShell(), true);
		shell.open();
		spinEventLoop();

		assertEquals(9, small.getFont().getFontData()[0].getHeight());
		assertEquals(14, large.getFont().getFontData()[0].getHeight());
		shell.dispose();
		smallFont.dispose();
		largeFont.dispose();
	}

	@Test
	void testUnresolvedFontDefinitionDropsSelectedStyleOnDeselect() {
		CTabFolder folder = createTestTabFolder("CTabItem { font-family: '#UNKNOWN-FONT-DEFINITION'; }\n"
				+ "CTabItem:selected { font-weight: bold; }");
		spinEventLoop();
		for (int i = 0; i < folder.getItemCount(); i++) {
			testSelectedFontBold(folder, i);
		}
	}

	@Test
	void testFontRegular() {
		CTabFolder folder = createTestTabFolder("Button { font-family: Verdana; font-size: 12 }\n"
				+ "CTabItem { font-family: Verdana; font-size: 16 }");
		CSSEngine engine = css.getEngine();
		spinEventLoop();
		folder.getItems();
		assertEquals(0, folder.getSelectionIndex());
		CTabItem item = folder.getItem(0);
		FontData fontData = item.getFont().getFontData()[0];
		assertEquals("Verdana", fontData.getName());
		assertEquals(16, fontData.getHeight());
		assertEquals(SWT.NORMAL, fontData.getStyle());

		// verify retrieval
		assertEquals("Verdana", engine.retrieveCSSProperty(item, "font-family", null));
		assertEquals("16", engine.retrieveCSSProperty(item, "font-size", null));

		// make sure child controls are styled
		Control button = item.getControl();
		fontData = button.getFont().getFontData()[0];
		assertEquals("Verdana", fontData.getName());
		assertEquals(12, fontData.getHeight());
		assertEquals(SWT.NORMAL, fontData.getStyle());
	}

	@Test
	void testFontBold() {
		CTabFolder folder = createTestTabFolder("Button { font-weight: bold }\n"
				+ "CTabItem { font-weight: bold }");
		CSSEngine engine = css.getEngine();
		spinEventLoop();

		assertEquals(0, folder.getSelectionIndex());
		CTabItem item = folder.getItem(0);
		FontData fontData = item.getFont().getFontData()[0];
		assertEquals(SWT.BOLD, fontData.getStyle());

		// verify retrieval
		assertEquals("bold", engine.retrieveCSSProperty(item, "font-weight", null));

		// make sure child controls are styled
		Control button = item.getControl();
		fontData = button.getFont().getFontData()[0];
		assertEquals(SWT.BOLD, fontData.getStyle());
	}

	@Test
	void testFontItalic() {
		CTabFolder folder = createTestTabFolder("Button { font-weight: bold }\n"
				+ "CTabItem { font-style: italic }");
		CSSEngine engine = css.getEngine();
		spinEventLoop();

		assertEquals(0, folder.getSelectionIndex());
		CTabItem item = folder.getItem(0);
		FontData fontData = item.getFont().getFontData()[0];
		assertEquals(SWT.ITALIC, fontData.getStyle());

		// verify retrieval
		assertEquals("italic", engine.retrieveCSSProperty(item, "font-style", null));

		// make sure child controls are styled
		Control button = item.getControl();
		fontData = button.getFont().getFontData()[0];
		assertEquals(SWT.BOLD, fontData.getStyle());
	}

	private void testSelectedFontBold(CTabFolder folder, int selectionIndex) {
		folder.setSelection(selectionIndex);
		spinEventLoop();

		CTabItem[] items = folder.getItems();
		for (int i = 0; i < items.length; i++) {
			FontData fontData = items[i].getFont().getFontData()[0];
			if (i == selectionIndex) {
				assertEquals(SWT.BOLD, fontData.getStyle());
			} else {
				assertEquals(SWT.NORMAL, fontData.getStyle());
			}
		}
	}

	@Test
	void testSelectedFontBold() {
		CTabFolder folder = createTestTabFolder("CTabItem:selected { font-weight: bold }");
		spinEventLoop();
		for (int i = 0; i < folder.getItemCount(); i++) {
			testSelectedFontBold(folder, i);
		}
	}

	@Test
	void testSelectedFontMerged() {
		CTabFolder folder = createTestTabFolder("CTabItem { font-weight: normal; font-style: italic }\n"
				+ "CTabItem:selected { font-weight: bold }");
		spinEventLoop();
		for (CTabItem item : folder.getItems()) {
			FontData fd = item.getFont().getFontData()[0];
			if (item == folder.getSelection()) {
				assertEquals(SWT.BOLD | SWT.ITALIC, fd.getStyle());
			} else {
				assertEquals(SWT.ITALIC, fd.getStyle());
			}
		}
	}

	@Test
	void testSelectedFontMerged2() {
		CTabFolder folder = createTestTabFolder("CTabItem { font-style: italic }\n"
				+ "CTabItem:selected { font-weight: bold }");
		spinEventLoop();
		for (CTabItem item : folder.getItems()) {
			FontData fd = item.getFont().getFontData()[0];
			if (item == folder.getSelection()) {
				assertEquals(SWT.BOLD | SWT.ITALIC, fd.getStyle());
			} else {
				assertEquals(SWT.ITALIC, fd.getStyle());
			}
		}
	}

	@Test
	void testSelectedFontMerged3() {
		CTabFolder folder = createTestTabFolder(
				"CTabItem { font-weight: bold }\n" + "CTabItem:selected { font-style: italic; font-weight: normal }");
		spinEventLoop();
		for (CTabItem item : folder.getItems()) {
			FontData fd = item.getFont().getFontData()[0];
			if (item == folder.getSelection()) {
				assertEquals(SWT.ITALIC, fd.getStyle());
			} else {
				assertEquals(SWT.BOLD, fd.getStyle());
			}
		}
	}

	@Disabled("test was commented before bug 443094")
	@Test
	void testFontsEditorStackClass() {
		CTabFolder folder = createTestTabFolder(false);
		CTabFolder folder2 = createFolder(folder.getShell());

		WidgetElement.setCSSClass(folder2, "editorStack");
		CSSEngine engine = css.createEngine("""
			CTabItem { font-size: 10 }\
			CTabItem:selected { font-size: 14; font-weight: bold }\
			CTabFolder.editorStack CTabItem { font-size: 11; }\
			CTabFolder.editorStack CTabItem:selected { font-size: 13; font-style: italic }""");
		engine.applyStyles(folder.getShell(), true);

		folder.getShell().open();
		folder.setSelection(0);

		spinEventLoop();

		assertNotNull(folder.getSelection());
		assertNull(folder2.getSelection());

		for (CTabItem item : folder.getItems()) {
			FontData data = item.getFont().getFontData()[0];

			if (item == folder.getSelection()) {
				assertEquals(14, data.getHeight());
				assertEquals(SWT.BOLD, data.getStyle());
			} else {
				assertEquals(10, data.getHeight());
				assertEquals(SWT.NORMAL, data.getStyle());
			}
		}

		for (CTabItem item : folder2.getItems()) {
			FontData data = item.getFont().getFontData()[0];

			assertEquals(11, data.getHeight());
			assertEquals(SWT.NORMAL, data.getStyle());
		}

		folder2.setSelection(0);
		spinEventLoop();

		for (CTabItem item : folder2.getItems()) {
			FontData data = item.getFont().getFontData()[0];
			if (item == folder2.getSelection()) {
				assertEquals(13, data.getHeight());
				assertEquals(SWT.ITALIC | SWT.BOLD, data.getStyle());
			} else {
				assertEquals(11, data.getHeight());
				assertEquals(SWT.NORMAL, data.getStyle());
			}
		}
	}

	@Disabled("test was commented before bug 443094")
	@Test
	void testFontsEditorStackClass2() {
		CTabFolder folder = createTestTabFolder(false);
		CTabFolder folder2 = createFolder(folder.getShell());

		WidgetElement.setCSSClass(folder2, "editorStack");
		CSSEngine engine = css.createEngine(
				"""
					CTabItem { font-size: 10 }\
					CTabItem:selected { font-size: 14; font-weight: bold }\
					CTabFolder.editorStack CTabItem { font-size: 11; }\
					CTabFolder.editorStack CTabItem:selected { font-size: 13; font-weight: normal; font-style: italic }""");
		engine.applyStyles(folder.getShell(), true);

		folder.getShell().open();
		folder.setSelection(0);

		spinEventLoop();

		assertNotNull(folder.getSelection());
		assertNull(folder2.getSelection());

		for (CTabItem item : folder.getItems()) {
			FontData data = item.getFont().getFontData()[0];

			if (item == folder.getSelection()) {
				assertEquals(14, data.getHeight());
				assertEquals(SWT.BOLD, data.getStyle());
			} else {
				assertEquals(10, data.getHeight());
				assertEquals(SWT.NORMAL, data.getStyle());
			}
		}

		for (CTabItem item : folder2.getItems()) {
			FontData data = item.getFont().getFontData()[0];

			assertEquals(11, data.getHeight());
			assertEquals(SWT.NORMAL, data.getStyle());
		}

		folder2.setSelection(0);
		spinEventLoop();

		for (CTabItem item : folder2.getItems()) {
			FontData data = item.getFont().getFontData()[0];
			if (item == folder2.getSelection()) {
				assertEquals(13, data.getHeight());
				assertEquals(SWT.ITALIC, data.getStyle());
			} else {
				assertEquals(11, data.getHeight());
				assertEquals(SWT.NORMAL, data.getStyle());
			}
		}
	}

	@Disabled("test was commented before bug 443094")
	@Test
	void testShowCloseEditorStack() {
		CTabFolder folder = createTestTabFolder(false);
		CTabFolder folder2 = createFolder(folder.getShell());

		WidgetElement.setCSSClass(folder2, "editorStack");
		CSSEngine engine = css.createEngine("""
			CTabItem { show-close: false }\
			CTabItem:selected { show-close: true }\
			CTabFolder.editorStack CTabItem { show-close: true }""");
		engine.applyStyles(folder.getShell(), true);

		folder.getShell().open();
		folder.setSelection(0);

		spinEventLoop();

		assertNotNull(folder.getSelection());
		assertNull(folder2.getSelection());

		for (CTabItem item : folder.getItems()) {
			if (item == folder.getSelection()) {
				assertTrue(item.getShowClose());
			} else {
				assertFalse(item.getShowClose());
			}
		}

		for (CTabItem item : folder2.getItems()) {
			assertTrue(item.getShowClose());
		}

		folder2.setSelection(0);
		spinEventLoop();

		for (CTabItem item : folder2.getItems()) {
			assertTrue(item.getShowClose());
		}
	}

	@Disabled("test was commented before bug 443094")
	@Test
	void testShowCloseViewStack() {
		CTabFolder folder = createTestTabFolder(false);
		CTabFolder folder2 = createFolder(folder.getShell());

		WidgetElement.setCSSClass(folder2, "viewStack");
		CSSEngine engine = css.createEngine("""
			CTabItem { show-close: false }\
			CTabItem:selected { show-close: true }\
			CTabFolder.viewStack CTabItem { show-close: false }\
			CTabFolder.viewStack CTabItem.selected { show-close: true }""");
		engine.applyStyles(folder.getShell(), true);

		folder.getShell().open();
		folder.setSelection(0);

		spinEventLoop();

		assertNotNull(folder.getSelection());
		assertNull(folder2.getSelection());

		for (CTabItem item : folder.getItems()) {
			if (item == folder.getSelection()) {
				assertTrue(item.getShowClose());
			} else {
				assertFalse(item.getShowClose());
			}
		}

		for (CTabItem item : folder2.getItems()) {
			assertFalse(item.getShowClose());
		}

		folder2.setSelection(0);
		spinEventLoop();

		for (int i = 0; i < folder2.getItemCount(); i++) {
			CTabItem item = folder.getItem(i);
			if (item == folder.getSelection()) {
				assertTrue(item.getShowClose());
			} else {
				assertFalse(item.getShowClose());
			}
		}
	}

	@Test
	void testBackground() {
		CTabFolder folder = createTestTabFolder(false);
		RGB originalFolderBg = folder.getBackground().getRGB();

		CSSEngine engine = css.createEngine("CTabItem { background-color: #0000ff }");
		engine.applyStyles(folder.getShell(), true);

		assertEquals(originalFolderBg, folder.getBackground().getRGB());
		for (CTabItem item : folder.getItems()) {
			assertNotNull(item.getBackground());
			assertEquals(new RGB(0, 0, 255), item.getBackground().getRGB());
			assertEquals("#0000ff", engine.retrieveCSSProperty(item, "background-color", null));
		}
	}

	@Test
	void testBackground2() {
		CTabFolder folder = createTestTabFolder(false);
		RGB preStyledFolderBackground = folder.getBackground().getRGB();
		RGB preStyledSelectionBackground = folder.getSelectionBackground().getRGB();

		RGB rgb = new RGB(0, 0, 255);
		String colour = "#0000ff";

		// we want to make sure we pick a unique colour so that we actually test that the selection's colour has not changed
		if (rgb.equals(preStyledSelectionBackground)) {
			rgb = new RGB(0, 255, 0);
			colour = "#00ff00";
		}

		CSSEngine engine = css.createEngine("CTabItem { background-color: " + colour + " }");
		engine.applyStyles(folder, true);

		assertEquals(preStyledFolderBackground, folder.getBackground().getRGB());
		assertEquals(preStyledSelectionBackground, folder.getSelectionBackground().getRGB());

		for (CTabItem item : folder.getItems()) {
			assertNotNull(item.getBackground());
			assertEquals(rgb, item.getBackground().getRGB());
			assertNull(item.getSelectionBackground());
			assertEquals(colour, engine.retrieveCSSProperty(item, "background-color", null));
		}
	}

	@Test
	void testSelectionBackground() {
		CTabFolder folder = createTestTabFolder(false);
		RGB originalSelectionBg = folder.getSelectionBackground().getRGB();

		CSSEngine engine = css.createEngine("CTabItem:selected { background-color: #00ff00 }");
		engine.applyStyles(folder.getShell(), true);

		assertEquals(originalSelectionBg, folder.getSelectionBackground().getRGB());
		for (CTabItem item : folder.getItems()) {
			assertNotNull(item.getSelectionBackground());
			assertEquals(new RGB(0, 255, 0), item.getSelectionBackground().getRGB());
			assertNull(item.getBackground());
			assertEquals("#00ff00", engine.retrieveCSSProperty(item, "background-color", "selected"));
		}
	}

	@Test
	void testDistinctPerItemBackgroundColorsInSameFolder() {
		CTabFolder folder = createTestTabFolder(false);
		RGB originalFolderBg = folder.getBackground().getRGB();
		RGB originalFolderSelBg = folder.getSelectionBackground().getRGB();

		CTabItem prodItem = folder.getItem(0);
		CTabItem devItem = folder.getItem(1);
		CTabItem defaultItem = folder.getItem(2);
		WidgetElement.setCSSClass(prodItem, "prod");
		WidgetElement.setCSSClass(devItem, "dev");

		CSSEngine engine = css.createEngine("""
				CTabItem.prod { background-color: #ffcccc; }
				CTabItem.prod:selected { background-color: #ff0000; }
				CTabItem.dev { background-color: #ccffcc; }
				CTabItem.dev:selected { background-color: #00ff00; }
				""");
		engine.applyStyles(folder.getShell(), true);

		assertEquals(originalFolderBg, folder.getBackground().getRGB());
		assertEquals(originalFolderSelBg, folder.getSelectionBackground().getRGB());

		assertEquals(new RGB(255, 204, 204), prodItem.getBackground().getRGB());
		assertEquals(new RGB(255, 0, 0), prodItem.getSelectionBackground().getRGB());
		assertEquals("#ffcccc", engine.retrieveCSSProperty(prodItem, "background-color", null));
		assertEquals("#ff0000", engine.retrieveCSSProperty(prodItem, "background-color", "selected"));

		assertEquals(new RGB(204, 255, 204), devItem.getBackground().getRGB());
		assertEquals(new RGB(0, 255, 0), devItem.getSelectionBackground().getRGB());
		assertEquals("#ccffcc", engine.retrieveCSSProperty(devItem, "background-color", null));
		assertEquals("#00ff00", engine.retrieveCSSProperty(devItem, "background-color", "selected"));

		assertNull(defaultItem.getBackground());
		assertNull(defaultItem.getSelectionBackground());
		// Retrieval falls back to the parent folder when the item has no own color
		assertEquals(engine.retrieveCSSProperty(folder, "background-color", null),
				engine.retrieveCSSProperty(defaultItem, "background-color", null));
	}

	@Test
	void testResetClearsCssBackgroundAndPreservesProgrammaticBackground() {
		CTabFolder folder = createTestTabFolder(false);
		CTabItem cssItem = folder.getItem(0);
		CTabItem programmaticItem = folder.getItem(1);
		WidgetElement.setCSSClass(cssItem, "prod");

		Color programmaticBg = new Color(10, 20, 30);
		Color programmaticSelBg = new Color(40, 50, 60);
		try {
			programmaticItem.setBackground(programmaticBg);
			programmaticItem.setSelectionBackground(programmaticSelBg);

			CSSEngine engine = css.createEngine("""
					CTabItem.prod { background-color: #ffcccc; }
					CTabItem.prod:selected { background-color: #ff0000; }
					""");
			engine.applyStyles(folder.getShell(), true);

			assertEquals(new RGB(255, 204, 204), cssItem.getBackground().getRGB());
			assertEquals(new RGB(255, 0, 0), cssItem.getSelectionBackground().getRGB());
			assertEquals(programmaticBg.getRGB(), programmaticItem.getBackground().getRGB());
			assertEquals(programmaticSelBg.getRGB(), programmaticItem.getSelectionBackground().getRGB());

			((CTabItemElement) engine.getElement(cssItem)).reset();
			((CTabItemElement) engine.getElement(programmaticItem)).reset();

			assertNull(cssItem.getBackground());
			assertNull(cssItem.getSelectionBackground());
			assertEquals(programmaticBg.getRGB(), programmaticItem.getBackground().getRGB());
			assertEquals(programmaticSelBg.getRGB(), programmaticItem.getSelectionBackground().getRGB());
		} finally {
			programmaticBg.dispose();
			programmaticSelBg.dispose();
		}
	}

	@Test
	void testForeground() {
		CTabFolder folder = createTestTabFolder(false);
		RGB originalFolderFg = folder.getForeground().getRGB();

		CSSEngine engine = css.createEngine("CTabItem { color: #0000ff }");
		engine.applyStyles(folder.getShell(), true);

		assertEquals(originalFolderFg, folder.getForeground().getRGB());
		for (CTabItem item : folder.getItems()) {
			assertEquals(new RGB(0, 0, 255), item.getForeground().getRGB());
			assertEquals("#0000ff", engine.retrieveCSSProperty(item, "color", null));
		}
	}

	@Test
	void testForeground2() {
		CTabFolder folder = createTestTabFolder(false);
		RGB preStyledFolderForeground = folder.getForeground().getRGB();
		RGB preStyledSelectionForeground = folder.getSelectionForeground().getRGB();

		RGB rgb = new RGB(0, 0, 255);
		String colour = "#0000ff";

		// we want to make sure we pick a unique colour so that we actually test
		// that the selection's colour has not changed
		if (rgb.equals(preStyledSelectionForeground)) {
			rgb = new RGB(0, 255, 0);
			colour = "#00ff00";
		}

		CSSEngine engine = css.createEngine("CTabItem { color: " + colour + " }");
		engine.applyStyles(folder, true);

		assertEquals(preStyledFolderForeground, folder.getForeground().getRGB());
		assertEquals(preStyledSelectionForeground, folder.getSelectionForeground().getRGB());

		for (CTabItem item : folder.getItems()) {
			assertEquals(rgb, item.getForeground().getRGB());
			assertEquals(preStyledSelectionForeground, item.getSelectionForeground().getRGB());
			assertEquals(colour, engine.retrieveCSSProperty(item, "color", null));
		}
	}

	@Test
	void testSelectionForeground() {
		CTabFolder folder = createTestTabFolder(false);
		RGB originalFolderFg = folder.getForeground().getRGB();
		RGB originalSelectionFg = folder.getSelectionForeground().getRGB();

		CSSEngine engine = css.createEngine("CTabItem:selected { color: #00ff00 }");
		engine.applyStyles(folder.getShell(), true);

		assertEquals(originalSelectionFg, folder.getSelectionForeground().getRGB());
		for (CTabItem item : folder.getItems()) {
			assertEquals(new RGB(0, 255, 0), item.getSelectionForeground().getRGB());
			assertEquals(originalFolderFg, item.getForeground().getRGB());
			assertEquals("#00ff00", engine.retrieveCSSProperty(item, "color", "selected"));
		}
	}

	@Test
	void testDistinctPerItemForegroundColorsInSameFolder() {
		CTabFolder folder = createTestTabFolder(false);
		RGB originalFolderFg = folder.getForeground().getRGB();
		RGB originalFolderSelFg = folder.getSelectionForeground().getRGB();

		CTabItem busyItem = folder.getItem(0);
		CTabItem accentItem = folder.getItem(1);
		CTabItem defaultItem = folder.getItem(2);
		WidgetElement.setCSSClass(busyItem, "busy");
		WidgetElement.setCSSClass(accentItem, "accent");

		CSSEngine engine = css.createEngine("""
				CTabItem.busy { color: #888888; }
				CTabItem.busy:selected { color: #aaaaaa; }
				CTabItem.accent { color: #ff0000; }
				CTabItem.accent:selected { color: #00ff00; }
				""");
		engine.applyStyles(folder.getShell(), true);

		assertEquals(originalFolderFg, folder.getForeground().getRGB());
		assertEquals(originalFolderSelFg, folder.getSelectionForeground().getRGB());

		assertEquals(new RGB(0x88, 0x88, 0x88), busyItem.getForeground().getRGB());
		assertEquals(new RGB(0xaa, 0xaa, 0xaa), busyItem.getSelectionForeground().getRGB());
		assertEquals("#888888", engine.retrieveCSSProperty(busyItem, "color", null));
		assertEquals("#aaaaaa", engine.retrieveCSSProperty(busyItem, "color", "selected"));

		assertEquals(new RGB(255, 0, 0), accentItem.getForeground().getRGB());
		assertEquals(new RGB(0, 255, 0), accentItem.getSelectionForeground().getRGB());
		assertEquals("#ff0000", engine.retrieveCSSProperty(accentItem, "color", null));
		assertEquals("#00ff00", engine.retrieveCSSProperty(accentItem, "color", "selected"));

		assertEquals(originalFolderFg, defaultItem.getForeground().getRGB());
		assertEquals(originalFolderSelFg, defaultItem.getSelectionForeground().getRGB());
	}

	@Test
	void testResetClearsCssForegroundAndPreservesProgrammaticForeground() {
		CTabFolder folder = createTestTabFolder(false);
		RGB originalFolderFg = folder.getForeground().getRGB();
		RGB originalFolderSelFg = folder.getSelectionForeground().getRGB();
		CTabItem cssItem = folder.getItem(0);
		CTabItem programmaticItem = folder.getItem(1);
		WidgetElement.setCSSClass(cssItem, "accent");

		Color programmaticFg = new Color(10, 20, 30);
		Color programmaticSelFg = new Color(40, 50, 60);
		try {
			programmaticItem.setForeground(programmaticFg);
			programmaticItem.setSelectionForeground(programmaticSelFg);

			CSSEngine engine = css.createEngine("""
					CTabItem.accent { color: #ff0000; }
					CTabItem.accent:selected { color: #00ff00; }
					""");
			engine.applyStyles(folder.getShell(), true);

			assertEquals(new RGB(255, 0, 0), cssItem.getForeground().getRGB());
			assertEquals(new RGB(0, 255, 0), cssItem.getSelectionForeground().getRGB());
			assertEquals(programmaticFg.getRGB(), programmaticItem.getForeground().getRGB());
			assertEquals(programmaticSelFg.getRGB(), programmaticItem.getSelectionForeground().getRGB());

			((CTabItemElement) engine.getElement(cssItem)).reset();
			((CTabItemElement) engine.getElement(programmaticItem)).reset();

			assertEquals(originalFolderFg, cssItem.getForeground().getRGB());
			assertEquals(originalFolderSelFg, cssItem.getSelectionForeground().getRGB());
			assertEquals(programmaticFg.getRGB(), programmaticItem.getForeground().getRGB());
			assertEquals(programmaticSelFg.getRGB(), programmaticItem.getSelectionForeground().getRGB());
		} finally {
			programmaticFg.dispose();
			programmaticSelFg.dispose();
		}
	}

	@Test
	void testParent() {
		CTabFolder folder = createTestTabFolder("CTabItem:selected { color: #00ff00 }", false);
		CSSEngine engine = css.getEngine();
		for (CTabItem item : folder.getItems()) {
			CTabItemElement element = (CTabItemElement) engine.getElement(item);
			assertNotNull(element.getParentNode());
		}
	}
}
