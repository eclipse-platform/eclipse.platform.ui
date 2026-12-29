/**
 *  Copyright (c) 2017, 2018 Angelo ZERR.
 *
 *  This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  which accompanies this distribution, and is available at
 *  https://www.eclipse.org/legal/epl-2.0/
 *
 *  SPDX-License-Identifier: EPL-2.0
 *
 *  Contributors:
 *  Angelo Zerr <angelo.zerr@gmail.com> - [CodeMining] Provide inline annotations support - Bug 527675
 */
package org.eclipse.jface.text.source.inlined;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Consumer;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyleRange;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.events.ControlEvent;
import org.eclipse.swt.events.ControlListener;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.events.MouseListener;
import org.eclipse.swt.events.MouseMoveListener;
import org.eclipse.swt.events.PaintListener;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Device;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.FontMetrics;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.GlyphMetrics;
import org.eclipse.swt.widgets.Display;

import org.eclipse.core.runtime.Assert;

import org.eclipse.jface.internal.text.codemining.CodeMiningLineContentAnnotation;
import org.eclipse.jface.internal.text.codemining.CodeMiningLineHeaderAnnotation;

import org.eclipse.jface.text.BadLocationException;
import org.eclipse.jface.text.DocumentEvent;
import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.IDocumentListener;
import org.eclipse.jface.text.IRegion;
import org.eclipse.jface.text.ISynchronizable;
import org.eclipse.jface.text.ITextInputListener;
import org.eclipse.jface.text.ITextListener;
import org.eclipse.jface.text.ITextPresentationListener;
import org.eclipse.jface.text.ITextViewerExtension4;
import org.eclipse.jface.text.ITextViewerExtension5;
import org.eclipse.jface.text.IViewportListener;
import org.eclipse.jface.text.JFaceTextUtil;
import org.eclipse.jface.text.Position;
import org.eclipse.jface.text.Region;
import org.eclipse.jface.text.TextEvent;
import org.eclipse.jface.text.TextPresentation;
import org.eclipse.jface.text.source.Annotation;
import org.eclipse.jface.text.source.AnnotationPainter;
import org.eclipse.jface.text.source.IAnnotationModel;
import org.eclipse.jface.text.source.IAnnotationModelExtension;
import org.eclipse.jface.text.source.IAnnotationModelExtension2;
import org.eclipse.jface.text.source.ISourceViewer;

/**
 * Support to draw inlined annotations:
 *
 * <ul>
 * <li>line header annotation with {@link LineHeaderAnnotation}.</li>
 * <li>line content annotation with {@link LineContentAnnotation}.</li>
 * </ul>
 *
 * @since 3.13
 */
public class InlinedAnnotationSupport {

	/**
	 * The annotation inlined strategy ID.
	 */
	private static final String INLINED_STRATEGY_ID= "inlined"; //$NON-NLS-1$

	/**
	 * The StyledText font normal, bold, italic and bold itlaic both.
	 */
	private Font regularFont, boldFont, italicFont, boldItalicFont;

	/**
	 * Listener used to update {@link GlyphMetrics} width style for {@link LineContentAnnotation}.
	 */
	private ITextPresentationListener updateStylesWidth;

	/**
	 * Class to update {@link GlyphMetrics} width style for {@link LineContentAnnotation}.
	 */
	private class UpdateStylesWidth implements ITextPresentationListener {

		@Override
		public void applyTextPresentation(TextPresentation textPresentation) {
			IAnnotationModel annotationModel= fViewer.getAnnotationModel();
			if (annotationModel == null) {
				return;
			}
			IRegion region= textPresentation.getExtent();
			((IAnnotationModelExtension2) annotationModel)
					.getAnnotationIterator(region.getOffset(), region.getLength(), true, true)
					.forEachRemaining(annotation -> {
						if (annotation instanceof LineContentAnnotation ann) {
							StyleRange style= ann.updateStyle(null, fFontMetrics, fViewer, isAfterPosition(ann));
							if (style != null) {
								if (fViewer instanceof ITextViewerExtension5 projectionViewer) {
									IRegion annotationRegion= projectionViewer.widgetRange2ModelRange(new Region(style.start, style.length));
									style.start= annotationRegion.getOffset();
									style.length= annotationRegion.getLength();
								}
								textPresentation.mergeStyleRange(style);
							}
						}
					});
		}

