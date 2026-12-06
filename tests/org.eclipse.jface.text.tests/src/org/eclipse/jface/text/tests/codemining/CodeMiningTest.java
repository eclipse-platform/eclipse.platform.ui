/*******************************************************************************
 * Copyright (c) 2019, 2026 Red Hat Inc. and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 * - Mickael Istria (Red Hat Inc.) - initial implementation
 *******************************************************************************/
package org.eclipse.jface.text.tests.codemining;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.api.extension.TestWatcher;

import org.eclipse.test.Screenshots;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ST;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.internal.DPIUtil;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;

import org.eclipse.core.runtime.IProgressMonitor;

import org.eclipse.jface.util.Util;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.Position;
import org.eclipse.jface.text.WhitespaceCharacterPainter;
import org.eclipse.jface.text.codemining.AbstractCodeMiningProvider;
import org.eclipse.jface.text.codemining.DocumentFooterCodeMining;
import org.eclipse.jface.text.codemining.ICodeMining;
import org.eclipse.jface.text.codemining.ICodeMiningProvider;
import org.eclipse.jface.text.codemining.LineContentCodeMining;
import org.eclipse.jface.text.codemining.LineHeaderCodeMining;
import org.eclipse.jface.text.reconciler.DirtyRegion;
import org.eclipse.jface.text.reconciler.IReconcilingStrategy;
import org.eclipse.jface.text.reconciler.MonoReconciler;
import org.eclipse.jface.text.source.AnnotationModel;
import org.eclipse.jface.text.source.AnnotationPainter;
import org.eclipse.jface.text.source.SourceViewer;
import org.eclipse.jface.text.source.inlined.Positions;
import org.eclipse.jface.text.tests.TextViewerTest;

import org.eclipse.ui.tests.harness.util.DisplayHelper;

public class CodeMiningTest {

	/** Right-edge pixels to skip: GTK paints a frame shadow there without a window manager (Xvfb). */
	private static final int FRAME_INSET= 4;

	/**
	 * Logical pixels of tolerance at the top edge of a document footer area when the previous row is
	 * the last line of text. Windows ClearType can render the anti-aliased descender of a glyph on
	 * that last line into the first pixel row of the footer; those pixels are visually
	 * indistinguishable from the footer but would fail a strict all-pixels-equal check.
	 */
	private static final int FOOTER_TOP_TOLERANCE= 2;

	/** The label of a document footer of five lines. */
	private static final String FIVE_LINES_FOOTER= "footer 1\nfooter 2\nfooter 3\nfooter 4\nfooter 5";

	private SourceViewer fViewer;
	private Shell fShell;
	private MonoReconciler fReconciler;

	@RegisterExtension
	public TestWatcher screenshotRule = new TestWatcher() {
		@Override
		public void testFailed(ExtensionContext context, Throwable cause) {
			Screenshots.takeScreenshot(CodeMiningTest.class, context.getDisplayName());
		}
	};

