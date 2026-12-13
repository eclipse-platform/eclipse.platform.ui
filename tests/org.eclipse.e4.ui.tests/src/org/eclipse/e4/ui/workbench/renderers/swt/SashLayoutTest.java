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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.e4.ui.model.application.ui.basic.MBasicFactory;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.basic.MPartSashContainer;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class SashLayoutTest {

	private static final int HOST_WIDTH = 400;
	private static final int HOST_HEIGHT = 200;

	private Shell shell;
	private Composite host;
	private Composite left;
	private Composite right;
	private MPart leftPart;
	private MPartSashContainer container;
	private SashLayout layout;

	@BeforeEach
	public void setUp() {
		shell = new Shell(Display.getDefault());
		host = new Composite(shell, SWT.NONE);
		host.setBounds(0, 0, HOST_WIDTH, HOST_HEIGHT);
		left = new Composite(host, SWT.NONE);
		right = new Composite(host, SWT.NONE);

		container = MBasicFactory.INSTANCE.createPartSashContainer();
		container.setHorizontal(true);
		leftPart = createPart(left);
		container.getChildren().add(leftPart);
		container.getChildren().add(createPart(right));

		layout = new SashLayout(host, container);
		host.setLayout(layout);
		host.layout(true);
	}

	private static MPart createPart(Composite widget) {
		MPart part = MBasicFactory.INSTANCE.createPart();
		part.setContainerData("50");
		part.setWidget(widget);
		return part;
	}

	@AfterEach
	public void tearDown() {
		shell.dispose();
	}

	private void processDeferredLayout() {
		// setSashWidth requests a layout that runs with the event loop, as after a theme change
		Display display = host.getDisplay();
		while (display.readAndDispatch()) {
		}
	}

	private int gapStart() {
		Rectangle leftBounds = left.getBounds();
		return leftBounds.x + leftBounds.width;
	}

	private int gapWidth() {
		return right.getBounds().x - gapStart();
	}

	private void sendMouseEvent(int type, int x, int y) {
		Event event = new Event();
		event.button = 1;
		event.x = x;
		event.y = y;
		host.notifyListeners(type, event);
	}

	@Test
	public void testDefaultSashWidth() {
		assertEquals(SashLayout.DEFAULT_SASH_WIDTH, layout.getSashWidth());
		assertEquals(SashLayout.DEFAULT_SASH_WIDTH, gapWidth());
	}

	@Test
	public void testChangedSashWidthWidensGap() {
		layout.setSashWidth(20);
		processDeferredLayout();

		assertEquals(20, gapWidth());
		assertEquals(HOST_WIDTH, right.getBounds().x + right.getBounds().width);
	}

	@Test
	public void testSashWidthIsAtLeastOne() {
		layout.setSashWidth(0);
		assertEquals(1, layout.getSashWidth());
	}

	@Test
	public void testWideSashIsHitOverItsFullWidth() {
		layout.setSashWidth(20);
		processDeferredLayout();
		int y = HOST_HEIGHT / 2;

		// beyond the hit tolerance of a sash of the default width
		sendMouseEvent(SWT.MouseMove, gapStart() + 15, y);
		assertEquals(host.getDisplay().getSystemCursor(SWT.CURSOR_SIZEWE), host.getCursor());

		sendMouseEvent(SWT.MouseMove, gapStart() + 40, y);
		assertEquals(host.getDisplay().getSystemCursor(SWT.CURSOR_ARROW), host.getCursor());
	}

	@Test
	public void testWideSashIsDraggable() {
		layout.setSashWidth(20);
		processDeferredLayout();
		int y = HOST_HEIGHT / 2;

		sendMouseEvent(SWT.MouseDown, gapStart() + 15, y);
		sendMouseEvent(SWT.MouseMove, HOST_WIDTH * 3 / 4, y);
		sendMouseEvent(SWT.MouseUp, HOST_WIDTH * 3 / 4, y);

		assertTrue(Integer.parseInt(leftPart.getContainerData()) > 50,
				"left part should have grown, but has weight " + leftPart.getContainerData());
	}

	@Test
	public void testReplacingLayoutKeepsSashWidth() {
		layout.setSashWidth(8);

		SashLayout replacement = new SashLayout(host, container);
		host.setLayout(replacement);
		processDeferredLayout();

		assertEquals(8, replacement.getSashWidth());
		assertEquals(8, gapWidth());
	}
}
