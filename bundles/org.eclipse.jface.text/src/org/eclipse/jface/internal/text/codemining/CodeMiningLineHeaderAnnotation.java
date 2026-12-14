/**
 *  Copyright (c) 2017, 2022 Angelo ZERR.
 *
 *  This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  which accompanies this distribution, and is available at
 *  https://www.eclipse.org/legal/epl-2.0/
 *
 *  SPDX-License-Identifier: EPL-2.0
 *
 *  Contributors:
 *  Angelo Zerr <angelo.zerr@gmail.com> - [CodeMining] Provide CodeMining support with CodeMiningManager - Bug 527720
 */
package org.eclipse.jface.internal.text.codemining;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;

import org.eclipse.core.runtime.IProgressMonitor;

import org.eclipse.jface.text.Position;
import org.eclipse.jface.text.codemining.ICodeMining;
import org.eclipse.jface.text.source.ISourceViewer;
import org.eclipse.jface.text.source.inlined.LineHeaderAnnotation;

/**
 * Code Mining annotation in line header.
 *
 * @since 3.13
 */
public class CodeMiningLineHeaderAnnotation extends LineHeaderAnnotation implements ICodeMiningAnnotation {
	private static final String SEPARATOR= " | "; //$NON-NLS-1$
	private static final Pattern LINE_BREAK= Pattern.compile("\\r?\\n|\\r"); //$NON-NLS-1$

	/**
	 * List of resolved minings which contains current resolved minings and last resolved minings
	 * and null if mining is not resolved.
	 */
	private volatile ICodeMining[] fResolvedMinings;

	/** Immutable snapshot of the current minings, replaced on each update. */
	private volatile List<ICodeMining> fMinings;

	/**
	 * List of drawn minings
	 */
	private final List<DrawnMining> fDrawnMinings;

	/**
	 * The current progress monitor
	 */
	private IProgressMonitor fMonitor;

	/**
	 * Code mining annotation constructor.
	 *
	 * @param position the position
	 * @param viewer the viewer
	 */
	public CodeMiningLineHeaderAnnotation(Position position, ISourceViewer viewer) {
		this(position, viewer, null, null, null);
	}

	/**
	 * Code mining annotation constructor.
	 *
	 * @param position the position
	 * @param viewer the viewer
	 * @param onMouseHover the consumer to be called on mouse hover. If set, the implementor needs
	 *            to take care of setting the cursor if wanted.
	 * @param onMouseOut the consumer to be called on mouse out. If set, the implementor needs to
	 *            take care of resetting the cursor.
	 * @param onMouseMove the consumer to be called on mouse move
	 */
	public CodeMiningLineHeaderAnnotation(Position position, ISourceViewer viewer, Consumer<MouseEvent> onMouseHover, Consumer<MouseEvent> onMouseOut, Consumer<MouseEvent> onMouseMove) {
		super(position, viewer, onMouseHover, onMouseOut, onMouseMove);
		fResolvedMinings= null;
		fMinings= List.of();
		fDrawnMinings= new ArrayList<>();
	}

	@Override
	public int getHeight() {
		return getHeight(null);
	}

	public int getHeight(GC gc) {
		List<ICodeMining> minings= fMinings;
		return hasAtLeastOneDrawableMining(minings, fResolvedMinings) ? getMultilineHeight(gc, minings, super.getTextWidget(), super.getHeight()) : 0;
	}

	private static String firstLine(String label) {
		for (int i= 0; i < label.length(); i++) {
			char c= label.charAt(i);
			if (c == '\r' || c == '\n') {
				return label.substring(0, i);
			}
		}
		return label;
	}