		private static boolean isAfterPosition(LineContentAnnotation annotation) {
			if (annotation instanceof CodeMiningLineContentAnnotation a) {
				return a.isAfterPosition();
			}
			return false;
		}
	}

	/**
	 * Tracker of start/end offset of visible lines.
	 */
	private VisibleLines visibleLines;

	/**
	 * Class to track start/end offset of visible lines.
	 */
	private class VisibleLines implements IViewportListener, IDocumentListener, ControlListener, ITextListener, ITextInputListener {

		/** The document offsets of the first and the last visible line. */
		private record Range(int start, int end) {}

		/** Published as a whole, so that a reader never pairs a start with a foreign end. */
		private volatile Range range;

		public VisibleLines() {
			install();
			fViewer.getTextWidget().getDisplay().asyncExec(() -> {
				compute();
			});
		}

		@Override
		public void inputDocumentAboutToBeChanged(IDocument oldInput, IDocument newInput) {
			range= null;
			if (oldInput != null) {
				oldInput.removeDocumentListener(this);
			}
		}

		@Override
		public void inputDocumentChanged(IDocument oldInput, IDocument newInput) {
			range= null;
			if (newInput != null) {
				newInput.addDocumentListener(this);
			}
		}

		@Override
		public void viewportChanged(int verticalOffset) {
			compute();
		}

		@Override
		public void documentAboutToBeChanged(DocumentEvent event) {
			range= null;
		}

		@Override
		public void textChanged(TextEvent event) {
			// folding changes what is shown without a view port or document event
			range= null;
		}

		@Override
		public void documentChanged(DocumentEvent event) {
			Range current= range;
			if (current != null && event != null && event.fDocument != null && event.fDocument.getLength() > current.end()) {
				range= null;
			}
		}

		@Override
		public void controlMoved(ControlEvent e) {
			// Do nothing
		}

		@Override
		public void controlResized(ControlEvent e) {
			compute();
		}

		private void compute() {
			if (fViewer == null || fViewer.getDocument() == null || fViewer.getTextWidget() == null
					|| fViewer.getTextWidget().isDisposed()) {
				range= null;
				return;
			}
			range= new Range(getInclusiveTopIndexStartOffset(), getExclusiveBottomIndexEndOffset());
		}

		/**
		 * Returns the document offset of the upper left corner of the source viewer's view port,
		 * possibly including partially visible lines.
		 *
		 * @return the document offset if the upper left corner of the view port
		 */
		private int getInclusiveTopIndexStartOffset() {
			if (fViewer != null && fViewer.getTextWidget() != null && !fViewer.getTextWidget().isDisposed()) {
				int top= JFaceTextUtil.getPartialTopIndex(fViewer);
				try {
					IDocument document= fViewer.getDocument();
					return document.getLineOffset(top);
				} catch (BadLocationException x) {
					// Do nothing
				}
			}
			return -1;
		}

		/**
		 * Returns the first invisible document offset of the lower right corner of the source
		 * viewer's view port, possibly including partially visible lines.
		 *
		 * @return the first invisible document offset of the lower right corner of the view port
		 */
		private int getExclusiveBottomIndexEndOffset() {
			if (fViewer != null && fViewer.getTextWidget() != null && !fViewer.getTextWidget().isDisposed()) {
				int bottom= JFaceTextUtil.getPartialBottomIndex(fViewer);
				try {
					IDocument document= fViewer.getDocument();
					if (bottom >= document.getNumberOfLines()) {
						bottom= document.getNumberOfLines() - 1;
					}
					return document.getLineOffset(bottom) + document.getLineLength(bottom);
				} catch (BadLocationException x) {
					// Do nothing
				}
			}
			return -1;
		}

