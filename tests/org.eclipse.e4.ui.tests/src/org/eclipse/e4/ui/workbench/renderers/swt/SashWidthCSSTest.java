/*******************************************************************************
 * Copyright (c) 2026 Vector Informatik GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.e4.ui.workbench.renderers.swt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.IOException;
import java.io.StringReader;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.CSSSWTConstants;
import org.eclipse.e4.ui.css.swt.engine.CSSSWTEngineImpl;
import org.eclipse.e4.ui.model.application.ui.basic.MBasicFactory;
import org.eclipse.e4.ui.model.application.ui.basic.MPartSashContainer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class SashWidthCSSTest {

	private Shell shell;
	private Composite host;
	private SashLayout layout;
	private CSSEngine engine;

	@BeforeEach
	public void setUp() {
		shell = new Shell(Display.getDefault());
		host = new Composite(shell, SWT.NONE);
		host.setData(CSSSWTConstants.CSS_CLASS_NAME_KEY, "MPartSashContainer");
		MPartSashContainer container = MBasicFactory.INSTANCE.createPartSashContainer();
		layout = new SashLayout(host, container);
		host.setLayout(layout);
	}

	@AfterEach
	public void tearDown() {
		shell.dispose();
		if (engine != null) {
			engine.dispose();
		}
	}

	private void style(String styleSheet) throws IOException {
		engine = new CSSSWTEngineImpl(shell.getDisplay());
		engine.parseStyleSheet(new StringReader(styleSheet));
		engine.applyStyles(host, false);
	}

	@Test
	public void testSashWidthIsApplied() throws IOException {
		style("Composite.MPartSashContainer { swt-sash-width: 8px; }");
		assertEquals(8, layout.getSashWidth());
		assertEquals("8px", engine.retrieveCSSProperty(host, "swt-sash-width", null));
	}

	@Test
	public void testDefaultWithoutProperty() throws IOException {
		style("Composite.MPartSashContainer { background-color: #FF0000; }");
		assertEquals(SashLayout.DEFAULT_SASH_WIDTH, layout.getSashWidth());
	}

	@Test
	public void testOtherCompositesAreNotAffected() throws IOException {
		style("Composite.Other { swt-sash-width: 8px; }");
		assertEquals(SashLayout.DEFAULT_SASH_WIDTH, layout.getSashWidth());
	}

	@Test
	public void testOtherUnitsAreIgnored() throws IOException {
		style("Composite.MPartSashContainer { swt-sash-width: 2em; }");
		assertEquals(SashLayout.DEFAULT_SASH_WIDTH, layout.getSashWidth());
	}

	@Test
	public void testCompositeWithoutSashLayoutIsIgnored() throws IOException {
		host.setLayout(new FillLayout());
		style("Composite.MPartSashContainer { swt-sash-width: 8px; }");
		assertNull(engine.retrieveCSSProperty(host, "swt-sash-width", null));
	}
}
