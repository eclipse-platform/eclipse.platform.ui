/*******************************************************************************
 * Copyright (c) 2012, 2017 IBM Corporation and others.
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
 *******************************************************************************/
package org.eclipse.ui.workbench.texteditor.tests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.io.File;
import java.io.PrintStream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;

import org.eclipse.core.runtime.Platform;

import org.eclipse.jface.util.Util;

import org.eclipse.ui.PlatformUI;

public class ScreenshotTest {

	@Test
	public void testScreenshot(TestInfo testInfo) {
		assumeFalse(Util.isMac(), "SWT cannot capture the screen on macOS");
		assumeFalse(isWayland(), "Wayland does not allow capturing the screen");
		assumeFalse(System.getProperty("org.eclipse.swt.internal.gtk.version", "").startsWith("4."), "SWT cannot capture the screen on GTK 4");

		Display display= PlatformUI.getWorkbench().getDisplay();
		RGB expectedColor= new RGB(255, 0, 255);
		Shell shell= new Shell(display, SWT.NO_TRIM | SWT.ON_TOP);
		// a dark theme would otherwise replace the background color
		shell.setData("org.eclipse.e4.ui.css.disabled", Boolean.TRUE);
		try {
			Rectangle clientArea= display.getPrimaryMonitor().getClientArea();
			// away from the origin, so that a screenshot saved at another zoom does not show the shell at the checked position
			shell.setBounds(clientArea.x + Math.min(500, clientArea.width - 200), clientArea.y + 50, 200, 200);
			shell.setBackground(new Color(expectedColor));
			shell.open();
			runEventQueue();

			String screenshot= takeScreenshot(ScreenshotTest.class, testInfo.getTestMethod().get().getName(), System.out);

			ImageData imageData= new ImageData(screenshot);
			Point center= shell.toDisplay(100, 100);
			int zoom= display.getPrimaryMonitor().getZoom();
			RGB actualColor= imageData.palette.getRGB(imageData.getPixel(center.x * zoom / 100, center.y * zoom / 100));
			assertEquals(expectedColor, actualColor, "screenshot does not show the opened shell: " + screenshot);
			new File(screenshot).delete();
		} finally {
			shell.dispose();
		}
	}

	private static boolean isWayland() {
		// with XWayland, SWT reports x11 and only the session type reveals Wayland
		return "wayland".equals(System.getProperty("org.eclipse.swt.internal.gdk.backend"))
				|| "wayland".equals(System.getenv("XDG_SESSION_TYPE"));
	}

	/**
	 * Takes a screenshot and dumps other debugging information to the given stream.
	 *
	 * @param testClass test class that takes the screenshot
	 * @param name screenshot identifier (e.g. test name)
	 * @param out print stream to use for diagnostics.
	 * @return file system path to the screenshot file
	 */
	public static String takeScreenshot(Class<?> testClass, String name, PrintStream out) {
		File resultsHtmlDir= getJunitReportOutput(); // ends up in testresults/linux.gtk.x86_6.0/<class>.<test>.png

		if (resultsHtmlDir == null) { // Fallback. Warning: uses same file location on all test platforms:
			File eclipseDir= new File("").getAbsoluteFile(); // eclipse-testing/test-eclipse/eclipse
			if (isRunByGerritHudsonJob())
				resultsHtmlDir= new File(eclipseDir, "/../").getAbsoluteFile(); // ends up in the workspace root
			else
				resultsHtmlDir= new File(eclipseDir, "../../results/html/").getAbsoluteFile(); // ends up in testresults/html/<class>.<test>.png
		}

		Display display= PlatformUI.getWorkbench().getDisplay();

		// Dump focus control, parents, and shells:
		dumpDisplayState(display, System.out);

		// Take a screenshot:
		GC gc = new GC(display);
		Rectangle displayBounds= display.getBounds();
		out.println("Display @ " + displayBounds);
		// an ImageGcDrawer would be called again for other zooms, which loses the copied screen content
		final Image image= new Image(display, displayBounds.width, displayBounds.height);
		gc.copyArea(image, 0, 0);
		gc.dispose();

		resultsHtmlDir.mkdirs();
		String filename = new File(
				resultsHtmlDir.getAbsolutePath(),
				testClass.getName() + "." + name + ".png").getAbsolutePath();
		ImageLoader loader = new ImageLoader();
		// on Windows, the screen is copied at the zoom of the primary monitor, other zooms would scale the screenshot
		loader.data = new ImageData[] { image.getImageData(display.getPrimaryMonitor().getZoom()) };
		loader.save(filename, SWT.IMAGE_PNG);
		out.println("Screenshot saved to: " + filename);
		image.dispose();
		return filename;
	}

	private static void dumpDisplayState(Display display, PrintStream out) {
		Control focusControl= display.getFocusControl();
		dumpControlParentHierarchy(out, "FocusControl", focusControl);
		Shell[] shells= display.getShells();
		if (shells.length > 0) {
			out.println("Shells: ");
			for (Shell shell : shells) {
				out.print(display.getActiveShell() == shell ? "  active, " : "  inactive, ");
				out.print((shell.isVisible() ? "visible: " : "invisible: ") + shell);
				out.println(" @ " + shell.getBounds().toString());
			}
		}
		out.println("Client area: " + display.getClientArea());
		out.println("Cursor location: " + display.getCursorLocation());
		Control cursorControl= display.getCursorControl();
		if (focusControl != cursorControl) {
			dumpControlParentHierarchy(out, "CursorControl", cursorControl);
		}
	}

	private static void dumpControlParentHierarchy(PrintStream out, String label, Control control) {
		out.print(label + ": ");
		if (control == null) {
			out.println("<none>");
		} else {
			out.println();
			StringBuilder indent= new StringBuilder("  ");
			do {
				out.println(indent.toString() + control);
				control= control.getParent();
				indent.append("  ");
			} while (control != null);
		}
	}

	private static File getJunitReportOutput() {
		String[] args= Platform.getCommandLineArgs();
		for (int i= 0; i < args.length - 1; i++) {
			if ("-junitReportOutput".equals(args[i])) { // see library.xml and org.eclipse.test.EclipseTestRunner
				return new File(args[i + 1]).getAbsoluteFile();
			}
		}
		return null;
	}

	public static boolean isRunByGerritHudsonJob() {
		return System.getProperty("user.dir").contains("eclipse.platform.text-Gerrit");
	}

	private static void runEventQueue() {
		Display display= PlatformUI.getWorkbench().getDisplay();
		for (int i= 0; i < 10; i++) { // workaround for https://bugs.eclipse.org/323272
			while (display.readAndDispatch()) {
				// do nothing
			}
			try {
				Thread.sleep(100);
			} catch (InterruptedException e) {
			}
		}
	}
}