		/**
		 * Return whether the given offset is in visible lines.
		 *
		 * @param documentOffset the document relative offset
		 * @return <code>true</code> if the given offset is in visible lines and <code>false</code>
		 *         otherwise.
		 */
		boolean isInVisibleLines(int documentOffset) {
			Display display= fViewer.getTextWidget().getDisplay();
			if (display.getThread() == Thread.currentThread()) {
				// a scroll that reports no view port event, such as a programmatic one,
				// is only noticed by asking the widget again
				compute();
			} else if (range == null) {
				display.syncExec(this::compute);
			}
			// another thread may have invalidated the range in between
			Range current= range;
			return current != null && documentOffset >= current.start() && documentOffset <= current.end();
		}

		/**
		 * Uninstall visible lines
		 */
		void uninstall() {
			if (fViewer != null) {
				fViewer.removeViewportListener(this);
				fViewer.removeTextListener(this);
				fViewer.removeTextInputListener(this);
				inputDocumentAboutToBeChanged(fViewer.getDocument(), null);
				if (fViewer.getTextWidget() != null) {
					fViewer.getTextWidget().removeControlListener(this);
				}
			}
		}

		void install() {
			fViewer.addViewportListener(this);
			fViewer.addTextListener(this);
			fViewer.addTextInputListener(this);
			inputDocumentChanged(null, fViewer.getDocument());
			fViewer.getTextWidget().addControlListener(this);
		}
	}

	private class MouseTracker implements MouseMoveListener, MouseListener {

		private AbstractInlinedAnnotation fAnnotation;

		private Consumer<MouseEvent> fAction;

		private void update(MouseEvent e) {
			fAnnotation= null;
			fAction= null;
			AbstractInlinedAnnotation annotation= getInlinedAnnotationAtPoint(e.x, e.y);
			if (annotation != null) {
				Consumer<MouseEvent> action= annotation.getAction(e);
				if (action != null) {
					fAnnotation= annotation;
					fAction= action;
				}
			}
		}

		@Override
		public void mouseMove(MouseEvent e) {
			AbstractInlinedAnnotation oldAnnotation= fAnnotation;
			update(e);
			if (oldAnnotation != null) {
				if (oldAnnotation.equals(fAnnotation)) {
					fAnnotation.onMouseMove(e);
					return;
				} else {
					oldAnnotation.onMouseOut(e);
				}
			}
			if (fAnnotation != null) {
				fAnnotation.onMouseHover(e);
			}
		}

		@Override
		public void mouseDoubleClick(MouseEvent e) {
			// Do nothing
		}

		@Override
		public void mouseDown(MouseEvent e) {
			// Do nothing
		}

		@Override
		public void mouseUp(MouseEvent e) {
			if (e.button != 1) {
				return;
			}
			if (fAction != null) {
				fAction.accept(e);
			}
		}
	}

	/**
	 * The source viewer
	 */
	private ISourceViewer fViewer;

	/**
	 * The annotation painter to use to draw the inlined annotations.
	 */
	private AnnotationPainter fPainter;

	/**
	 * Holds the current inlined annotations; replaced from the code mining thread, so read it once.
	 */
	private volatile Set<AbstractInlinedAnnotation> fInlinedAnnotations;

	/**
	 * Keeps an update that is still running from adding annotations after uninstall.
	 */
	private volatile boolean fUninstalled;

	/**
	 * The mouse tracker used to support hover, click on inlined annotation.
	 */
	private final MouseTracker fMouseTracker= new MouseTracker();

	private FontMetrics fFontMetrics;

	/**
	 * The line height the reserved heights of the line header annotations were computed
	 * with, {@code 0} when none were computed yet.
	 */
	private int fReservedHeightsLineHeight;

	private boolean fReservedHeightsRefreshPending;

