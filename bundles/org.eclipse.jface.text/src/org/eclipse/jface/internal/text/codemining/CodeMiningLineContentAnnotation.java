/**
 *  Copyright (c) 2017 Angelo ZERR.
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
import org.eclipse.jface.text.source.inlined.LineContentAnnotation;

/**
 * Code Mining annotation in line content.
 *
 * @since 3.13
 */
public class CodeMiningLineContentAnnotation extends LineContentAnnotation implements ICodeMiningAnnotation {

	private static final String SEPARATOR= " | "; //$NON-NLS-1$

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

	private final boolean afterPosition;

	/**
	 * Code mining annotation constructor.
	 *
	 * @param position the position
	 * @param viewer   the viewer
	 */
	public CodeMiningLineContentAnnotation(Position position, ISourceViewer viewer) {
		this(position, viewer, false);
	}

	/**
	 * Code mining annotation constructor.
	 *
	 * @param position the position
	 * @param viewer the viewer
	 */
	public CodeMiningLineContentAnnotation(Position position, ISourceViewer viewer, boolean afterPosition) {
		this(position, viewer, afterPosition, null, null, null);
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
	public CodeMiningLineContentAnnotation(Position position, ISourceViewer viewer, boolean afterPosition, Consumer<MouseEvent> onMouseHover, Consumer<MouseEvent> onMouseOut,
			Consumer<MouseEvent> onMouseMove) {
		super(position, viewer, onMouseHover, onMouseOut, onMouseMove);
		fResolvedMinings= null;
		fMinings= List.of();
		fDrawnMinings= new ArrayList<>();
		this.afterPosition= afterPosition;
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
				// mining was resolved without an error.
				resolvedMinings[i]= mining;
			}
		}
		fResolvedMinings= resolvedMinings;
		fMonitor= monitor;
		fMinings= List.copyOf(minings);
		fHoveredMining= null;
		CodeMiningLineHeaderAnnotation.disposeMinings(oldMinings);
	}

	@Override
	public void markDeleted(boolean deleted) {
		super.markDeleted(deleted);
		if (deleted) {
			List<ICodeMining> oldMinings= fMinings;
			fMinings= List.of();
			fResolvedMinings= null;
			CodeMiningLineHeaderAnnotation.disposeMinings(oldMinings);
		}
	}

	@Override
	protected int drawAndComputeWidth(GC gc, StyledText textWidget, int offset, int length, Color color, int x, int y) {
		List<ICodeMining> minings= fMinings;
		ICodeMining[] resolvedMinings= fResolvedMinings;
		int nbDraw= 0;
		int originalX= x;
		int separatorWidth= -1;
		Runnable redrawRunnable= CodeMiningDrawHelper.once(this::redraw);
		fDrawnMinings.clear();
		for (int i= 0; i < minings.size(); i++) {
			ICodeMining mining= CodeMiningDrawHelper.chooseMiningToDraw(minings.get(i), i, resolvedMinings, redrawRunnable);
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
			Point loc= CodeMiningDrawHelper.drawMining(mining, fHoveredMining, gc, textWidget, color, x, y);
			fDrawnMinings.add(new DrawnMining(new Rectangle(x, y, loc.x, loc.y), mining));
			x+= loc.x;
			nbDraw++;
		}
		return x - originalX;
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

	public final boolean isAfterPosition() {
		return afterPosition;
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
