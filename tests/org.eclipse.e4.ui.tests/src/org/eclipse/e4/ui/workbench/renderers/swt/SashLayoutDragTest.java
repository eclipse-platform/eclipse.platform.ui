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
import org.junit.jupiter.api.Test;

public class SashLayoutDragTest {

	private static final int HOST_SIZE = 400;
	private static final int CROSS_POSITION = HOST_SIZE / 2;

	private Shell shell;
	private Composite host;
	private Composite first;
	private boolean horizontal;

	private void createSashContainer(boolean isHorizontal) {
		horizontal = isHorizontal;
		shell = new Shell(Display.getDefault());
		host = new Composite(shell, SWT.NONE);
		host.setBounds(0, 0, HOST_SIZE, HOST_SIZE);
		first = new Composite(host, SWT.NONE);
		Composite second = new Composite(host, SWT.NONE);

		MPartSashContainer container = MBasicFactory.INSTANCE.createPartSashContainer();
		container.setHorizontal(isHorizontal);
		container.getChildren().add(createPart(first));
		container.getChildren().add(createPart(second));

		host.setLayout(new SashLayout(host, container));
		host.layout(true);
	}

	private static MPart createPart(Composite widget) {
		MPart part = MBasicFactory.INSTANCE.createPart();
		// fine-grained weights, so that rounding them does not hide a jump of the sash
		part.setContainerData("5000");
		part.setWidget(widget);
		return part;
	}

	@AfterEach
	public void tearDown() {
		if (shell != null) {
			shell.dispose();
		}
	}

	private int sashStart() {
		Rectangle bounds = first.getBounds();
		return horizontal ? bounds.x + bounds.width : bounds.y + bounds.height;
	}

	private void sendMouseEvent(int type, int position) {
		Event event = new Event();
		event.button = 1;
		event.x = horizontal ? position : CROSS_POSITION;
		event.y = horizontal ? CROSS_POSITION : position;
		host.notifyListeners(type, event);
	}

	private void dragSash(int grabOffset, int distance) {
		int grabPosition = sashStart() + grabOffset;
		sendMouseEvent(SWT.MouseDown, grabPosition);
		sendMouseEvent(SWT.MouseMove, grabPosition + distance);
		sendMouseEvent(SWT.MouseUp, grabPosition + distance);
		// except on Windows, dragging requests a layout that runs with the event loop
		Display display = host.getDisplay();
		while (display.readAndDispatch()) {
		}
	}

	@Test
	public void testSashGrabbedBeforeItKeepsGrabPoint() {
		createSashContainer(true);
		int sashStartBefore = sashStart();

		dragSash(-3, 10);

		assertEquals(sashStartBefore + 10, sashStart());
	}

	@Test
	public void testSashGrabbedBehindItKeepsGrabPoint() {
		createSashContainer(true);
		int sashStartBefore = sashStart();

		dragSash(7, 10);

		assertEquals(sashStartBefore + 10, sashStart());
	}

	@Test
	public void testVerticalSashKeepsGrabPoint() {
		createSashContainer(false);
		int sashStartBefore = sashStart();

		dragSash(7, 10);

		assertEquals(sashStartBefore + 10, sashStart());
	}
}