	static int getMultilineHeight(GC gc, List<ICodeMining> minings, StyledText styledText, int superHeight) {
		int numLinesOfAllMinings= 0;
		boolean ignoreFirstLine= false;
		int sumLineHeight= 0;
		for (int i= 0; i < minings.size(); i++) {
			ICodeMining mining= minings.get(i);
			String label= CodeMiningManager.getLabelOrPlaceholder(mining);
			if (label == null) {
				continue;
			}
			String[] splitted= LINE_BREAK.split(label);
			int numLines= splitted.length;
			if (ignoreFirstLine && numLines > 0) {
				numLines--;
			}
			numLinesOfAllMinings+= numLines;
			if (gc != null) {
				sumLineHeight= calculateLineHeight(minings, gc, styledText, ignoreFirstLine, sumLineHeight, i, splitted);
			}
			ignoreFirstLine= true;
		}
		if (sumLineHeight == 0 && numLinesOfAllMinings == 0) {
			return superHeight;
		}
		if (gc != null) {
			return sumLineHeight;
		} else {
			int lineHeight= styledText != null ? styledText.getLineHeight() : 0;
			int result= numLinesOfAllMinings * (lineHeight + (styledText != null ? styledText.getLineSpacing() : 0));
			return result;
		}
	}

	private static int calculateLineHeight(List<ICodeMining> minings, GC gc, StyledText styledText, boolean ignoreFirstLine, int sumLineHeight, int miningIndex, String[] splitted) {
		int styledTextLineHeight= 0;
		if (styledText != null) {
			styledTextLineHeight= styledText.getLineHeight();
		}
		for (int j= 0; j < splitted.length; j++) {
			String line= splitted[j];
			if (j == 0 && ignoreFirstLine) {
				continue;
			}
			if (styledText != null) {
				sumLineHeight+= styledTextLineHeight + styledText.getLineSpacing();
			} else {
				if (j == splitted.length - 1 && miningIndex + 1 < minings.size()) { // last line, take first line from next mining
					String nextLabel= CodeMiningManager.getLabelOrPlaceholder(minings.get(miningIndex + 1));
					if (nextLabel != null) {
						String firstFromNext= firstLine(nextLabel);
						line+= firstFromNext;
					}
				}
				Point ext= gc.textExtent(line);
				sumLineHeight+= ext.y;
			}
		}
		return sumLineHeight;
	}

	/**
	 * Returns <code>true</code> if the annotation has at least one mining which has a non-empty
	 * label (or placeholder label) and <code>false</code> otherwise.
	 *
	 * @return <code>true</code> if the annotation has at least one mining which has a non-empty
	 *         label (or placeholder label) and <code>false</code> otherwise.
	 */
	static boolean hasAtLeastOneDrawableMining(List<ICodeMining> minings, ICodeMining[] resolvedMinings) {
		for (ICodeMining mining : minings) {
			if (CodeMiningDrawHelper.isDrawableMining(mining)) {
				return true;
			}
		}

		if (resolvedMinings == null || resolvedMinings.length == 0) {
			return false;
		}
		for (ICodeMining resolved : resolvedMinings) {
			if (CodeMiningDrawHelper.isDrawableMining(resolved)) {
				return true;
			}
		}
		return false;
	}

	@Override
	public void update(List<ICodeMining> minings, IProgressMonitor monitor) {
		List<ICodeMining> oldMinings= fMinings;
		ICodeMining[] resolvedMinings= fResolvedMinings;
		if (resolvedMinings == null || (resolvedMinings.length != minings.size())) {
			// size of resolved minings are different from size of minings to update, initialize it with size of minings to update
			resolvedMinings= new ICodeMining[minings.size()];
		}
		// fill valid resolved minings with old minings.
		int length= Math.min(oldMinings.size(), minings.size());
		for (int i= 0; i < length; i++) {
			ICodeMining mining= oldMinings.get(i);
			if (mining.getLabel() != null) {
				resolvedMinings[i]= mining;
			}
		}
		fResolvedMinings= resolvedMinings;
		fMonitor= monitor;
		fMinings= List.copyOf(minings);
		fHoveredMining= null;
		disposeMinings(oldMinings);
	}

	@Override
	public void markDeleted(boolean deleted) {
		super.markDeleted(deleted);
		if (deleted) {
			List<ICodeMining> oldMinings= fMinings;
			fMinings= List.of();
			fResolvedMinings= null;
			disposeMinings(oldMinings);
		}
	}