	@BeforeEach
	public void setUp() {
		fShell= new Shell(Display.getDefault());
		fShell.setSize(500, 200);
		fShell.setLayout(new FillLayout());
		fViewer= new SourceViewer(fShell, null, SWT.NONE);
		final StyledText textWidget= fViewer.getTextWidget();
		textWidget.setText("a");
		textWidget.setText("");
		fReconciler = new MonoReconciler(new IReconcilingStrategy() {
			@Override
			public void setDocument(IDocument document) {
				if (fViewer != null) {
					fViewer.updateCodeMinings();
				}
			}

			@Override
			public void reconcile(DirtyRegion dirtyRegion, IRegion subRegion) {
				// nothing to do
			}

			@Override
			public void reconcile(IRegion partition) {
				if (fViewer != null) {
					fViewer.updateCodeMinings();
				}
			}
		}, false);
		fReconciler.install(fViewer);
		fViewer.setDocument(new Document(), new AnnotationModel());
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new DelayedEchoCodeMiningProvider() });
		AnnotationPainter annotationPainter = new AnnotationPainter(fViewer, null);
		fViewer.setCodeMiningAnnotationPainter(annotationPainter);
		fViewer.addPainter(annotationPainter);
		// this currently needs to be repeated
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new DelayedEchoCodeMiningProvider() });
		final Display display = textWidget.getDisplay();
		fShell.open();
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return fViewer.getTextWidget().isVisible();
			}
		}.waitForCondition(display, 3000));
		DisplayHelper.sleep(textWidget.getDisplay(), 1000);
	}

	@AfterEach
	public void tearDown() {
		DelayedEchoCodeMiningProvider.DELAY= 0;
		if (fReconciler != null) {
			fReconciler.uninstall();
			fReconciler = null;
		}
		fViewer = null;
	}

	@Test
	public void testCodeMiningFirstLine() {
		fViewer.getDocument().set("echo");
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return fViewer.getTextWidget().getLineVerticalIndent(0) > 0;
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 3000));
	}

	@Test
	public void testCodeMiningCompletableFutureReturnsNull() {
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] {
				new AbstractCodeMiningProvider() {

					@Override
					public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
						return CompletableFuture.supplyAsync(() -> {
							return null;
						});
					}
				},
				new DelayedEchoCodeMiningProvider() });
		fViewer.getDocument().set("echo");
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return fViewer.getTextWidget().getLineVerticalIndent(0) > 0;
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 3000));
	}

	@Test
	public void testCodeMiningCtrlHome() throws BadLocationException {
		Assumptions.assumeFalse(Util.isMac(), "See bug 541415. For whatever reason, this shortcut doesn't work on Mac");
		DelayedEchoCodeMiningProvider.DELAY = 500;
		fViewer.getDocument().set(TextViewerTest.generate5000Lines());
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return fViewer.getTextWidget().getText().length() > 5000;
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 3000));
		TextViewerTest.ctrlEnd(fViewer);
		final int lastLine = fViewer.getDocument().getNumberOfLines() - 1;
		final int lastLineOffset = fViewer.getDocument().getLineOffset(lastLine);
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return lastLineOffset >= fViewer.getVisibleRegion().getOffset() && lastLineOffset <= fViewer.getVisibleRegion().getOffset() + fViewer.getVisibleRegion().getLength();
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 3000));
		DisplayHelper.sleep(fViewer.getControl().getDisplay(), 500);
		AtomicInteger events = new AtomicInteger();
		fViewer.addViewportListener(_ ->
			events.incrementAndGet());
		TextViewerTest.ctrlHome(fViewer);
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return events.get() > 0;
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 3000));
		Assertions.assertEquals(0, fViewer.getVisibleRegion().getOffset());
		// wait for codemining to style line
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return fViewer.getTextWidget().getLineVerticalIndent(0) > 0;
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 300000));
	}

	@Test
	public void testCodeMiningCtrlEnd() throws BadLocationException {
		Assumptions.assumeFalse(Util.isMac(), "See bug 541415. For whatever reason, this shortcut doesn't work on Mac");
		fViewer.getDocument().set(TextViewerTest.generate5000Lines());
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return fViewer.getTextWidget().getText().length() > 5000 && fViewer.getTextWidget().getLineVerticalIndent(0) > 0;
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 3000));
		DisplayHelper.sleep(fViewer.getTextWidget().getDisplay(), 500);
		TextViewerTest.ctrlEnd(fViewer);
		final int lastLine = fViewer.getDocument().getNumberOfLines() - 1;
		final int lastLineOffset = fViewer.getDocument().getLineOffset(lastLine);
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return lastLineOffset >= fViewer.getVisibleRegion().getOffset() && lastLineOffset <= fViewer.getVisibleRegion().getOffset() + fViewer.getVisibleRegion().getLength();
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 3000));
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return fViewer.getTextWidget().getLineVerticalIndent(lastLine) > 0;
			}
		}.waitForCondition(fViewer.getControl().getDisplay(), 3000));
	}

	@Test
	public void testCodeMiningEmptyLine() {
		fViewer.getDocument().set("\n");
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				return CompletableFuture.completedFuture(Collections.singletonList(new StaticContentLineCodeMining(new Position(0, 1), "mining", this)));
			}

			@Override
			public void dispose() {
			}
		} });
		StyledText widget= fViewer.getTextWidget();
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				try {
					StyleRange range= widget.getStyleRangeAtOffset(0);
					return range == null && hasCodeMiningPrintedAfterTextOnLine(fViewer, 0);
				} catch (BadLocationException e) {
					e.printStackTrace();
					return false;
				}
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 1000), "Code mining is not visible in 1st empty line after line break character");
	}

	@Test
	public void testLineHeaderCodeMiningAtEndOfDocumentWithEmptyLine() throws Exception {
		String source= "first\nsecond\n";
		fViewer.getDocument().set(source);
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				List<ICodeMining> minings= new ArrayList<>();
				try {
					minings.add(new LineHeaderCodeMining(new Position(source.length(), 0), this, null) {
						@Override
						public String getLabel() {
							return "multiline first line\nmultiline second line\nmultiline third line\nmultiline fourth line";
						}
					});
				} catch (BadLocationException e) {
					e.printStackTrace();
				}
				return CompletableFuture.completedFuture(minings);
			}

			@Override
			public void dispose() {
			}
		} });
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				try {
					return hasCodeMiningPrintedAfterTextOnLine(fViewer, 2);
				} catch (BadLocationException e) {
					e.printStackTrace();
					return false;
				}
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 10_000), "Code mining is not visible at end of document");
	}
	@Test
	public void testDocumentFooterCodeMining() throws Exception {
		String source= "first\nsecond";
		fViewer.getDocument().set(source);
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				List<ICodeMining> minings= new ArrayList<>();
				minings.add(new DocumentFooterCodeMining(viewer.getDocument(), this, null) {
					@Override
					public String getLabel() {
						return "multiline first line\nmultiline second line";
					}
				});
				return CompletableFuture.completedFuture(minings);
			}

			@Override
			public void dispose() {
			}
		} });
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				try {
					boolean res= hasCodeMiningPrintedBelowLine(fViewer, 1);
					if (!res) {
						fViewer.getTextWidget().redraw();
					}
					return res;
				} catch (BadLocationException e) {
					e.printStackTrace();
					return false;
				}
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 10_000), "Code mining is not visible at end of document");
	}

	/**
	 * A document footer is shown below the last line and scrolls with the document like the lines,
	 * without hiding any of them.
	 */
	@Test
	public void testDocumentFooterCodeMiningScrollsWithTheDocument() throws Exception {
		StyledText widget= fViewer.getTextWidget();
		Color lineColor= widget.getDisplay().getSystemColor(SWT.COLOR_GREEN);
		Color footerColor= widget.getDisplay().getSystemColor(SWT.COLOR_BLUE);
		AtomicInteger clicks= new AtomicInteger();
		setLongDocument("line ");
		setFooterCodeMining(FIVE_LINES_FOOTER, footerColor, _ -> clicks.incrementAndGet());
		// a background on every line tells the text from the space below it
		widget.setLineBackground(0, widget.getLineCount(), lineColor);
		int originalBottomMargin= widget.getBottomMargin();
		int lastLine= widget.getLineCount() - 1;
		int lineHeight= widget.getLineHeight();
		int clientHeight= widget.getClientArea().height;

		// the end of the document: the whole footer right below the last line
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				// the scroll range grows once the footer has reserved its space
				widget.setTopPixel(Integer.MAX_VALUE);
				return lastLineBottom(widget) == clientHeight - originalBottomMargin - 5 * lineHeight
						&& isPaintedAsFooterBelowText(widget, lineColor, footerColor, originalBottomMargin);
			}
		}.waitForCondition(widget.getDisplay(), 10_000), "Document footer code mining is not shown at the end of the document");

		// three lines up, the last line moves down by three lines, and with it the footer, of
		// which two lines are left in view
		widget.setTopPixel(widget.getTopPixel() - 3 * lineHeight);
		Assertions.assertEquals(clientHeight - originalBottomMargin - 2 * lineHeight, lastLineBottom(widget));
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return isPaintedAsFooterBelowText(widget, lineColor, footerColor, originalBottomMargin);
			}
		}.waitForCondition(widget.getDisplay(), 10_000), "Document footer code mining is not shown right below the last line");
		// the footer reacts where it is painted
		Event move= new Event();
		move.x= widget.getLocationAtOffset(widget.getOffsetAtLine(lastLine)).x + 2;
		move.y= lastLineBottom(widget) + 2;
		widget.notifyListeners(SWT.MouseMove, move);
		Event up= new Event();
		up.x= move.x;
		up.y= move.y;
		up.button= 1;
		widget.notifyListeners(SWT.MouseUp, up);
		Assertions.assertEquals(1, clicks.get(), "Document footer code mining does not react where it is painted");

		// far above the end, the text uses the whole view port
		widget.setTopPixel(widget.getTopPixel() - 20 * lineHeight);
		Assertions.assertTrue(lastLineBottom(widget) > clientHeight);
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return isPaintedAsFooterBelowText(widget, lineColor, footerColor, originalBottomMargin);
			}
		}.waitForCondition(widget.getDisplay(), 10_000), "The text does not use the whole view port away from the end of the document");
		Assertions.assertEquals(originalBottomMargin, widget.getBottomMargin());
	}

	/**
	 * Moving the caret up from the first visible line scrolls the document, and the footer drawing
	 * callback moves with it to the space directly below the last line. This verifies the production
	 * footer layout path without relying on rendered pixels. Both the recorded location and expected
	 * location use StyledText coordinates, so SWT device scaling is applied consistently to both.
	 */
	@Test
	public void testDocumentFooterCodeMiningMovesWithTheDocumentOnLineUp() throws Exception {
		StyledText widget= fViewer.getTextWidget();
		AtomicReference<Point> footerLocation= new AtomicReference<>();
		setLongDocument("        line ");
		setFooterCodeMining(FIVE_LINES_FOOTER, null, null, footerLocation::set);
		int originalBottomMargin= widget.getBottomMargin();
		int lineHeight= widget.getLineHeight();
		int clientHeight= widget.getClientArea().height;
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				widget.setTopPixel(Integer.MAX_VALUE);
				invokeWidgetPaint(widget);
				return lastLineBottom(widget) == clientHeight - originalBottomMargin - 5 * lineHeight
						&& isFooterDrawnBelowLastLine(widget, footerLocation.get());
			}
		}.waitForCondition(widget.getDisplay(), 10_000), "Document footer code mining is not drawn below the last line at the end of the document");
		fViewer.addPainter(new WhitespaceCharacterPainter(fViewer));
		widget.setCaretOffset(widget.getOffsetAtLine(widget.getTopIndex()));
		for (int i= 0; i < 3; i++) {
			int topPixel= widget.getTopPixel();
			int footerY= lastLineBottom(widget);
			widget.invokeAction(ST.LINE_UP);
			Assertions.assertTrue(widget.getTopPixel() < topPixel, "The document did not scroll");
			Assertions.assertEquals(footerY + topPixel - widget.getTopPixel(), lastLineBottom(widget), "The footer did not move with the document");
			Assertions.assertTrue(new DisplayHelper() {
				@Override
				protected boolean condition() {
					invokeWidgetPaint(widget);
					return isFooterDrawnBelowLastLine(widget, footerLocation.get());
				}
			}.waitForCondition(widget.getDisplay(), 10_000), "Document footer code mining is not drawn below the last line after LINE_UP");
		}
	}

	/**
	 * StyledText adds line spacing below each row of a wrapped line, so the footer must not reserve
	 * its space as such while the last line is wrapped.
	 */
	@Test
	public void testDocumentFooterCodeMiningKeepsTheRowsOfAWrappedLastLineTogether() throws Exception {
		StyledText widget= fViewer.getTextWidget();
		Color footerColor= widget.getDisplay().getSystemColor(SWT.COLOR_BLUE);
		widget.setWordWrap(true);
		fViewer.getDocument().set("first\n" + "wrapped ".repeat(20).trim());
		setFooterCodeMining("footer 1\nfooter 2", footerColor, null);
		int lineHeight= widget.getLineHeight();
		int lastLineOffset= widget.getOffsetAtLine(1);
		DisplayHelper footerShown= new DisplayHelper() {
			@Override
			protected boolean condition() {
				int lastRowBottom= widget.getLocationAtOffset(widget.getCharCount()).y + lineHeight;
				return lastRowBottom + 2 * lineHeight <= widget.getClientArea().height
						&& isPaintedOnly(printWidget(widget), footerColor, widget.getLeftMargin(), lastRowBottom + FOOTER_TOP_TOLERANCE,
								widget.getClientArea().width - widget.getRightMargin(), lastRowBottom + 2 * lineHeight);
			}
		};
		Assertions.assertTrue(footerShown.waitForCondition(widget.getDisplay(), 10_000),
				() -> {
					int lastRowBottom= widget.getLocationAtOffset(widget.getCharCount()).y + lineHeight;
					return "Document footer code mining is not shown below the last row of the last line: "
							+ describeFooterAreaMismatch(widget, footerColor, widget.getLeftMargin(), lastRowBottom + FOOTER_TOP_TOLERANCE,
									widget.getClientArea().width - widget.getRightMargin(), lastRowBottom + 2 * lineHeight);
				});
		// the annotation painter, which reserves the space of the footer, paints after the footer is shown
		DisplayHelper.sleep(widget.getDisplay(), 1000);
		widget.redraw();
		widget.update();
		Assertions.assertTrue(footerShown.waitForCondition(widget.getDisplay(), 10_000),
				() -> {
					int lastRowBottom= widget.getLocationAtOffset(widget.getCharCount()).y + lineHeight;
					return "Document footer code mining is not shown below the last row of the last line (after redraw): "
							+ describeFooterAreaMismatch(widget, footerColor, widget.getLeftMargin(), lastRowBottom + FOOTER_TOP_TOLERANCE,
									widget.getClientArea().width - widget.getRightMargin(), lastRowBottom + 2 * lineHeight);
				});
		List<Integer> rows= new ArrayList<>();
		for (int offset= lastLineOffset; offset <= widget.getCharCount(); offset++) {
			int y= widget.getLocationAtOffset(offset).y;
			if (!rows.contains(Integer.valueOf(y))) {
				rows.add(Integer.valueOf(y));
			}
		}
		Assertions.assertTrue(rows.size() > 1, "The last line is not wrapped");
		for (int i= 1; i < rows.size(); i++) {
			Assertions.assertEquals(lineHeight, rows.get(i).intValue() - rows.get(i - 1).intValue(), "The rows of the last line are apart");
		}
	}

	private void setLongDocument(String linePrefix) {
		StringBuilder source= new StringBuilder();
		for (int i= 0; i < 100; i++) {
			if (i > 0) {
				source.append('\n');
			}
			source.append(linePrefix).append(i);
		}
		fViewer.getDocument().set(source.toString());
	}

	/**
	 * Shows a document footer with the given label, which fills the space of its lines with the
	 * given color.
	 */
	private void setFooterCodeMining(String label, Color footerColor, Consumer<MouseEvent> action) {
		setFooterCodeMining(label, footerColor, action, null);
	}

	/**
	 * Shows a document footer with the given label and reports the location passed to its production
	 * draw callback, when requested.
	 */
	private void setFooterCodeMining(String label, Color footerColor, Consumer<MouseEvent> action, Consumer<Point> drawListener) {
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				DocumentFooterCodeMining mining= new DocumentFooterCodeMining(viewer.getDocument(), this, action) {
					@Override
					public Point draw(GC gc, StyledText textWidget, Color color, int x, int y) {
						if (drawListener != null) {
							drawListener.accept(new Point(x, y));
						}
						Point size= super.draw(gc, textWidget, color, x, y);
						if (footerColor != null) {
							gc.setBackground(footerColor);
							gc.fillRectangle(0, y, textWidget.getClientArea().width, size.y);
						}
						return size;
					}

					@Override
					public String getLabel() {
						return label;
					}
				};
				return CompletableFuture.completedFuture(List.of(mining));
			}

			@Override
			public void dispose() {
			}
		} });
	}

	private static int lastLineBottom(StyledText widget) {
		int lastLine= widget.getLineCount() - 1;
		return widget.getLinePixel(lastLine) + widget.getLineHeight();
	}

	private static boolean isFooterDrawnBelowLastLine(StyledText widget, Point location) {
		if (location == null) {
			return false;
		}
		int lastLine= widget.getLineCount() - 1;
		return location.x == widget.getLocationAtOffset(widget.getOffsetAtLine(lastLine)).x
				&& location.y == lastLineBottom(widget);
	}

	/**
	 * Returns whether the client area above the original bottom margin shows text down to the
	 * bottom of the last line, and the footer below it.
	 */
	private static boolean isPaintedAsFooterBelowText(StyledText widget, Color lineColor, Color footerColor, int originalBottomMargin) {
		ImageData imageData= printWidget(widget);
		int bottom= widget.getClientArea().height - originalBottomMargin;
		int textEnd= Math.min(lastLineBottom(widget), bottom);
		return rowsContain(imageData, lineColor, 0, textEnd) && rowsContain(imageData, footerColor, textEnd, bottom);
	}

	private static void invokeWidgetPaint(StyledText widget) {
		Point size= widget.getSize();
		Image image= new Image(widget.getDisplay(), size.x, size.y);
		try {
			GC gc= new GC(image);
			try {
				Assumptions.assumeTrue(widget.print(gc), "The text widget cannot be printed");
			} finally {
				gc.dispose();
			}
		} finally {
			image.dispose();
		}
	}

	private static ImageData printWidget(StyledText widget) {
		Point size= widget.getSize();
		Image image= new Image(widget.getDisplay(), size.x, size.y);
		try {
			GC gc= new GC(image);
			try {
				Assumptions.assumeTrue(widget.print(gc), "The text widget cannot be printed");
			} finally {
				gc.dispose();
			}
			return image.getImageData(DPIUtil.getDeviceZoom());
		} finally {
			image.dispose();
		}
	}

	/**
	 * Returns whether each row of pixels from <code>fromY</code> to <code>toY</code>, exclusive,
	 * contains the given color.
	 */
	private static boolean rowsContain(ImageData imageData, Color color, int fromY, int toY) {
		double zoomFactor= DPIUtil.getDeviceZoom() / 100.0;
		RGB rgb= color.getRGB();
		for (int y= (int) Math.ceil(zoomFactor * fromY); y < (int) (zoomFactor * toY) && y < imageData.height; y++) {
			boolean found= false;
			for (int x= 0; x < imageData.width - FRAME_INSET && !found; x++) {
				found= imageData.palette.getRGB(imageData.getPixel(x, y)).equals(rgb);
			}
			if (!found) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Returns whether the given area, exclusive its right and bottom end, is painted in the given
	 * color only.
	 */
	private static boolean isPaintedOnly(ImageData imageData, Color color, int fromX, int fromY, int toX, int toY) {
		double zoomFactor= DPIUtil.getDeviceZoom() / 100.0;
		RGB rgb= color.getRGB();
		for (int y= (int) Math.ceil(zoomFactor * fromY); y < (int) (zoomFactor * toY) && y < imageData.height; y++) {
			for (int x= (int) Math.ceil(zoomFactor * fromX); x < (int) (zoomFactor * toX) && x < imageData.width - FRAME_INSET; x++) {
				if (!imageData.palette.getRGB(imageData.getPixel(x, y)).equals(rgb)) {
					return false;
				}
			}
		}
		return true;
	}

	/**
	 * Describes, for a failure message, the first pixel in the given area that is not painted in the
	 * given footer color, together with a histogram of that row and the widget metrics; returns a
	 * "MATCH" string when the area is entirely painted in the footer color.
	 */
	private static String describeFooterAreaMismatch(StyledText widget, Color footerColor, int fromX, int fromY, int toX, int toY) {
		ImageData data= printWidget(widget);
		double zf= DPIUtil.getDeviceZoom() / 100.0;
		RGB expected= footerColor.getRGB();
		int yStart= (int) Math.ceil(zf * fromY);
		int yEnd= Math.min((int) (zf * toY), data.height);
		int xStart= (int) Math.ceil(zf * fromX);
		int xEnd= Math.min((int) (zf * toX), data.width - FRAME_INSET);
		String ctx= "footerScan[logical x=" + fromX + ".." + toX + ", y=" + fromY + ".." + toY
				+ "), pixel x=" + xStart + ".." + xEnd + ", y=" + yStart + ".." + yEnd + ") "
				+ describeWidgetMetrics(widget, data);
		for (int y= yStart; y < yEnd; y++) {
			for (int x= xStart; x < xEnd; x++) {
				RGB rgb= data.palette.getRGB(data.getPixel(x, y));
				if (!rgb.equals(expected)) {
					return "FOOTER-PAINTED-OVER expected=" + expected + " at pixel (" + x + "," + y + ")=" + rgb + " " + rowHistogram(data, y) + " " + ctx;
				}
			}
		}
		return "footer area MATCHES expected color (" + expected + ") " + ctx;
	}

	private static String rowHistogram(ImageData data, int y) {
		if (y < 0 || y >= data.height) {
			return "rowHistogram(y=" + y + " out of image)";
		}
		java.util.LinkedHashMap<RGB, Integer> counts= new java.util.LinkedHashMap<>();
		for (int x= 0; x < data.width; x++) {
			RGB rgb= data.palette.getRGB(data.getPixel(x, y));
			counts.merge(rgb, 1, Integer::sum);
		}
		return "rowHistogram(y=" + y + ")=" + counts;
	}

	private static String describeWidgetMetrics(StyledText widget, ImageData data) {
		return "metrics[zoom=" + DPIUtil.getDeviceZoom()
				+ " widget=" + widget.getSize().x + "x" + widget.getSize().y
				+ " image=" + data.width + "x" + data.height
				+ " lineHeight=" + widget.getLineHeight()
				+ " topPixel=" + widget.getTopPixel()
				+ " topIndex=" + widget.getTopIndex()
				+ " lineCount=" + widget.getLineCount()
				+ " lastLineTop=" + widget.getLinePixel(widget.getLineCount() - 1)
				+ " clientArea=" + widget.getClientArea()
				+ " font=" + java.util.Arrays.toString(widget.getFont().getFontData())
				+ "]";
	}

	@Test
	public void testDocumentFooterCodeMiningEmptyDocument() throws Exception {
		String source= "";
		fViewer.getDocument().set(source);
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				List<ICodeMining> minings= new ArrayList<>();
				minings.add(new DocumentFooterCodeMining(viewer.getDocument(), this, null) {
					@Override
					public String getLabel() {
						return "multiline first line\nmultiline second line";
					}
				});
				return CompletableFuture.completedFuture(minings);
			}

			@Override
			public void dispose() {
			}
		} });
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				try {
					boolean res= hasCodeMiningPrintedBelowLine(fViewer, 0);
					if (!res) {
						fViewer.getTextWidget().redraw();
					}
					return res;
				} catch (BadLocationException e) {
					e.printStackTrace();
					return false;
				}
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 10_000), "Code mining is not visible at end of document");
	}

	@Test
	public void testCodeMiningAtEndOfDocumentWithEmptyLine() throws Exception {
		String source= "first\nsecond\n";
		fViewer.getDocument().set(source);
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				return CompletableFuture.completedFuture(Collections.singletonList(new StaticContentLineCodeMining(new Position(source.length(), 0), true, "mining", this)));
			}

			@Override
			public void dispose() {
			}
		} });
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				try {
					return hasCodeMiningPrintedAfterTextOnLine(fViewer, 2);
				} catch (BadLocationException e) {
					e.printStackTrace();
					return false;
				}
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 10_000), "Code mining is not visible at end of document");
	}

	@Test
	public void testInvalidMiningDoesNotBlockOtherMinings() {
		fViewer.getDocument().set("first\nsecond\n");
		AtomicInteger disposed= new AtomicInteger();
		ICodeMiningProvider mixedProvider= new AbstractCodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				try {
					LineHeaderCodeMining invalid= new LineHeaderCodeMining(new Position(viewer.getDocument().getLength(), 1), this, null) {
						@Override
						public void dispose() {
							super.dispose();
							disposed.incrementAndGet();
						}
					};
					invalid.setLabel("invalid");
					LineHeaderCodeMining valid= new LineHeaderCodeMining(0, viewer.getDocument(), this) {};
					valid.setLabel("valid from mixed provider");
					return CompletableFuture.completedFuture(List.of(invalid, valid));
				} catch (BadLocationException e) {
					throw new AssertionError(e);
				}
			}
		};
		ICodeMiningProvider otherProvider= new AbstractCodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				try {
					LineHeaderCodeMining valid= new LineHeaderCodeMining(1, viewer.getDocument(), this) {};
					valid.setLabel("valid from other provider");
					return CompletableFuture.completedFuture(List.of(valid));
				} catch (BadLocationException e) {
					throw new AssertionError(e);
				}
			}
		};
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { mixedProvider, otherProvider });
		fViewer.updateCodeMinings();
		StyledText widget= fViewer.getTextWidget();
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return widget.getLineVerticalIndent(0) > 0 && widget.getLineVerticalIndent(1) > 0;
			}
		}.waitForCondition(widget.getDisplay(), 10_000), "An invalid mining prevented valid minings from rendering");
		Assertions.assertTrue(disposed.get() > 0, "Invalid mining was not disposed");
	}

	@Test
	public void testCodeMiningEndOfLine() {
		fViewer.getDocument().set("a\n");
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				return CompletableFuture.completedFuture(Collections.singletonList(new StaticContentLineCodeMining(new Position(1, 1), "mining", this)));
			}

			@Override
			public void dispose() {
			}
		} });
		StyledText widget= fViewer.getTextWidget();
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				try {
					StyleRange range= widget.getStyleRangeAtOffset(0);
					return range != null && range.metrics != null && hasCodeMiningPrintedAfterTextOnLine(fViewer, 0) == false;
				} catch (BadLocationException e) {
					e.printStackTrace();
					return false;
				}
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 1000), "Code mining is not visible in 1st line after character a before line break character");
	}

	@Test
	public void testCodeMiningMultiLine() {
		fViewer.getDocument().set("a\nbc");
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				return CompletableFuture.completedFuture(Collections.singletonList(new StaticContentLineCodeMining(new Position(0, 3), "long enough code mining to be wider than actual text", this)));
			}

			@Override
			public void dispose() {
			}
		} });
		StyledText widget = fViewer.getTextWidget();
		Assertions.assertFalse(new DisplayHelper() {
			@Override
			protected boolean condition() {
				try {
					return widget.getStyleRangeAtOffset(0) != null && widget.getStyleRangeAtOffset(0).metrics != null
							&& hasCodeMiningPrintedAfterTextOnLine(fViewer, 1);
				} catch (BadLocationException e) {
					e.printStackTrace();
					return true;
				}
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 1000), "Code mining is visible on 2nd line");
	}

	@Test
	public void testMultiLineHeaderCodeMining() {
		fViewer.getDocument().set("a\nb\n");
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new ICodeMiningProvider() {
			@Override
			public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
				try {
					List<ICodeMining> minings= new ArrayList<>();
					// used as indication when the code minings are finished with drawing - widget.getStyleRangeAtOffset(0).metrics
					minings.add(new StaticContentLineCodeMining(new Position(1, 1), "mining", this));
					minings.add(new LineHeaderCodeMining(1, fViewer.getDocument(), this) {
						@Override
						public String getLabel() {
							return "multiline first line\nmultiline second line\nmultiline third line\nmultiline fourth line";
						}
					});
					return CompletableFuture.completedFuture(minings);
				} catch (BadLocationException e) {
					e.printStackTrace();
					return null;
				}
			}

			@Override
			public void dispose() {
			}
		} });
		StyledText widget= fViewer.getTextWidget();
		Assertions.assertFalse(new DisplayHelper() {
			@Override
			protected boolean condition() {
				try {
					return widget.getStyleRangeAtOffset(0) != null && widget.getStyleRangeAtOffset(0).metrics != null && hasCodeMiningPrintedBelowLine(fViewer, 1);
				} catch (BadLocationException e) {
					e.printStackTrace();
					return false;
				}
			}
		}.waitForCondition(widget.getDisplay(), 1000), "Code mining is unexpectedly rendered below last line");
	}

	@Test
	public void testCodeMiningOnZeroWitdhCharacterAfterPosition() {
		codeMiningOnZeroWidthCharacter(true);
	}

	@Test
	public void testCodeMiningOnZeroWidthCharacterBeforePosition() {
		codeMiningOnZeroWidthCharacter(false);
	}

	private void codeMiningOnZeroWidthCharacter(boolean afterPosition) {
		char ZW_SPACE= '\u200b';
		String text= "a" + ZW_SPACE + "b";
		fViewer.getDocument().set(text);
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] {
				new AbstractCodeMiningProvider() {
					@Override
					public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
						List<ICodeMining> result= new ArrayList<>();
						result.add(new LineContentCodeMining(new Position(1, 1), afterPosition, this) {
							@Override
							public String getLabel() {
								return "ZWSP";
							}
						});
						return CompletableFuture.completedFuture(result);
					}
				}
		});
		fViewer.updateCodeMinings();
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				var tw= fViewer.getTextWidget();
				int off= afterPosition ? 1 : 0;
				StyleRange styleRange= tw.getStyleRangeAtOffset(off);
				if (styleRange != null && styleRange.metrics != null) {
					// code mining applied a style range with metrics at offset 1
					return true;
				} else {
					tw.redraw();
				}
				return false;
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 1000), "Line content code mining not rendered at zero width character");
	}

	@Test
	public void testCodeMiningSwitchingBetweenInLineAndLineHeader() {
		String ref= "REF-X";
		String text= "Here " + ref + " is a reference.";
		fViewer.getDocument().set(text);
		int index= text.indexOf(ref);

		// in-line mode
		AtomicReference<Boolean> useInLineCodeMinings= new AtomicReference<>(true);
		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] { new RefTestCodeMiningProvider(useInLineCodeMinings) });

		StyledText widget= fViewer.getTextWidget();
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return widget.getStyleRangeAtOffset(index) != null
						&& widget.isVisible() && widget.getLineVerticalIndent(0) == 0;
			}
		}.waitForCondition(widget.getDisplay(), 1000), "Line header code minigs were used. Expected in-line code minings instead.");

		// switch to line header mode
		useInLineCodeMinings.set(false);
		fViewer.updateCodeMinings();

		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return widget.getStyleRangeAtOffset(index) == null && widget.getLineVerticalIndent(0) > 0;
			}
		}.waitForCondition(widget.getDisplay(), 1000), "In-line code minigs were used (or no code minings at all). Expected line header code minings.");

		// switch back to in-line mode
		useInLineCodeMinings.set(true);
		fViewer.updateCodeMinings();

		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return widget.getStyleRangeAtOffset(index) != null && widget.getLineVerticalIndent(0) == 0;
			}
		}.waitForCondition(widget.getDisplay(), 1000), "Line header code minigs were used. Expected in-line code minings instead.");
	}

	@Test
	public void testLineHeaderCodeMiningPlaceholder() {
		String placeholderText= "Placeholder";
		String labelText= "Mining";
		Set<String> drawnLabels= Collections.synchronizedSet(new HashSet<>());
		CompletableFuture<String> resolvedLabel= new CompletableFuture<>();

		fViewer.setCodeMiningProviders(new ICodeMiningProvider[] {
				new AbstractCodeMiningProvider() {
					@Override
					public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer, IProgressMonitor monitor) {
						try {
							ICodeMining mining= new PlaceholderLineHeaderCodeMining(0, viewer.getDocument(), this, placeholderText) {

								@Override
								protected CompletableFuture<Void> doResolve(ITextViewer theViewer, IProgressMonitor theMonitor) {
									return resolvedLabel.thenAccept(this::setLabel);
								}

								@Override
								public Point draw(GC gc, StyledText textWidget, Color color, int x, int y) {
									drawnLabels.add(getLabelOrPlaceholder());
									return super.draw(gc, textWidget, color, x, y);
								}
							};

							return CompletableFuture.completedFuture(List.of(mining));
						} catch (BadLocationException e) {
							return CompletableFuture.failedFuture(e);
						}
					}
				}
		});

		fViewer.getDocument().set("Document");

		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return drawnLabels.contains(placeholderText);
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 1000), "Placeholder label was not rendered");

		resolvedLabel.complete(labelText);

		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return drawnLabels.contains(labelText);
			}
		}.waitForCondition(fViewer.getTextWidget().getDisplay(), 1000), "Resolved label was not rendered");
	}

	private static boolean hasCodeMiningPrintedBelowLine(ITextViewer viewer, int line) throws BadLocationException {
		StyledText widget= viewer.getTextWidget();
		IDocument document= viewer.getDocument();
		String delim= document.getLineDelimiter(line);
		int delimLen= 0;
		if (delim != null) {
			delimLen= delim.length();
		}
		int lineLength= document.getLineLength(line) - delimLen;
		if (lineLength < 0) {
			lineLength= 0;
		}
		int lineOffset= document.getLineOffset(line);
		int startx, starty;
		if (lineOffset + lineLength >= widget.getCharCount()) {
			Point loc= widget.getLocationAtOffset(lineOffset);
			startx= loc.x;
			starty= loc.y + widget.getLineHeight(lineOffset);
		} else {
			Rectangle lineBounds= widget.getTextBounds(lineOffset, lineOffset + lineLength);
			lineBounds.y= lineBounds.y + lineBounds.height;
			startx= lineBounds.x;
			starty= lineBounds.y;
		}

		Image image= new Image(widget.getDisplay(), (_, _, _) -> {
		}, (widget.getSize().x), (widget.getSize().y));
		try {
			GC gc= new GC(widget);
			gc.copyArea(image, 0, 0);
			gc.dispose();
			int zoom= DPIUtil.getDeviceZoom();
			ImageData imageData= image.getImageData(zoom);
			double zoomFactor= zoom / 100.0;
			for (int x= (int) (zoomFactor * startx + 1); x < imageData.width - FRAME_INSET; x++) {
				for (int y= (int) (zoomFactor * starty); y < imageData.height - 10 /*do not include the border*/; y++) {
					if (!imageData.palette.getRGB(imageData.getPixel(x, y)).equals(widget.getBackground().getRGB())) {
						// code mining printed
						return true;
					}
				}
			}

		} finally {
			image.dispose();
		}
		return false;
	}

	private static boolean hasCodeMiningPrintedAfterTextOnLine(ITextViewer viewer, int line) throws BadLocationException {
		StyledText widget = viewer.getTextWidget();
		IDocument document= viewer.getDocument();
		int lineLength= document.getLineLength(line) - 1;
		if (lineLength < 0) {
			lineLength= 0;
		}
		Rectangle secondLineBounds= null;
		int lineOffset= document.getLineOffset(line);
		if (lineOffset >= document.getLength()) {
			int off= document.getLength() - 1;
			secondLineBounds= widget.getTextBounds(off, off + lineLength);
			Point l= widget.getLocationAtOffset(lineOffset);
			int lineVerticalIndent= widget.getLineVerticalIndent(line);
			secondLineBounds.x= l.x;
			secondLineBounds.y= l.y - lineVerticalIndent;
		} else {
			secondLineBounds= widget.getTextBounds(lineOffset, lineOffset + lineLength);
		}

		Image image= new Image(widget.getDisplay(), (_, _, _) -> {
		}, (widget.getSize().x), (widget.getSize().y));
		GC gc = new GC(widget);
		gc.copyArea(image, 0, 0);
		gc.dispose();
		int zoom= DPIUtil.getDeviceZoom();
		ImageData imageData= image.getImageData(zoom);

		secondLineBounds.x += secondLineBounds.width; // look only area after text

		double zoomFactor= zoom / 100.0;
		for (int x= (int) (zoomFactor * (secondLineBounds.x + 1)); x < imageData.width - FRAME_INSET; x++) {
			for (int y= (int) (zoomFactor * (secondLineBounds.y)); y < zoomFactor * (secondLineBounds.y + secondLineBounds.height) && y < imageData.height; y++) {
				if (!imageData.palette.getRGB(imageData.getPixel(x, y)).equals(widget.getBackground().getRGB())) {
					// code mining printed
					image.dispose();
					return true;
				}
			}
		}
		image.dispose();
		return false;
	}

	private static class RefTestCodeMiningProvider extends AbstractCodeMiningProvider {

		private static final String REGEX_REF= "REF-X";

		private static final Pattern REGEX_PATTERN= Pattern.compile(REGEX_REF);

		private AtomicReference<Boolean> useInLineCodeMinings;

		public RefTestCodeMiningProvider(AtomicReference<Boolean> useInLineCodeMinings) {
			this.useInLineCodeMinings= useInLineCodeMinings;
		}

		@Override
		public CompletableFuture<List<? extends ICodeMining>> provideCodeMinings(ITextViewer viewer,
				IProgressMonitor monitor) {
			return CompletableFuture.supplyAsync(() -> {
				IDocument document= viewer.getDocument();

				if (document == null) {
					return Collections.emptyList();
				}

				return createCodeMiningsFor(document);
			});
		}

		List<ICodeMining> createCodeMiningsFor(IDocument document) {
			String documentContent= document.get();
			List<ICodeMining> minings= new ArrayList<>();

			Matcher regexMatcher= REGEX_PATTERN.matcher(documentContent);
			while (regexMatcher.find()) {
				int startIndex= regexMatcher.start();
				String title= "Building commercial quality plug-ins";

				if (useInLineCodeMinings.get()) {
					minings.add(new ReferenceInLineCodeMining(title + ": ", startIndex, this));
				} else {
					try {
						int offset= startIndex;
						int line= document.getLineOfOffset(offset);
						int lineOffset= document.getLineOffset(line);

						minings.add(new ReferenceLineHeaderCodeMining(title, line, offset - lineOffset,
								document, this));
					} catch (BadLocationException e) {
						e.printStackTrace();
					}
				}
			}

			return minings;
		}
	}

	/**
	 * A line header annotation reserves its vertical space while it is painted, so
	 * the lines that are out of view when the font changes must not be left with the
	 * space of the old font.
	 */
	@Test
	public void testReservedHeightFollowsAFontChange() {
		StringBuilder text= new StringBuilder();
		for (int i= 0; i < 200; i++) {
			text.append("line ").append(i).append('\n');
		}
		fViewer.getDocument().set(text.toString());
		StyledText widget= fViewer.getTextWidget();
		// let a line far below the view port reserve its space, then scroll back to
		// the top so that it is out of view when the font changes
		widget.setTopIndex(150);
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return reservesSpaceFrom(widget, 150);
			}
		}.waitForCondition(widget.getDisplay(), 3000), "no code mining below the view port");
		widget.setTopIndex(0);
		Assertions.assertTrue(new DisplayHelper() {
			@Override
			protected boolean condition() {
				return widget.getLineVerticalIndent(0) > 0;
			}
		}.waitForCondition(widget.getDisplay(), 3000), "no code mining was rendered");

		FontData[] enlarged= widget.getFont().getFontData();
		for (FontData data : enlarged) {
			data.setHeight(data.getHeight() * 2);
		}
		Font biggerFont= new Font(widget.getDisplay(), enlarged);
		try {
			widget.setFont(biggerFont);
			// a settle time rather than a condition: waiting for a single line to take
			// the new size lets the ones out of view keep the old one unnoticed
			DisplayHelper.sleep(widget.getDisplay(), 500);

			int reserving= 0;
			for (int line= 0; line < widget.getLineCount(); line++) {
				int reserved= widget.getLineVerticalIndent(line);
				if (reserved > 0) {
					reserving++;
					Assertions.assertEquals(widget.getLineHeight(), reserved,
							"line " + line + " still reserves the space of the previous font");
				}
			}
			Assertions.assertTrue(reserving > 0, "no line reserved space for a code mining");
		} finally {
			widget.setFont(null);
			biggerFont.dispose();
		}
	}

	private static class ReferenceInLineCodeMining extends LineContentCodeMining {

		public ReferenceInLineCodeMining(String label, int positionOffset, ICodeMiningProvider provider) {
			super(new Position(positionOffset, 1), true, provider);
			this.setLabel(label);
		}

	}

	/**
	 * Reserving the space of a code mining moves the view port by a line or two, so which line ends
	 * up on top after a scroll is not fixed.
	 */
	private static boolean reservesSpaceFrom(StyledText widget, int firstLine) {
		for (int line= firstLine; line < widget.getLineCount(); line++) {
			if (widget.getLineVerticalIndent(line) > 0) {
				return true;
			}
		}
		return false;
	}

	private static class ReferenceLineHeaderCodeMining extends LineHeaderCodeMining {

		public ReferenceLineHeaderCodeMining(String label, int beforeLineNumber, int columnInLine,
				IDocument document, ICodeMiningProvider provider) throws BadLocationException {
			super(calculatePosition(beforeLineNumber, columnInLine, document), provider, null);
			this.setLabel(label);
		}

		private static Position calculatePosition(int beforeLineNumber, int columnInLine, IDocument document)
				throws BadLocationException {
			Position pos= Positions.of(beforeLineNumber, document, true);
			pos.setOffset(pos.offset + columnInLine);
			return pos;
		}

	}
}
