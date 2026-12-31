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

import java.util.List;

import org.eclipse.e4.ui.model.application.ui.basic.MBasicFactory;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.basic.MPartSashContainer;
import org.eclipse.e4.ui.model.application.ui.basic.MPartSashContainerElement;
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
	// fine-grained weights, so that rounding them does not hide a jump of the sash
	private static final String WEIGHT = "5000";

	private Shell shell;
	private Composite host;
	private Composite first;
	private Composite second;
	private boolean horizontal;
	private MPartSashContainer container;
	private SashLayout layout;

	private void createSashContainer(boolean isHorizontal) {
		createHost(isHorizontal);
		container = createContainer(isHorizontal, createPart(first), createPart(second));
		setLayout(SashLayout.DEFAULT_SASH_WIDTH);
	}

	/** Two halves separated by an outer sash, each of them split by its own sash. */
	private void createGrid(boolean isHorizontal, int sashWidth) {
		createHost(isHorizontal);
		container = createContainer(isHorizontal,
				createContainer(!isHorizontal, createPart(first), createPart(new Composite(host, SWT.NONE))),
				createContainer(!isHorizontal, createPart(second), createPart(new Composite(host, SWT.NONE))));
		setLayout(sashWidth);
	}

	private void createHost(boolean isHorizontal) {
		horizontal = isHorizontal;
		shell = new Shell(Display.getDefault());
		host = new Composite(shell, SWT.NONE);
		host.setBounds(0, 0, HOST_SIZE, HOST_SIZE);
		first = new Composite(host, SWT.NONE);
		second = new Composite(host, SWT.NONE);
	}

	private void setLayout(int sashWidth) {
		layout = new SashLayout(host, container);
		layout.setSashWidth(sashWidth);
		host.setLayout(layout);
		processDeferredLayout();
		host.layout(true);
	}

	private static MPartSashContainer createContainer(boolean isHorizontal, MPartSashContainerElement... children) {
		MPartSashContainer sashContainer = MBasicFactory.INSTANCE.createPartSashContainer();
		sashContainer.setHorizontal(isHorizontal);
		sashContainer.setContainerData(WEIGHT);
		sashContainer.setWidget(new Rectangle(0, 0, 0, 0));
		sashContainer.getChildren().addAll(List.of(children));
		return sashContainer;
	}

	private static MPart createPart(Composite widget) {
		MPart part = MBasicFactory.INSTANCE.createPart();
		part.setContainerData(WEIGHT);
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

	private int splitSashStart(Composite startOfHalf) {
		return horizontal ? startOfHalf.getSize().y : startOfHalf.getSize().x;
	}

	private void sendMouseEvent(int type, int position, int crossPosition) {
		Event event = new Event();
		event.button = 1;
		event.x = horizontal ? position : crossPosition;
		event.y = horizontal ? crossPosition : position;
		host.notifyListeners(type, event);
	}

	private void dragSash(int grabOffset, int distance) {
		dragDiagonally(sashStart() + grabOffset, CROSS_POSITION, distance);
	}

	private void dragDiagonally(int position, int crossPosition, int distance) {
		sendMouseEvent(SWT.MouseDown, position, crossPosition);
		sendMouseEvent(SWT.MouseMove, position + distance, crossPosition + distance);
		sendMouseEvent(SWT.MouseUp, position + distance, crossPosition + distance);
		processDeferredLayout();
	}

	private void processDeferredLayout() {
		// changing the width and dragging request a layout that runs with the event loop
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

	@Test
	public void testCrossingOfDefaultWidthMovesAllSashes() {
		createGrid(true, SashLayout.DEFAULT_SASH_WIDTH);
		assertCrossingMovesAllSashes();
	}

	@Test
	public void testWideCrossingOfColumnsMovesAllSashes() {
		createGrid(true, 16);
		assertCrossingMovesAllSashes();
	}

	@Test
	public void testWideCrossingOfRowsMovesAllSashes() {
		createGrid(false, 16);
		assertCrossingMovesAllSashes();
	}

	@Test
	public void testOnlyNearSashMovesBesideWideCrossingOfColumns() {
		createGrid(true, 8);
		assertOnlyNearSashMovesBesideCrossing();
	}

	@Test
	public void testOnlyNearSashMovesBesideWideCrossingOfRows() {
		createGrid(false, 8);
		assertOnlyNearSashMovesBesideCrossing();
	}

	private void assertCrossingMovesAllSashes() {
		for (int offset = 0; offset < layout.getSashWidth(); offset++) {
			assertDragInGridMoves(offset, true, true, true);
		}
	}

	private void assertOnlyNearSashMovesBesideCrossing() {
		assertDragInGridMoves(-6, false, true, false);
		assertDragInGridMoves(layout.getSashWidth() + 6, false, false, true);
	}

	/**
	 * @param grabOffset where to grab the sashes splitting the halves, relative to
	 *                   the start of the outer sash
	 */
	private void assertDragInGridMoves(int grabOffset, boolean outer, boolean inFirst, boolean inSecond) {
		resetGridWeights();
		int distance = 10;
		int outerStart = sashStart();
		int splitStart = splitSashStart(first);

		dragDiagonally(outerStart + grabOffset, splitStart + layout.getSashWidth() / 2, distance);

		String grabbed = "grabbed at offset " + grabOffset + " to the crossing: ";
		assertEquals(outerStart + (outer ? distance : 0), sashStart(), grabbed + "outer sash");
		assertEquals(splitStart + (inFirst ? distance : 0), splitSashStart(first), grabbed + "sash in the first half");
		assertEquals(splitStart + (inSecond ? distance : 0), splitSashStart(second),
				grabbed + "sash in the second half");
	}

	private void resetGridWeights() {
		for (MPartSashContainerElement half : container.getChildren()) {
			half.setContainerData(WEIGHT);
			((MPartSashContainer) half).getChildren().forEach(part -> part.setContainerData(WEIGHT));
		}
		host.layout(true);
	}
}