	/**
	 * Notices a changed line height of the text widget, as SWT reports none.
	 */
	private PaintListener fLineHeightTracker;

	/**
	 * Install the inlined annotation support for the given viewer.
	 *
	 * @param viewer  the source viewer
	 * @param painter the annotation painter to use to draw the inlined annotations.
	 */
	public void install(ISourceViewer viewer, AnnotationPainter painter) {
		Assert.isNotNull(viewer);
		Assert.isNotNull(painter);
		fViewer= viewer;
		fPainter= painter;
		fUninstalled= false;
		initPainter();
		StyledText text= fViewer.getTextWidget();
		if (text == null || text.isDisposed()) {
			return;
		}
		text.setData(INLINED_STRATEGY_ID, this);
		if (fViewer instanceof ITextViewerExtension4) {
			updateStylesWidth= new UpdateStylesWidth();
			((ITextViewerExtension4) fViewer).addTextPresentationListener(updateStylesWidth);
		}
		visibleLines= new VisibleLines();
		text.addMouseListener(fMouseTracker);
		text.addMouseMoveListener(fMouseTracker);
		Color c= painter.getInlineAnnotationColor();
		if (c == null) {
			c= text.getDisplay().getSystemColor(SWT.COLOR_DARK_GRAY);
		}
		setColor(c);
		GC gc= new GC(viewer.getTextWidget());
		gc.setFont(viewer.getTextWidget().getFont());
		fFontMetrics= gc.getFontMetrics();
		gc.dispose();
		fReservedHeightsLineHeight= lineHeight(text);
		fLineHeightTracker= e -> refreshReservedHeightsOnLineHeightChange();
		text.addPaintListener(fLineHeightTracker);
	}

	/**
	 * The height a line header annotation reserves per line of its label.
	 */
	private static int lineHeight(StyledText text) {
		return text.getLineHeight() + text.getLineSpacing();
	}

	/**
	 * A line header annotation reserves its vertical space while it is painted, so an
	 * annotation that is out of view keeps the space of the font it was last painted
	 * with. That leaves the lines below it misplaced until they are scrolled into
	 * view, which is why the reserved heights are refreshed here. SWT reports no font
	 * change, so the redraw such a change triggers is what this notices.
	 */
	private void refreshReservedHeightsOnLineHeightChange() {
		StyledText text= fViewer != null ? fViewer.getTextWidget() : null;
		if (text == null || text.isDisposed() || fReservedHeightsRefreshPending
				|| lineHeight(text) == fReservedHeightsLineHeight) {
			return;
		}
		fReservedHeightsRefreshPending= true;
		// the widget is painting itself with the new line height right now, so wait
		text.getDisplay().asyncExec(() -> {
			fReservedHeightsRefreshPending= false;
			if (!text.isDisposed()) {
				refreshReservedHeights(text);
			}
		});
	}

	private void refreshReservedHeights(StyledText text) {
		fReservedHeightsLineHeight= lineHeight(text);
		Set<AbstractInlinedAnnotation> annotations= fInlinedAnnotations;
		if (annotations == null) {
			return;
		}
		GC gc= new GC(text);
		try {
			for (AbstractInlinedAnnotation annotation : annotations) {
				if (!(annotation instanceof LineHeaderAnnotation header) || annotation.isMarkedDeleted()) {
					continue;
				}
				// only the lines that already reserve space, the others reserve it as
				// soon as they are painted
				int line= header.oldLine;
				if (line < 0 || line >= text.getLineCount() || text.getLineVerticalIndent(line) <= 0) {
					continue;
				}
				int height= header instanceof CodeMiningLineHeaderAnnotation mining ? mining.getHeight(gc)
						: header.getHeight();
				// a height of zero is left to the painting, which can tell an annotation
				// that lost its content from one that is not resolved yet
				if (height > 0) {
					text.setLineVerticalIndent(line, height);
				}
			}
		} finally {
			gc.dispose();
		}
	}

