/*******************************************************************************
 * Copyright (c) 2008, 2015 IBM Corporation and others.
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
 *     Thibault Le Ouay <thibaultleouay@gmail.com> - Bug 443094
 *     Andrey Loskutov <loskutov@gmx.de> - Bug 388476
 *******************************************************************************/
package org.eclipse.e4.ui.tests.css.swt;

import static org.eclipse.e4.ui.tests.css.swt.CssSwtEngine.BLUE;
import static org.eclipse.e4.ui.tests.css.swt.CssSwtEngine.GREEN;
import static org.eclipse.e4.ui.tests.css.swt.CssSwtEngine.RED;
import static org.eclipse.e4.ui.tests.css.swt.CssSwtEngine.WHITE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.StringReader;
import java.util.Arrays;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.dom.WidgetElement;
import org.eclipse.e4.ui.css.swt.engine.CSSSWTEngineImpl;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.ToolBar;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

public class CTabFolderTest {

	@RegisterExtension
	CssSwtEngine css = new CssSwtEngine();

	// stays attached to the shared display as a skin listener, so the tests share one
	private static CSSEngine lazyEngine;

	protected CTabFolder createTestCTabFolder(String styleSheet) {
		Display display = css.getDisplay();
		CSSEngine engine = css.createEngine(styleSheet);

		// Create widgets
		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		FillLayout layout = new FillLayout();
		shell.setLayout(layout);
		Composite panel = new Composite(shell, SWT.NONE);
		panel.setLayout(new FillLayout());

		CTabFolder folderToTest = new CTabFolder(panel, SWT.NONE);
		CTabItem tab1 = new CTabItem(folderToTest, SWT.NONE);
		tab1.setText("A TAB ITEM");

		engine.applyStyles(shell, true);

		shell.pack();
		return folderToTest;
	}

	protected ToolBar[] createTestToolBars(String styleSheet) {

		Display display = css.getDisplay();
		CSSEngine engine = css.createEngine(styleSheet);

		// Create widgets
		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		FillLayout layout = new FillLayout();
		shell.setLayout(layout);
		Composite panel = new Composite(shell, SWT.NONE);
		panel.setLayout(new FillLayout());

		CTabFolder folderA = new CTabFolder(panel, SWT.NONE);
		CTabItem tabA = new CTabItem(folderA, SWT.NONE);
		tabA.setText("FolderA TAB ITEM");
		ToolBar toolbarA = new ToolBar(folderA,  SWT.FLAT | SWT.HORIZONTAL);
		folderA.setTopRight(toolbarA);

		CTabFolder folderB = new CTabFolder(panel, SWT.NONE);
		CTabItem tabB = new CTabItem(folderB, SWT.NONE);
		tabB.setText("FolderB TAB ITEM");
		ToolBar toolbarB = new ToolBar(folderB,  SWT.FLAT | SWT.HORIZONTAL);
		folderB.setTopRight(toolbarB);

		//One toolbar on its own, no CTabFolder parent
		ToolBar toolbarC = new ToolBar(panel,  SWT.FLAT | SWT.HORIZONTAL);

		engine.applyStyles(shell, true);
		return new ToolBar[] {toolbarA, toolbarB, toolbarC};
	}

	protected Shell createShell(String styleSheet) {
		Display display = css.getDisplay();
		CSSEngine engine = css.createEngine(styleSheet);

		// Create widgets
		Shell shell = new Shell(display, SWT.NONE);

		engine.applyStyles(shell, true);

		shell.pack();
		return shell;
	}

	protected Label createLabelInCTabFolder(String styleSheet) {
		Display display = css.getDisplay();
		CSSEngine engine = css.createEngine(styleSheet);

		// Create widgets
		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		FillLayout layout = new FillLayout();
		shell.setLayout(layout);
		Composite panel = new Composite(shell, SWT.NONE);
		panel.setLayout(new FillLayout());

		CTabFolder folderToTest = new CTabFolder(panel, SWT.NONE);
		CTabItem tab1 = new CTabItem(folderToTest, SWT.NONE);
		tab1.setText("A TAB ITEM");
		Composite composite = new Composite(folderToTest, SWT.BORDER);
		composite.setLayout(new FillLayout());
		Label labelToTest = new Label(composite, SWT.BORDER);
		labelToTest.setText("Text for item ");
		tab1.setControl(composite);
		// setSelection is required to process via the CSS engine the children of
		// CTabItem
		folderToTest.setSelection(0);

		engine.applyStyles(shell, true);

		shell.pack();
		return labelToTest;
	}