	static void disposeMinings(List<ICodeMining> minings) {
		CodeMiningManager.disposeMinings(minings);
	}

	@Override
	public void draw(GC gc, StyledText textWidget, int offset, int length, Color color, int x, int y) {
		int singleLineHeight= super.getHeight();
		draw(fMinings, fDrawnMinings, singleLineHeight, fResolvedMinings, fHoveredMining, gc, textWidget, color, x, y, this::redraw);
	}

	static void draw(List<ICodeMining> minings, List<DrawnMining> fDrawnMinings, int singleLineHeight, ICodeMining[] fResolvedMinings, ICodeMining hoveredMining, GC gc, StyledText textWidget, Color color,
			int x, int y, Runnable redrawRunnable) {
		int nbDraw= 0;
		int separatorWidth= -1;
		fDrawnMinings.clear();
		int lineSpacing= textWidget.getLineSpacing();
		Runnable redrawOnce= CodeMiningDrawHelper.once(redrawRunnable);
		for (int i= 0; i < minings.size(); i++) {
			ICodeMining mining= CodeMiningDrawHelper.chooseMiningToDraw(minings.get(i), i, fResolvedMinings, redrawOnce);
			if (mining == null) {
				continue;
			}
			if (nbDraw > 0) {
				gc.drawText(SEPARATOR, x, y);
				if (separatorWidth == -1) {
					separatorWidth= gc.stringExtent(SEPARATOR).x;
				}
				x+= separatorWidth;
			}
			Point loc= CodeMiningDrawHelper.drawMining(mining, hoveredMining, gc, textWidget, color, x, y);
			if (loc != null) {
				fDrawnMinings.add(new DrawnMining(new Rectangle(x, y, loc.x, loc.y), mining));
				x+= loc.x;
				if (loc.y > singleLineHeight) {
					y+= loc.y + lineSpacing - singleLineHeight;
				}
			}
			nbDraw++;
		}
	}

	@Override
	public void redraw() {
		// redraw codemining annotation is done only if all current minings are resolved.
		for (ICodeMining mining : fMinings) {
			if (!mining.isResolved()) {
				// one of mining is not resolved, resolve it and then redraw the annotation.
				mining.resolve(getViewer(), fMonitor).whenCompleteAsync((result, error) -> {
					if (error == null || CodeMiningManager.hasPlaceholder(mining)) {
						this.redraw();
					}
				});
				return;
			}
		}
		// all minings are resolved, redraw the annotation
		super.redraw();
	}

	/** The clickable mining currently under the mouse, or {@code null}. */
	private volatile ICodeMining fHoveredMining;

	private void updateHoveredMining(MouseEvent e) {
		setHoveredMining(CodeMiningDrawHelper.getClickableMiningAt(fDrawnMinings, e.x, e.y));
	}

	private void setHoveredMining(ICodeMining mining) {
		if (fHoveredMining != mining) {
			fHoveredMining= mining;
			// redraw so that the hovered mining is drawn with the hover color
			redraw();
		}
	}

	@Override
	public void onMouseHover(MouseEvent e) {
		super.onMouseHover(e);
		updateHoveredMining(e);
	}

	@Override
	public void onMouseMove(MouseEvent e) {
		super.onMouseMove(e);
		updateHoveredMining(e);
	}

	@Override
	public void onMouseOut(MouseEvent e) {
		super.onMouseOut(e);
		setHoveredMining(null);
	}

	@Override
	public Consumer<MouseEvent> getAction(MouseEvent e) {
		ICodeMining mining= CodeMiningManager.getValidCodeMiningAtLocation(fDrawnMinings, e.x, e.y);
		return mining != null ? mining.getAction() : null;
	}

	@Override
	public boolean isInVisibleLines() {
		return super.isInVisibleLines();
	}

	/**
	 * @since 3.31
	 */
	@Override
	public List<ICodeMining> getMinings() {
		return fMinings;
	}

	final ICodeMining[] getCachedMinings() {
		ICodeMining[] cached= fResolvedMinings;
		return cached == null ? new ICodeMining[0] : cached.clone();
	}
}