	/**
	 * Initialize painter with inlined drawing strategy.
	 */
	private void initPainter() {
		fPainter.addDrawingStrategy(INLINED_STRATEGY_ID, new InlinedAnnotationDrawingStrategy(this.fViewer));
		fPainter.addAnnotationType(AbstractInlinedAnnotation.TYPE, INLINED_STRATEGY_ID);
	}

	/**
	 * Set the color to use to draw the inlined annotations.
	 *
	 * @param color the color to use to draw the inlined annotations.
	 */
	public void setColor(Color color) {
		fPainter.setAnnotationTypeColor(AbstractInlinedAnnotation.TYPE, color);
	}

	/**
	 * Unisntall the inlined annotation support
	 */
	public void uninstall() {
		StyledText text= this.fViewer.getTextWidget();
		if (text != null && !text.isDisposed()) {
			text.removeMouseListener(this.fMouseTracker);
			text.removeMouseMoveListener(this.fMouseTracker);
			if (fLineHeightTracker != null) {
				text.removePaintListener(fLineHeightTracker);
			}
		}
		fLineHeightTracker= null;
		fReservedHeightsLineHeight= 0;
		if (fViewer != null) {
			if (fViewer instanceof ITextViewerExtension4) {
				((ITextViewerExtension4) fViewer).removeTextPresentationListener(updateStylesWidth);
			}
		}
		if (visibleLines != null) {
			visibleLines.uninstall();
			visibleLines= null;
		}
		fUninstalled= true;
		removeInlinedAnnotations();
		disposeFont();
		fViewer= null;
		fPainter= null;
	}

	/**
	 * Update the given inlined annotation.
	 *
	 * @param annotations the inlined annotation.
	 */
	public void updateAnnotations(Set<AbstractInlinedAnnotation> annotations) {
		ISourceViewer viewer= fViewer;
		if (viewer == null) {
			return;
		}
		IDocument document= viewer.getDocument();
		if (document == null) {
			// this case comes from when editor is closed before rendered is done.
			return;
		}
		IAnnotationModel annotationModel= viewer.getAnnotationModel();
		if (annotationModel == null) {
			return;
		}
		Map<AbstractInlinedAnnotation, Position> annotationsToAdd= new HashMap<>();
		Set<AbstractInlinedAnnotation> previousAnnotations= fInlinedAnnotations;
		List<AbstractInlinedAnnotation> annotationsToRemove= previousAnnotations != null
				? new ArrayList<>(previousAnnotations)
				: Collections.emptyList();
		// Loop for annotations to update
		for (AbstractInlinedAnnotation ann : annotations) {
			boolean known= annotationsToRemove.remove(ann);
			// An annotation a client removed from the annotation model behind our back is
			// still known here, but invisible, so add it again.
			if (!known || annotationModel.getPosition(ann) == null) {
				annotationsToAdd.put(ann, ann.getPosition());
			}
		}
		// Process annotations to remove
		for (AbstractInlinedAnnotation ann : annotationsToRemove) {
			// Mark annotation as deleted to ignore the draw
			ann.markDeleted(true);
		}
		// Update annotation model
		synchronized (getLockObject(annotationModel)) {
			if (fUninstalled) {
				return;
			}
			fInlinedAnnotations= annotations;
			if (annotationsToAdd.isEmpty() && annotationsToRemove.isEmpty()) {
				// None change, do nothing. Here the user could change position of codemining
				// range
				// (ex: user key press
				// "Enter"), but we don't need to redraw the viewer because change of position
				// is done by AnnotationPainter.
			} else {
				if (annotationModel instanceof IAnnotationModelExtension) {
					((IAnnotationModelExtension) annotationModel).replaceAnnotations(
							annotationsToRemove.toArray(new Annotation[annotationsToRemove.size()]), annotationsToAdd);
				} else {
					for (AbstractInlinedAnnotation ann : annotationsToRemove) {
						Set<AbstractInlinedAnnotation> latestAnnotations= fInlinedAnnotations;
						if (latestAnnotations == null || !latestAnnotations.contains(ann)) {
							annotationModel.removeAnnotation(ann);
						}
					}
					for (Entry<AbstractInlinedAnnotation, Position> mapEntry : annotationsToAdd.entrySet()) {
						if (fInlinedAnnotations != annotations) {
							return;
						}
						annotationModel.addAnnotation(mapEntry.getKey(), mapEntry.getValue());
					}
				}
			}
		}
	}

