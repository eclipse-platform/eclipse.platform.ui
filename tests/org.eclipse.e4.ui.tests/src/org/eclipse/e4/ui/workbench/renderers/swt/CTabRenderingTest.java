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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import java.util.ArrayList;
import java.util.List;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.custom.CTabFolderRenderer;
import org.eclipse.swt.custom.CTabItem;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class CTabRenderingTest {

	private static final int WIDTH = 300;
	private static final int HEIGHT = 200;

	private Shell shell;
	private CTabFolder folder;
	private TestableCTabRendering renderer;
	private Color folderBackground;
	private Color selectedTabFill;

	@BeforeEach
	public void setUp() {
		Display display = Display.getDefault();
		folderBackground = display.getSystemColor(SWT.COLOR_BLUE);
		selectedTabFill = display.getSystemColor(SWT.COLOR_RED);

		shell = new Shell(display);
		folder = new CTabFolder(shell, SWT.NONE);
		folder.setBounds(0, 0, WIDTH, HEIGHT);
		folder.setBackground(folderBackground);
		renderer = new TestableCTabRendering(folder);
		folder.setRenderer(renderer);
		renderer.setSelectedTabFill(selectedTabFill);
		renderer.setDrawCustomTabContentBackground(true);
	}

	@AfterEach
	public void tearDown() {
		shell.dispose();
	}

	@Test
	public void testFolderWithoutTabsKeepsFolderBackgroundInContentArea() {
		assertEquals(folderBackground.getRGB(), paintAndGetContentAreaColor());
	}

	@Test
	public void testFolderWithTabsButNoSelectedTabKeepsFolderBackgroundInContentArea() {
		new CTabItem(folder, SWT.NONE).setText("Tab");
		assertEquals(-1, folder.getSelectionIndex());

		assertEquals(folderBackground.getRGB(), paintAndGetContentAreaColor());
	}

	@Test
	public void testFolderWithSelectedTabPaintsSelectedTabFillInContentArea() {
		new CTabItem(folder, SWT.NONE).setText("Tab");
		folder.setSelection(0);

		assertEquals(selectedTabFill.getRGB(), paintAndGetContentAreaColor());
	}

	@Test
	public void testMixedColoredAndDefaultTabsPaintPerItemColorsWithoutBleedingToContentArea() {
		Color unselectedFolderBg = new Color(220, 220, 220);
		Color itemBg = new Color(180, 230, 180);
		Color itemSelBg = new Color(240, 210, 110);
		Color keyline = new Color(90, 90, 90);
		try {
			renderer.setUnselectedTabsColor(unselectedFolderBg);
			renderer.setOuterKeyline(keyline);
			renderer.setTabOutline(keyline);
			renderer.setActive(true);

			CTabItem defaultTab = new CTabItem(folder, SWT.NONE);
			defaultTab.setText("Default");
			CTabItem coloredTab = new CTabItem(folder, SWT.NONE);
			coloredTab.setText("Colored");
			coloredTab.setBackground(itemBg);
			coloredTab.setSelectionBackground(itemSelBg);
			CTabItem thirdTab = new CTabItem(folder, SWT.NONE);
			thirdTab.setText("Third");

			folder.setSelection(defaultTab);
			ImageData unselectedColored = paintFolder(folder);
			assertEquals(selectedTabFill.getRGB(), pixelInTab(unselectedColored, defaultTab));
			assertEquals(itemBg.getRGB(), pixelInTab(unselectedColored, coloredTab));
			assertEquals(unselectedFolderBg.getRGB(), pixelInTab(unselectedColored, thirdTab));

			folder.setSelection(coloredTab);
			ImageData selectedColored = paintFolder(folder);
			assertEquals(itemSelBg.getRGB(), pixelInTab(selectedColored, coloredTab));
			assertEquals(unselectedFolderBg.getRGB(), pixelInTab(selectedColored, defaultTab));
			assertEquals(unselectedFolderBg.getRGB(), pixelInTab(selectedColored, thirdTab));
			// Content area below tabs stays folder-colored (selectedTabFill), not itemSelBg
			assertEquals(selectedTabFill.getRGB(), pixelAt(selectedColored, WIDTH / 2, HEIGHT * 3 / 4));
		} finally {
			unselectedFolderBg.dispose();
			itemBg.dispose();
			itemSelBg.dispose();
			keyline.dispose();
		}
	}

	@Test
	public void testHoveredColoredUnselectedTabUsesDerivedTintInsteadOfFolderHotColor() {
		Color unselectedFolderBg = new Color(220, 220, 220);
		Color folderHotBg = new Color(0, 200, 255);
		Color itemBg = new Color(180, 230, 180);
		Color keyline = new Color(90, 90, 90);
		try {
			renderer.setUnselectedTabsColor(unselectedFolderBg);
			renderer.setUnselectedHotTabsColorBackground(folderHotBg);
			renderer.setOuterKeyline(keyline);
			renderer.setTabOutline(keyline);
			renderer.setActive(true);

			CTabItem selectedTab = new CTabItem(folder, SWT.NONE);
			selectedTab.setText("Selected");
			CTabItem coloredTab = new CTabItem(folder, SWT.NONE);
			coloredTab.setText("Colored");
			coloredTab.setBackground(itemBg);
			CTabItem defaultTab = new CTabItem(folder, SWT.NONE);
			defaultTab.setText("Default");
			folder.setSelection(selectedTab);

			// Prime layout via a normal paint so item bounds are populated
			paintFolder(folder);

			ImageData hovered = paintFolderWithHotItem(folder, renderer, 1, 2);
			RGB expectedHotTint = renderer.getHotUnselectedTabBackgroundRGB(coloredTab);
			RGB coloredHotPixel = pixelInTab(hovered, coloredTab);
			assertEquals(expectedHotTint, coloredHotPixel);
			assertNotEquals(folderHotBg.getRGB(), coloredHotPixel);
			assertNotEquals(itemBg.getRGB(), coloredHotPixel);
			assertEquals(folderHotBg.getRGB(), pixelInTab(hovered, defaultTab));
		} finally {
			unselectedFolderBg.dispose();
			folderHotBg.dispose();
			itemBg.dispose();
			keyline.dispose();
		}
	}

	@Test
	public void testSelectedTabHighlightAdaptsToColoredTabAndSupportsSubclassOverride() {
		Color folderHighlight = new Color(33, 96, 187);
		Color itemSelBg = new Color(230, 140, 140);
		Color customHighlight = new Color(10, 200, 30);
		Color keyline = new Color(90, 90, 90);
		try {
			renderer.setSelectedTabHighlight(folderHighlight);
			renderer.setSelectedTabHighlightTop(true);
			renderer.setOuterKeyline(keyline);
			renderer.setTabOutline(keyline);
			renderer.setActive(true);

			CTabItem defaultTab = new CTabItem(folder, SWT.NONE);
			defaultTab.setText("Default");
			CTabItem coloredTab = new CTabItem(folder, SWT.NONE);
			coloredTab.setText("Colored");
			coloredTab.setSelectionBackground(itemSelBg);

			folder.setSelection(defaultTab);
			ImageData defaultData = paintFolder(folder);
			Rectangle defaultBounds = defaultTab.getBounds();
			assertEquals(folderHighlight.getRGB(),
					pixelAt(defaultData, defaultBounds.x + defaultBounds.width / 2, defaultBounds.y + 1));

			folder.setSelection(coloredTab);
			ImageData coloredData = paintFolder(folder);
			Rectangle coloredBounds = coloredTab.getBounds();
			RGB derivedHighlight = renderer.getSelectedTabHighlightRGB(coloredTab);
			assertNotEquals(folderHighlight.getRGB(), derivedHighlight);
			assertEquals(derivedHighlight,
					pixelAt(coloredData, coloredBounds.x + coloredBounds.width / 2, coloredBounds.y + 1));

			// Verify subclass hook override without reflection
			TestableCTabRendering customRenderer = new TestableCTabRendering(folder) {
				@Override
				protected RGB getSelectedTabHighlightRGB(CTabItem item) {
					return item.getSelectionBackground() != null ? customHighlight.getRGB()
							: super.getSelectedTabHighlightRGB(item);
				}
			};
			folder.setRenderer(customRenderer);
			customRenderer.setSelectedTabFill(selectedTabFill);
			customRenderer.setSelectedTabHighlight(folderHighlight);
			customRenderer.setSelectedTabHighlightTop(true);
			customRenderer.setOuterKeyline(keyline);
			customRenderer.setTabOutline(keyline);
			customRenderer.setActive(true);

			ImageData customData = paintFolder(folder);
			coloredBounds = coloredTab.getBounds();
			assertEquals(customHighlight.getRGB(),
					pixelAt(customData, coloredBounds.x + coloredBounds.width / 2, coloredBounds.y + 1));
		} finally {
			folderHighlight.dispose();
			itemSelBg.dispose();
			customHighlight.dispose();
			keyline.dispose();
		}
	}

	@Test
	public void testSelectedTabHighlightKeepsHueAndSaturation() {
		Color folderHighlight = new Color(33, 96, 187);
		Color lightTab = new Color(0xfa, 0xcf, 0xcf);
		Color darkTab = new Color(0x61, 0x3d, 0x3f);
		try {
			renderer.setSelectedTabHighlight(folderHighlight);
			CTabItem item = new CTabItem(folder, SWT.NONE);
			item.setSelectionBackground(lightTab);
			assertEquals(new RGB(0xf0, 0x73, 0x73), renderer.getSelectedTabHighlightRGB(item));
			item.setSelectionBackground(darkTab);
			assertEquals(new RGB(0x9e, 0x66, 0x69), renderer.getSelectedTabHighlightRGB(item));
		} finally {
			folderHighlight.dispose();
			lightTab.dispose();
			darkTab.dispose();
		}
	}

	@Test
	public void testSingleTabModePaintsColoredSelectedTabAndPreservesOuterKeyline() {
		Color itemSelBg = new Color(130, 210, 130);
		Color keyline = new Color(80, 80, 80);
		try {
			folder.setSingle(true);
			renderer.setOuterKeyline(keyline);
			renderer.setTabOutline(keyline);
			renderer.setActive(true);

			CTabItem coloredTab = new CTabItem(folder, SWT.NONE);
			coloredTab.setText("Single Colored");
			coloredTab.setSelectionBackground(itemSelBg);
			folder.setSelection(coloredTab);

			ImageData data = paintFolder(folder);
			assertEquals(itemSelBg.getRGB(), pixelInTab(data, coloredTab));
			Rectangle bounds = coloredTab.getBounds();
			assertEquals(keyline.getRGB(), pixelAt(data, bounds.x + 2, 0));
		} finally {
			itemSelBg.dispose();
			keyline.dispose();
		}
	}

	@Test
	public void testBottomTabsPaintPerItemColorsAndPreserveOuterKeyline() {
		Color unselectedFolderBg = new Color(220, 220, 220);
		Color itemBg = new Color(180, 230, 180);
		Color itemSelBg = new Color(240, 210, 110);
		Color keyline = new Color(80, 80, 80);
		CTabFolder bottomFolder = new CTabFolder(shell, SWT.BOTTOM);
		try {
			bottomFolder.setBounds(0, 0, WIDTH, HEIGHT);
			bottomFolder.setBackground(folderBackground);
			TestableCTabRendering bottomRenderer = new TestableCTabRendering(bottomFolder);
			bottomFolder.setRenderer(bottomRenderer);
			bottomRenderer.setSelectedTabFill(selectedTabFill);
			bottomRenderer.setUnselectedTabsColor(unselectedFolderBg);
			bottomRenderer.setOuterKeyline(keyline);
			bottomRenderer.setTabOutline(keyline);
			bottomRenderer.setActive(true);
			bottomRenderer.setDrawCustomTabContentBackground(true);

			CTabItem unselectedTab = new CTabItem(bottomFolder, SWT.NONE);
			unselectedTab.setText("Unselected");
			unselectedTab.setBackground(itemBg);
			CTabItem selectedTab = new CTabItem(bottomFolder, SWT.NONE);
			selectedTab.setText("Selected");
			selectedTab.setSelectionBackground(itemSelBg);
			bottomFolder.setSelection(selectedTab);

			ImageData data = paintFolder(bottomFolder);
			assertEquals(itemBg.getRGB(), pixelInTab(data, unselectedTab));
			assertEquals(itemSelBg.getRGB(), pixelInTab(data, selectedTab));
			Rectangle unselectedBounds = unselectedTab.getBounds();
			assertEquals(keyline.getRGB(), pixelAt(data, unselectedBounds.x + 2, HEIGHT - 1));
			assertEquals(keyline.getRGB(), pixelAt(data, 0, unselectedBounds.y + unselectedBounds.height / 2));
		} finally {
			bottomFolder.dispose();
			unselectedFolderBg.dispose();
			itemBg.dispose();
			itemSelBg.dispose();
			keyline.dispose();
		}
	}

	@Test
	public void testInactiveFolderColoredUnselectedTabWithCloseButtonHasNoBackgroundPatch() {
		Color unselectedFolderBg = new Color(230, 230, 230);
		Color itemBg = new Color(160, 210, 240);
		Color keyline = new Color(120, 120, 120);
		CTabFolder closeFolder = new CTabFolder(shell, SWT.CLOSE);
		try {
			closeFolder.setBounds(0, 0, WIDTH, HEIGHT);
			closeFolder.setBackground(folderBackground);
			TestableCTabRendering closeRenderer = new TestableCTabRendering(closeFolder);
			closeFolder.setRenderer(closeRenderer);
			closeRenderer.setSelectedTabFill(selectedTabFill);
			closeRenderer.setUnselectedTabsColor(unselectedFolderBg);
			closeRenderer.setOuterKeyline(keyline);
			closeRenderer.setTabOutline(keyline);
			closeRenderer.setActive(false);
			closeRenderer.setDrawCustomTabContentBackground(true);

			CTabItem first = new CTabItem(closeFolder, SWT.CLOSE);
			first.setText("First");
			CTabItem second = new CTabItem(closeFolder, SWT.CLOSE);
			second.setText("Second");
			second.setBackground(itemBg);
			closeFolder.setSelection(first);

			ImageData data = paintFolder(closeFolder);
			Rectangle bounds = second.getBounds();
			assertEquals(itemBg.getRGB(), pixelInTab(data, second));
			// Sample inside the hidden close-button area near the right edge of the
			// unselected tab: SWT's drawClose SWT.BACKGROUND path fills with itemBg under
			// inactive alpha 0x7f (which may round by +-1 channel unit on Cairo/GDI+)
			// rather than leaving a folder-colored patch.
			RGB closeAreaPixel = pixelAt(data, bounds.x + bounds.width - 8, bounds.y + bounds.height / 2);
			assertEquals(itemBg.getRed(), closeAreaPixel.red, 1);
			assertEquals(itemBg.getGreen(), closeAreaPixel.green, 1);
			assertEquals(itemBg.getBlue(), closeAreaPixel.blue, 1);
		} finally {
			closeFolder.dispose();
			unselectedFolderBg.dispose();
			itemBg.dispose();
			keyline.dispose();
		}
	}

	private static ImageData paintFolder(CTabFolder target) {
		Point size = target.getSize();
		Image image = new Image(target.getDisplay(), size.x, size.y);
		try {
			GC gc = new GC(image);
			try {
				gc.setBackground(target.getBackground());
				gc.fillRectangle(0, 0, size.x, size.y);
				Event event = new Event();
				event.gc = gc;
				event.setBounds(new Rectangle(0, 0, size.x, size.y));
				target.notifyListeners(SWT.Paint, event);
			} finally {
				gc.dispose();
			}
			return image.getImageData();
		} finally {
			image.dispose();
		}
	}

	private static ImageData paintFolderWithHotItem(CTabFolder target, TestableCTabRendering targetRenderer,
			int... hotIndices) {
		Point size = target.getSize();
		Image image = new Image(target.getDisplay(), size.x, size.y);
		try {
			GC gc = new GC(image);
			try {
				gc.setBackground(target.getBackground());
				Rectangle bodyBounds = new Rectangle(0, 0, size.x, size.y);
				targetRenderer.draw(CTabFolderRenderer.PART_BODY, SWT.BACKGROUND | SWT.FOREGROUND, bodyBounds, gc);
				targetRenderer.draw(CTabFolderRenderer.PART_HEADER, SWT.BACKGROUND | SWT.FOREGROUND, bodyBounds, gc);
				for (int idx : hotIndices) {
					targetRenderer.draw(idx, SWT.BACKGROUND | SWT.FOREGROUND | SWT.HOT,
							target.getItem(idx).getBounds(), gc);
				}
				int sel = target.getSelectionIndex();
				if (sel >= 0) {
					targetRenderer.draw(sel, SWT.BACKGROUND | SWT.FOREGROUND | SWT.SELECTED,
							target.getItem(sel).getBounds(), gc);
				}
			} finally {
				gc.dispose();
			}
			return image.getImageData();
		} finally {
			image.dispose();
		}
	}

	private static RGB pixelInTab(ImageData data, CTabItem item) {
		Rectangle bounds = item.getBounds();
		return pixelAt(data, bounds.x + 2, bounds.y + bounds.height / 2);
	}

	private static RGB pixelAt(ImageData data, int x, int y) {
		return data.palette.getRGB(data.getPixel(x, y));
	}

	@Test
	public void testSelectedControlAndResizeListenersFollowPaddingChange() {
		Composite content = selectTabWithContent();
		List<Event> resizes = new ArrayList<>();
		folder.addListener(SWT.Resize, resizes::add);
		Rectangle clientArea = folder.getClientArea();

		renderer.setPadding(10, 10, 10, 10);

		assertNotEquals(clientArea, folder.getClientArea());
		assertEquals(folder.getClientArea(), content.getBounds());
		assertEquals(1, resizes.size());
	}

	@Test
	public void testUnchangedPaddingSendsNoResize() {
		Composite content = selectTabWithContent();
		List<Event> resizes = new ArrayList<>();
		folder.addListener(SWT.Resize, resizes::add);
		Rectangle padding = renderer.getPadding();

		renderer.setPadding(padding.height, padding.y, padding.x, padding.width);

		assertEquals(folder.getClientArea(), content.getBounds());
		assertEquals(0, resizes.size());
	}

	private Composite selectTabWithContent() {
		CTabItem item = new CTabItem(folder, SWT.NONE);
		Composite content = new Composite(folder, SWT.NONE);
		item.setControl(content);
		folder.setSelection(0);
		while (folder.getDisplay().readAndDispatch()) {
			// run the folder's pending updates
		}
		assertEquals(folder.getClientArea(), content.getBounds());
		return content;
	}

	/**
	 * Paints the folder body and header the way {@link CTabFolder} does on a
	 * paint event and returns the color in the middle of the content area below
	 * the tab row.
	 */
	private RGB paintAndGetContentAreaColor() {
		Image image = new Image(folder.getDisplay(), WIDTH, HEIGHT);
		try {
			GC gc = new GC(image);
			try {
				gc.setBackground(folder.getBackground());
				Rectangle bodyBounds = new Rectangle(0, 0, WIDTH, HEIGHT);
				renderer.draw(CTabFolderRenderer.PART_BODY, SWT.BACKGROUND | SWT.FOREGROUND, bodyBounds, gc);
				renderer.draw(CTabFolderRenderer.PART_HEADER, SWT.BACKGROUND | SWT.FOREGROUND, bodyBounds, gc);
			} finally {
				gc.dispose();
			}
			ImageData imageData = image.getImageData();
			return imageData.palette.getRGB(imageData.getPixel(WIDTH / 2, HEIGHT * 3 / 4));
		} finally {
			image.dispose();
		}
	}

	private static class TestableCTabRendering extends CTabRendering {

		TestableCTabRendering(CTabFolder parent) {
			super(parent);
		}

		// Re-declared so that the test, loaded by a different bundle class loader
		// than CTabRendering, may call the protected methods
		@Override
		protected void draw(int part, int state, Rectangle bounds, GC gc) {
			super.draw(part, state, bounds, gc);
		}

		@Override
		protected RGB getSelectedTabHighlightRGB(CTabItem item) {
			return super.getSelectedTabHighlightRGB(item);
		}

		@Override
		protected RGB getHotUnselectedTabBackgroundRGB(CTabItem item) {
			return super.getHotUnselectedTabBackgroundRGB(item);
		}
	}
}