	@Test
	void testBackgroundColor() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { background-color: #0000FF }");
		assertEquals(BLUE, folderToTest.getBackground().getRGB());
	}

	@Test
	void testTextColor() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { color: #0000FF }");
		assertEquals(BLUE, folderToTest.getForeground().getRGB());
	}

	//See GradientTest for testing background gradient

	@Test
	void testFontRegular() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { font: Verdana 16pt }");
		assertEquals(1, folderToTest.getFont().getFontData().length);
		FontData fontData = folderToTest.getFont().getFontData()[0];
		assertEquals("Verdana", fontData.getName());
		assertEquals(16, fontData.getHeight());
		assertEquals(SWT.NORMAL, fontData.getStyle());
	}

	@Test
	void testFontBold() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { font: Arial 12pt; font-weight: bold }");
		assertEquals(1, folderToTest.getFont().getFontData().length);
		FontData fontData = folderToTest.getFont().getFontData()[0];
		assertEquals("Arial", fontData.getName());
		assertEquals(12, fontData.getHeight());
		assertEquals(SWT.BOLD, fontData.getStyle());
	}

	@Test
	void testFontItalic() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { font: Arial 12pt; font-style: italic }");
		assertEquals(1, folderToTest.getFont().getFontData().length);
		FontData fontData = folderToTest.getFont().getFontData()[0];
		assertEquals("Arial", fontData.getName());
		assertEquals(12, fontData.getHeight());
		assertEquals(SWT.ITALIC, fontData.getStyle());
	}

	@Test
	void testBorderVisible() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { border-visible: true}");
		assertEquals(true, folderToTest.getBorderVisible());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "border-visible", null));
		folderToTest.getShell().close();
		folderToTest = createTestCTabFolder("CTabFolder { border-visible: false}");
		assertEquals(false, folderToTest.getBorderVisible());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "border-visible", null));
	}
	@Test
	void testSimple() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-simple: true}");
		assertEquals(true, folderToTest.getSimple());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-simple", null));
		folderToTest.getShell().close();
		folderToTest = createTestCTabFolder("CTabFolder { swt-simple: false}");
		// Curved tabs are no longer supported, so getSimple() always returns true
		assertEquals(true, folderToTest.getSimple());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-simple", null));
	}

	@Test
	void testMaximizeVisible() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-maximize-visible: true}");
		assertEquals(true, folderToTest.getMaximizeVisible());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-maximize-visible", null));
		folderToTest.getShell().close();
		folderToTest = createTestCTabFolder("CTabFolder { swt-maximize-visible: false}");
		assertEquals(false, folderToTest.getMaximizeVisible());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "swt-maximize-visible", null));
	}

	@Test
	void testMinimizeVisible() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-minimize-visible: true}");
		assertEquals(true, folderToTest.getMinimizeVisible());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-minimize-visible", null));
		folderToTest.getShell().close();
		folderToTest = createTestCTabFolder("CTabFolder { swt-minimize-visible: false}");
		assertEquals(false, folderToTest.getMinimizeVisible());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "swt-minimize-visible", null));
	}

	@Test
	void testMaximized() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-maximized: true}");
		assertEquals(true, folderToTest.getMaximized());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-maximized", null));
		folderToTest = createTestCTabFolder("CTabFolder { swt-maximized: false}");
		assertEquals(false, folderToTest.getMaximized());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "swt-maximized", null));
	}

	@Test
	void testMinimized() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-minimized: true}");
		assertEquals(true, folderToTest.getMinimized());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-minimized", null));
		folderToTest = createTestCTabFolder("CTabFolder { swt-minimized: false}");
		assertEquals(false, folderToTest.getMinimized());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "swt-minimized", null));
	}

	@Test
	void testTabHeight() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-tab-height: 30px }");
		assertEquals(30, folderToTest.getTabHeight());
		folderToTest = createTestCTabFolder("CTabFolder { swt-tab-height: 40px }");
		assertEquals(40, folderToTest.getTabHeight());

		//negative test to ensure we don't try to interpret a list
		folderToTest = createTestCTabFolder("CTabFolder { swt-tab-height: 40px 50px }");
		assertNotSame(40, folderToTest.getTabHeight());
		assertNotSame(50, folderToTest.getTabHeight());

		//negative test for ambiguous unit value
		folderToTest = createTestCTabFolder("CTabFolder { swt-tab-height: 40 }");
		assertNotSame(40, folderToTest.getTabHeight());

	}

	@Test
	void testSingle() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-single: true}");
		assertEquals(true, folderToTest.getSingle());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-single", null));
		folderToTest = createTestCTabFolder("CTabFolder { swt-single: false}");
		assertEquals(false, folderToTest.getSingle());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "swt-single", null));
	}

	@Test
	void testUnselectedCloseVisible() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-unselected-close-visible: true}");
		assertEquals(true, folderToTest.getUnselectedCloseVisible());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-unselected-close-visible", null));
		folderToTest = createTestCTabFolder("CTabFolder { swt-unselected-close-visible: false}");
		assertEquals(false, folderToTest.getUnselectedCloseVisible());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "swt-unselected-close-visible", null));
	}

	@Test
	void testUnselectedImageVisible() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-unselected-image-visible: true}");
		assertEquals(true, folderToTest.getUnselectedImageVisible());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-unselected-image-visible", null));
		folderToTest = createTestCTabFolder("CTabFolder { swt-unselected-image-visible: false}");
		assertEquals(false, folderToTest.getUnselectedImageVisible());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "swt-unselected-image-visible", null));
	}

	@Test
	void testRetrievePropertyNull() {
		Shell shell = createShell("Shell {color:red}");
		assertEquals(null, css.getEngine().retrieveCSSProperty(shell, "border-visible", null));
		assertEquals(null, css.getEngine().retrieveCSSProperty(shell, "swt-maximized", null));
		assertEquals(null, css.getEngine().retrieveCSSProperty(shell, "swt-maximize-visible", null));
		assertEquals(null, css.getEngine().retrieveCSSProperty(shell, "swt-minimize-visible", null));
		assertEquals(null, css.getEngine().retrieveCSSProperty(shell, "swt-simple", null));
		assertEquals(null, css.getEngine().retrieveCSSProperty(shell, "swt-single", null));
		assertEquals(null, css.getEngine().retrieveCSSProperty(shell, "swt-unselected-close-visible", null));
		assertEquals(null, css.getEngine().retrieveCSSProperty(shell, "swt-unselected-image-visible", null));
	}

	@Test
	void testTopRightAsDescendentChild() {
		ToolBar[] toolBars = createTestToolBars(
				"""
					CTabFolder.special ToolBar { background: #FF0000}
					CTabFolder ToolBar { background: #00FF00}
					CTabFolder.extraordinary ToolBar { background: #FFFFFF}
					ToolBar { background: #0000FF}""");

		ToolBar barA = toolBars[0];
		ToolBar barB = toolBars[1];
		ToolBar barC = toolBars[2];

		WidgetElement.setCSSClass(barA.getParent(), "special");
		css.getEngine().applyStyles(barA.getShell(), true);

		assertEquals(RED, barA.getBackground().getRGB());
		assertEquals(GREEN, barB.getBackground().getRGB());
		assertEquals(BLUE, barC.getBackground().getRGB());

		WidgetElement.setCSSClass(barA.getParent(), "extraordinary");
		css.getEngine().applyStyles(barA.getShell(), true);

		assertEquals(WHITE, barA.getBackground().getRGB());
	}

	@Test
	void testStyleLabelChildInCTabFolder() {
		Label labelToTest = createLabelInCTabFolder("Label { background-color: #0000FF; }\n");
		assertEquals(BLUE, labelToTest.getBackground().getRGB());
	}

	@Test
	void testSelectedImageVisible() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-selected-image-visible: true}");
		assertEquals(true, folderToTest.getSelectedImageVisible());
		assertEquals("true", css.getEngine().retrieveCSSProperty(folderToTest, "swt-selected-image-visible", null));
		folderToTest = createTestCTabFolder("CTabFolder { swt-selected-image-visible: false}");
		assertEquals(false, folderToTest.getSelectedImageVisible());
		assertEquals("false", css.getEngine().retrieveCSSProperty(folderToTest, "swt-selected-image-visible", null));
	}

	@Test
	void testMinimumCharacters() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-tab-text-minimum-characters: 1}");
		assertEquals(1, folderToTest.getMinimumCharacters());
		assertEquals("1", css.getEngine().retrieveCSSProperty(folderToTest, "swt-tab-text-minimum-characters", null));
		folderToTest = createTestCTabFolder("CTabFolder { swt-tab-text-minimum-characters: 1.2}");
		assertEquals(1, folderToTest.getMinimumCharacters());
		assertEquals("1", css.getEngine().retrieveCSSProperty(folderToTest, "swt-tab-text-minimum-characters", null));
	}

	@Test
	void testPageSelectedProgrammaticallyAfterSkinningIsStyled() throws IOException {
		Display display = css.getDisplay();
		ensureLazyEngine(display);

		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());
		CTabFolder folderToTest = new CTabFolder(shell, SWT.NONE);
		CTabItem tab1 = new CTabItem(folderToTest, SWT.NONE);
		tab1.setText("A TAB ITEM");
		// nothing is selected yet, so the page is hidden and the CTabFolder does
		// not expose it to the engine
		Composite page = newPage(folderToTest);
		tab1.setControl(page);
		spinEventLoop(display);
		assertNotEquals(RED, page.getBackground().getRGB());

		// a programmatic selection sends no selection event, so only the page
		// becoming visible can trigger its styling
		folderToTest.setSelection(0);
		spinEventLoop(display);

		assertEquals(RED, page.getBackground().getRGB());
	}

	@Test
	void testPresizedPageAttachedToSelectedTabIsStyled() throws IOException {
		Display display = css.getDisplay();
		ensureLazyEngine(display);

		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());
		CTabFolder folderToTest = new CTabFolder(shell, SWT.NONE);
		CTabItem tab1 = new CTabItem(folderToTest, SWT.NONE);
		tab1.setText("A TAB ITEM");
		folderToTest.setSelection(0);
		shell.setSize(400, 300);
		shell.layout(true, true);

		// sized like the Search dialog's folder layout sizes every child, and
		// skinned before its tab holds it
		Composite page = newPage(folderToTest);
		page.setBounds(folderToTest.getClientArea());
		spinEventLoop(display);

		// neither the bounds nor the visibility change, so attaching sends no event
		tab1.setControl(page);
		spinEventLoop(display);

		assertEquals(RED, page.getBackground().getRGB());
	}

	@Test
	void testPageMovedToAnotherFolderIsStyledWhenItsTabIsSelected() throws IOException {
		Display display = css.getDisplay();
		ensureLazyEngine(display);

		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());
		CTabFolder first = new CTabFolder(shell, SWT.NONE);
		new CTabItem(first, SWT.NONE).setControl(newPage(first));
		CTabItem firstTab2 = new CTabItem(first, SWT.NONE);
		first.setSelection(0);
		CTabFolder second = new CTabFolder(shell, SWT.NONE);
		new CTabItem(second, SWT.NONE).setControl(newPage(second));
		CTabItem secondTab2 = new CTabItem(second, SWT.NONE);
		second.setSelection(0);
		shell.setSize(400, 300);
		shell.layout(true, true);

		Composite page = newPage(first);
		firstTab2.setControl(page);
		spinEventLoop(display); // skipped and watched in the first folder

		boolean moved = page.setParent(second);
		assumeTrue(moved, "reparenting is not supported");
		firstTab2.setControl(null);
		secondTab2.setControl(page);
		spinEventLoop(display); // skipped again, as the page of an unselected tab
		assertNotEquals(RED, page.getBackground().getRGB());

		second.setSelection(1);
		spinEventLoop(display);

		assertEquals(RED, page.getBackground().getRGB());
	}

	@Test
	void testTabToolBarsOfTheFolderAreNotStyled() {
		Display display = css.getDisplay();
		CSSEngine engine = css.createEngine("CTabFolder > ToolBar { background-color: #FF0000 }");

		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());
		CTabFolder folderToTest = new CTabFolder(shell, SWT.NONE);
		new CTabItem(folderToTest, SWT.NONE).setText("A TAB ITEM");
		folderToTest.setMinimizeVisible(true);
		folderToTest.setMaximizeVisible(true);
		spinEventLoop(display); // the folder creates its toolbars in a deferred update
		ToolBar[] tabToolBars = Arrays.stream(folderToTest.getChildren()).filter(ToolBar.class::isInstance)
				.toArray(ToolBar[]::new);
		assumeTrue(tabToolBars.length > 0, "the folder creates no tab toolbars");

		engine.applyStyles(shell, true);

		for (ToolBar toolBar : tabToolBars) {
			assertNotEquals(RED, toolBar.getBackground().getRGB());
		}
	}

	@Test
	void testPageOfUnselectedTabIsStyledOnlyWhenSelected() throws IOException {
		Display display = css.getDisplay();
		ensureLazyEngine(display);

		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		shell.setLayout(new FillLayout());
		CTabFolder folderToTest = new CTabFolder(shell, SWT.NONE);
		CTabItem tab1 = new CTabItem(folderToTest, SWT.NONE);
		tab1.setControl(newPage(folderToTest));
		CTabItem tab2 = new CTabItem(folderToTest, SWT.NONE);
		Composite page = newPage(folderToTest);
		tab2.setControl(page);
		folderToTest.setSelection(0);
		shell.setSize(400, 300);
		shell.layout(true, true);
		spinEventLoop(display);
		page.reskin(SWT.ALL); // a theme switch re-skins the page while its tab is still unselected
		spinEventLoop(display);
		assertNotEquals(RED, page.getBackground().getRGB());

		folderToTest.setSelection(1);
		spinEventLoop(display);

		assertEquals(RED, page.getBackground().getRGB());
	}

	private static void ensureLazyEngine(Display display) throws IOException {
		if (lazyEngine == null) {
			lazyEngine = new CSSSWTEngineImpl(display, true);
			// a class selector keeps this engine from styling the widgets of other tests
			lazyEngine.parseStyleSheet(new StringReader(".tabPage { background-color: #FF0000 }"));
		}
	}

	private static Composite newPage(CTabFolder folder) {
		Composite page = new Composite(folder, SWT.NONE);
		WidgetElement.setCSSClass(page, "tabPage");
		return page;
	}

	private static void spinEventLoop(Display display) {
		while (display.readAndDispatch()) {
			// deliver the pending skin and show events
		}
	}

	@Test
	void testBooleanPropertiesReset() {
		CTabFolder defaults = createTestCTabFolder("");
		boolean maximizeVisible = defaults.getMaximizeVisible();
		boolean minimizeVisible = defaults.getMinimizeVisible();
		boolean single = defaults.getSingle();
		boolean unselectedCloseVisible = defaults.getUnselectedCloseVisible();
		boolean borderVisible = defaults.getBorderVisible();
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-maximize-visible: " + !maximizeVisible
				+ "; swt-minimize-visible: " + !minimizeVisible + "; swt-single: "
				+ !single + "; swt-unselected-close-visible: " + !unselectedCloseVisible + "; border-visible: "
				+ !borderVisible + " }");
		assertEquals(!maximizeVisible, folderToTest.getMaximizeVisible());
		assertEquals(!minimizeVisible, folderToTest.getMinimizeVisible());
		assertEquals(!single, folderToTest.getSingle());
		assertEquals(!unselectedCloseVisible, folderToTest.getUnselectedCloseVisible());
		assertEquals(!borderVisible, folderToTest.getBorderVisible());

		css.getEngine().reset();

		assertEquals(maximizeVisible, folderToTest.getMaximizeVisible());
		assertEquals(minimizeVisible, folderToTest.getMinimizeVisible());
		assertEquals(single, folderToTest.getSingle());
		assertEquals(unselectedCloseVisible, folderToTest.getUnselectedCloseVisible());
		assertEquals(borderVisible, folderToTest.getBorderVisible());
	}

	@Test
	void testBooleanPropertyResetKeepsProgrammaticValue() throws IOException {
		CTabFolder folderToTest = createTestCTabFolder("");
		folderToTest.setMaximizeVisible(true);
		css.getEngine().parseStyleSheet(new StringReader("CTabFolder { swt-maximize-visible: false }"));
		css.getEngine().applyStyles(folderToTest, false);
		assertEquals(false, folderToTest.getMaximizeVisible());

		css.getEngine().reset();

		assertEquals(true, folderToTest.getMaximizeVisible());
	}

	@Test
	void testMaximizedStateIsNotReset() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-maximized: true }");
		assertEquals(true, folderToTest.getMaximized());

		css.getEngine().reset();

		assertEquals(true, folderToTest.getMaximized());
	}

	@Test
	void testTabHeightReset() {
		int defaultHeight = createTestCTabFolder("").getTabHeight();
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-tab-height: " + (defaultHeight + 20) + "px }");
		assertEquals(defaultHeight + 20, folderToTest.getTabHeight());

		css.getEngine().reset();
		spinEventLoop(folderToTest.getDisplay());

		assertEquals(defaultHeight, folderToTest.getTabHeight());
	}

	@Test
	void testTabPositionReset() {
		CTabFolder folderToTest = createTestCTabFolder("CTabFolder { swt-tab-position: bottom }");
		assertEquals(SWT.BOTTOM, folderToTest.getTabPosition());

		css.getEngine().reset();

		assertEquals(SWT.TOP, folderToTest.getTabPosition());
	}
}