	/**
	 * Returns the existing codemining annotation with the given position information and null
	 * otherwise.
	 *
	 * @param pos the position
	 * @return the existing codemining annotation with the given position information and null
	 *         otherwise.
	 */
	@SuppressWarnings("unchecked")
	public <T extends AbstractInlinedAnnotation> T findExistingAnnotation(Position pos) {
		Set<AbstractInlinedAnnotation> annotations= fInlinedAnnotations;
		if (annotations == null) {
			return null;
		}
		for (AbstractInlinedAnnotation ann : annotations) {
			if (pos.equals(ann.getPosition()) && !ann.getPosition().isDeleted()) {
				try {
					return (T) ann;
				} catch (ClassCastException e) {
					// Do nothing
				}
			}
		}
		return null;
	}

	/**
	 * Returns the lock object for the given annotation model.
	 *
	 * @param annotationModel the annotation model
	 * @return the annotation model's lock object
	 */
	private Object getLockObject(IAnnotationModel annotationModel) {
		if (annotationModel instanceof ISynchronizable) {
			Object lock= ((ISynchronizable) annotationModel).getLockObject();
			if (lock != null) {
				return lock;
			}
		}
		return annotationModel;
	}

	/**
	 * Remove the inlined annotations.
	 */
	private void removeInlinedAnnotations() {

		IAnnotationModel annotationModel= fViewer.getAnnotationModel();
		if (annotationModel == null) {
			return;
		}

		synchronized (getLockObject(annotationModel)) {
			Set<AbstractInlinedAnnotation> annotations= fInlinedAnnotations;
			if (annotations == null) {
				return;
			}
			if (annotationModel instanceof IAnnotationModelExtension) {
				((IAnnotationModelExtension) annotationModel).replaceAnnotations(
						annotations.toArray(new Annotation[annotations.size()]), null);
			} else {
				for (AbstractInlinedAnnotation annotation : annotations) {
					annotationModel.removeAnnotation(annotation);
				}
			}
			fInlinedAnnotations= null;
		}
	}

	/**
	 * Returns the {@link AbstractInlinedAnnotation} from the given point and null otherwise.
	 *
	 * @param x      the x coordinate of the point
	 * @param y      the y coordinate of the point
	 * @return the {@link AbstractInlinedAnnotation} from the given point and null otherwise.
	 */
	private AbstractInlinedAnnotation getInlinedAnnotationAtPoint(int x, int y) {
		Set<AbstractInlinedAnnotation> annotations= fInlinedAnnotations;
		if (annotations != null) {
			for (AbstractInlinedAnnotation ann : annotations) {
				ann.setSupport(this);
				if (ann.contains(x, y) && isInVisibleLines(ann.getPosition().getOffset())) {
					return ann;
				}
			}
		}
		return null;
	}

	/**
	 * Return whether the given offset is in visible lines.
	 *
	 * @param documentOffset the document offset
	 * @return <code>true</code> if the given offset is in visible lines and <code>false</code>
	 *         otherwise.
	 */
	boolean isInVisibleLines(int documentOffset) {
		if (visibleLines == null) {
			// case of support has been uninstalled and mining must be drawn.
			return false;
		}
		return visibleLines.isInVisibleLines(documentOffset);
	}


