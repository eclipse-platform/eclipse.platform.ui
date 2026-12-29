/*******************************************************************************
 * Copyright (c) 2008, 2014 IBM Corporation and others.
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
 *      Remy Chi Jian Suen <remy.suen@gmail.com> - bug 137650
 *      Thibault Le Ouay <thibaultleouay@gmail.com> - Bug 443094
 *******************************************************************************/
package org.eclipse.e4.ui.tests.css.swt;

import static org.eclipse.e4.ui.tests.css.swt.CssSwtEngine.BLUE;
import static org.eclipse.e4.ui.tests.css.swt.CssSwtEngine.RED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.io.IOException;
import java.io.StringReader;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

public class ButtonTest {

	@RegisterExtension
	CssSwtEngine css = new CssSwtEngine();

	protected Button createTestButton(String styleSheet, int buttonStyle) {
		Display display = css.getDisplay();
		CSSEngine engine = css.createEngine(styleSheet);

		// Create widgets
		Shell shell = new Shell(display, SWT.SHELL_TRIM);
		FillLayout layout = new FillLayout();
		shell.setLayout(layout);

		Composite panel = new Composite(shell, SWT.NONE);
		panel.setLayout(new FillLayout());

		Button buttonToTest = new Button(panel, buttonStyle);
		buttonToTest.setText("Some button text");

		// Apply styles
		engine.applyStyles(shell, true);

		shell.pack();
		return buttonToTest;
	}

	@Test
	void testColor() {
		Button buttonToTest = createTestButton("Button { background-color: #FF0000; color: #0000FF }", SWT.CHECK);
		assertEquals(RED, buttonToTest.getBackground().getRGB());
		assertEquals(BLUE, buttonToTest.getForeground().getRGB());
	}

	@Test
	void testASpecificColor() {
		// #054169 maps to RGB Decimal 5, 65, 105 see https://www.colorhexa.com/054169
		var RGB_SPECIAL = new RGB(5, 65, 105);
		Button buttonToTest = createTestButton("Button { background-color: #054169; color: #054169; }", SWT.PUSH);
		assertEquals(RGB_SPECIAL, buttonToTest.getBackground().getRGB());
		assertEquals(RGB_SPECIAL, buttonToTest.getForeground().getRGB());
	}

	@Test
	void testFontRegular() {
		Button buttonToTest = createTestButton("Button { font: Verdana 16pt }", SWT.CHECK);
		assertEquals(1, buttonToTest.getFont().getFontData().length);
		FontData fontData = buttonToTest.getFont().getFontData()[0];
		assertEquals("Verdana", fontData.getName());
		assertEquals(16, fontData.getHeight());
		assertEquals(SWT.NORMAL, fontData.getStyle());
	}

	@Test
	void testFontBold() {
		Button buttonToTest = createTestButton("Button { font: Arial 12pt; font-weight: bold }", SWT.CHECK);
		assertEquals(1, buttonToTest.getFont().getFontData().length);
		FontData fontData = buttonToTest.getFont().getFontData()[0];
		assertEquals("Arial", fontData.getName());
		assertEquals(12, fontData.getHeight());
		assertEquals(SWT.BOLD, fontData.getStyle());
	}

	@Test
	void testFontItalic() {
		Button buttonToTest = createTestButton("Button { font-style: italic }", SWT.CHECK);
		assertEquals(1, buttonToTest.getFont().getFontData().length);
		FontData fontData = buttonToTest.getFont().getFontData()[0];
		assertEquals(SWT.ITALIC, fontData.getStyle());
	}

	@Disabled
	@Test
	void testSelectedPseudo() {
		Button buttonToTest = createTestButton("Button { color: #FF0000; }\n" + "Button:selected { color: #0000FF; }",
				SWT.CHECK);
		assertEquals(RED, buttonToTest.getForeground().getRGB());
		buttonToTest.setSelection(true);
		css.getEngine().applyStyles(buttonToTest.getShell(), true);
		assertEquals(BLUE, buttonToTest.getForeground().getRGB());
	}

	@Test
	void testAlignment() {
		Button buttonToTest = createTestButton("Button { swt-alignment: right; }", SWT.CHECK);
		assertEquals(SWT.RIGHT, buttonToTest.getAlignment());

		buttonToTest = createTestButton("Button { swt-alignment: left; }", SWT.CHECK);
		assertEquals(SWT.LEFT, buttonToTest.getAlignment());

		buttonToTest = createTestButton("Button { swt-alignment: center; }", SWT.CHECK);
		assertEquals(SWT.CENTER, buttonToTest.getAlignment());
	}

	@Test
	void testAlignment2() {
		Button buttonToTest = createTestButton("Button { swt-alignment: trail; }", SWT.CHECK);
		assertEquals(SWT.TRAIL, buttonToTest.getAlignment());

		buttonToTest = createTestButton("Button { swt-alignment: lead; }", SWT.CHECK);
		assertEquals(SWT.LEAD, buttonToTest.getAlignment());
	}

	@Test
	void testArrowAlignment() {
		Button buttonToTest = createTestButton("Button { swt-alignment: up; }", SWT.ARROW);
		assertEquals(SWT.UP, buttonToTest.getAlignment());

		buttonToTest = createTestButton("Button { swt-alignment: down; }", SWT.ARROW);
		assertEquals(SWT.DOWN, buttonToTest.getAlignment());

		buttonToTest = createTestButton("Button { swt-alignment: left; }", SWT.ARROW);
		assertEquals(SWT.LEFT, buttonToTest.getAlignment());

		buttonToTest = createTestButton("Button { swt-alignment: right; }", SWT.ARROW);
		assertEquals(SWT.RIGHT, buttonToTest.getAlignment());
	}

	@Test
	void ensurePseudoAttributeAllowsToSelectionPushButton() {
		Button buttonToTest = createTestButton("Button[style~='SWT.CHECK'] { background-color: #FF0000; color: #0000FF }", SWT.CHECK);

		assertEquals(RED, buttonToTest.getBackground().getRGB());
		assertEquals(BLUE, buttonToTest.getForeground().getRGB());

		Button unStyledButton = createTestButton(
				"Button[style~='SWT.PUSH'] { background-color: #FF0000; color: #0000FF }", SWT.CHECK);

		assertNotEquals(RED, unStyledButton.getBackground().getRGB());
		assertNotEquals(BLUE, unStyledButton.getForeground().getRGB());

	}

	@Test
	void testAlignmentResetKeepsProgrammaticValue() throws IOException {
		Button buttonToTest = createTestButton("", SWT.CHECK);
		buttonToTest.setAlignment(SWT.CENTER);
		css.getEngine().parseStyleSheet(new StringReader("Button { swt-alignment: right }"));
		css.getEngine().applyStyles(buttonToTest, false);
		assertEquals(SWT.RIGHT, buttonToTest.getAlignment());

		css.getEngine().reset();

		assertEquals(SWT.CENTER, buttonToTest.getAlignment());
	}

	@Test
	void testUnsupportedAlignmentIsNotRestored() {
		Button buttonToTest = createTestButton("Button { swt-alignment: justify }", SWT.CHECK);
		assertEquals(SWT.LEFT, buttonToTest.getAlignment());
		buttonToTest.setAlignment(SWT.CENTER);

		css.getEngine().reset();

		assertEquals(SWT.CENTER, buttonToTest.getAlignment());
	}
}