	/**
	 * Returns the font according the specified <code>style</code> that the receiver will use to
	 * paint textual information.
	 *
	 * @param style the style of Font widget to get.
	 * @return the receiver's font according the specified <code>style</code>
	 */
	Font getFont(int style) {
		StyledText styledText= fViewer != null ? fViewer.getTextWidget() : null;
		if (styledText == null) {
			return null;
		}
		if (!styledText.getFont().equals(regularFont)) {
			disposeFont();
			regularFont= styledText.getFont();
		}
		Device device= styledText.getDisplay();
		switch (style) {
			case SWT.BOLD:
				if (boldFont != null) {
					return boldFont;
				}
				return boldFont= new Font(device, getFontData(style));
			case SWT.ITALIC:
				if (italicFont != null) {
					return italicFont;
				}
				return italicFont= new Font(device, getFontData(style));
			case SWT.BOLD | SWT.ITALIC:
				if (boldItalicFont != null) {
					return boldItalicFont;
				}
				return boldItalicFont= new Font(device, getFontData(style));
			default:
				return regularFont;
		}
	}

	/**
	 * Returns the font data array according the given style.
	 *
	 * @param style the style
	 * @return the font data array according the given style.
	 */
	FontData[] getFontData(int style) {
		FontData[] fontDatas= regularFont.getFontData();
		for (FontData fontData : fontDatas) {
			fontData.setStyle(style);
		}
		return fontDatas;
	}

	/**
	 * Dispose the font.
	 */
	void disposeFont() {
		if (boldFont != null) {
			boldFont.dispose();
		}
		if (italicFont != null) {
			italicFont.dispose();
		}
		if (boldItalicFont != null) {
			boldItalicFont.dispose();
		}
		boldFont= italicFont= boldItalicFont= null;
	}

	/**
	 * @return the contextual viewer (this one can change)
	 */
	ISourceViewer getViewer() {
		return this.fViewer;
	}

	static InlinedAnnotationSupport getSupport(StyledText widget) {
		return widget.getData(InlinedAnnotationSupport.INLINED_STRATEGY_ID) instanceof InlinedAnnotationSupport support ?
			support : null;
	}

	/** Compute one reservation for all annotations sharing a glyph, independent of paint order. */
	LineContentAnnotation.Layout getLayout(LineContentAnnotation annotation) {
		if (fViewer == null || fViewer.getAnnotationModel() == null) {
			return new LineContentAnnotation.Layout(annotation.getWidth(), 0, 0);
		}
		int host= annotation.getHostOffset(fViewer);
		if (host < 0) {
			return new LineContentAnnotation.Layout(annotation.getWidth(), 0, 0);
		}
		IRegion region= new Region(host, Math.min(2, fViewer.getTextWidget().getCharCount() - host));
		if (fViewer instanceof ITextViewerExtension5 projectionViewer) {
			region= projectionViewer.widgetRange2ModelRange(region);
		}
		List<LineContentAnnotation> sharing= new ArrayList<>();
		IAnnotationModel model= fViewer.getAnnotationModel();
		var iterator= region != null && model instanceof IAnnotationModelExtension2 indexedModel
				? indexedModel.getAnnotationIterator(region.getOffset(), region.getLength(), true, true)
				: model.getAnnotationIterator();
		iterator.forEachRemaining(candidate -> {
			if (candidate instanceof LineContentAnnotation content && content.getHostOffset(fViewer) == host) {
				sharing.add(content);
			}
		});
		if (!sharing.contains(annotation)) {
			sharing.add(annotation);
		}
		sharing.sort(Comparator.comparingInt((LineContentAnnotation content) -> content.getPosition().offset)
				.thenComparingInt(content -> content.getPosition().length));
		int width= 0, offset= 0, characterOffset= 0;
		for (LineContentAnnotation content : sharing) {
			if (content == annotation) {
				offset= width;
			}
			width+= content.getWidth();
			if (content.computeWidgetPosition(fViewer).offset == host) {
				characterOffset+= content.getWidth();
			}
		}
		return new LineContentAnnotation.Layout(width, offset, characterOffset);
	}
}
