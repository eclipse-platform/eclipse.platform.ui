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
package org.eclipse.jface.text.codemining;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.events.MouseEvent;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;

import org.eclipse.core.runtime.IProgressMonitor;

import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.Position;

/**
 * A code mining represents a content (ex: label, icons) that should be shown along with source
 * text, like the number of references, a way to run tests (with run/debug icons), etc.
 *
 * A code mining is unresolved when no content (ex: label, icons) is associated to it. For
 * performance reasons the creation of a code mining and resolving should be done to two stages.
 *
 * @since 3.13
 */
public interface ICodeMining {

	/**
	 * Returns the line position where code mining must be displayed in the line spacing area.
	 *
	 * @return the line position where code mining must be displayed in the line spacing area.
	 */
	Position getPosition();

	/**
	 * Returns the owner provider which has created this mining.
	 *
	 * @return the owner provider which has created this mining.
	 */
	ICodeMiningProvider getProvider();

	/**
	 * Returns the label may be set early in the class lifecycle, or upon completion of the future
	 * provided by {@link #resolve(ITextViewer, IProgressMonitor)} operation.
	 *
	 * <p>
	 * The returned label can have several values:
	 * </p>
	 * <ul>
	 * <li><code>null</code> when mining is not resolved</li>
	 * <li><code>null</code> when mining is resolved means that mining was resolved with an error and it will not
	 * be displayed.</li>
	 * <li>empty when mining is resolved means that mining will not be displayed</li>
	 * <li>non empty when mining must be displayed</li>
	 * </ul>
	 *
	 * @return the label may be set early in the class lifecycle, or upon completion of the future
	 *         provided by {@link #resolve(ITextViewer, IProgressMonitor)} operation.
	 */
	String getLabel();

	/**
	 * Returns the placeholder label, which is displayed while {@link #getLabel()} returns
	 * {@code null} and the mining is not yet {@linkplain #isResolved() resolved}.
	 * <p>
	 * If the placeholder label is {@code null} or empty, no placeholder is displayed.
	 * <p>
	 * A placeholder label can be used to prevent editor jumping for code minings with expensive
	 * {@link #resolve(ITextViewer, IProgressMonitor)} implementations, especially for
	 * {@linkplain LineHeaderCodeMining}s. To actually prevent editor jumping, the placeholder
	 * should have the same number of lines as the resolved label. If the mining resolves to a
	 * {@code null} or empty label, the placeholder disappears and the lines it occupied are removed
	 * again.
	 * <p>
	 * This method may be called from any thread, including the UI thread, possibly several times.
	 * Implementations must not block the calling thread and should return a pre-computed value.
	 * <p>
	 * When implemented to return a non-empty value, the code mining implementation must adhere to
	 * the following contract for {@link #getLabel()}:
	 * <ul>
	 * <li>{@link #getLabel()} must return {@code null} until the label is computed. The placeholder
	 * is only used while {@link #getLabel()} returns {@code null} and the mining is not
	 * {@linkplain #isResolved() resolved}. If a non-{@code null} label is set before resolving, the
	 * placeholder is never displayed.</li>
	 * <li>The label must be set during resolution, i.e. after
	 * {@link #resolve(ITextViewer, IProgressMonitor)} is invoked and before the future returned by
	 * it completes.</li>
	 * <li>If resolution fails or is cancelled, the label should remain {@code null}. The mining is
	 * then treated as resolved with an error, see {@link #getLabel()}.</li>
	 * </ul>
	 *
	 * @return the placeholder label, may be {@code null} or empty.
	 * @since 3.33
	 */
	default String getPlaceholderLabel() {
		return null;
	}

	/**
	 * Returns the future to resolve the content of mining, or
	 * {@link CompletableFuture#completedFuture(Object)} if no such resolution is necessary (in
	 * which case {#isResolved()} is expected to return <code>true</code>).
	 * <p>
	 * If {@link #getPlaceholderLabel()} returns a non-empty value, then the value of
	 * {@link #getLabel()} must be set after this method is invoked but before the future returned
	 * by it completes.
	 *
	 * @param viewer the viewer, can be null
	 * @param monitor the monitor.
	 * @return the future to resolve the content of mining, or
	 *         {@link CompletableFuture#completedFuture(Object)} if no such resolution is necessary
	 *         (in which case {#isResolved()} is expected to return <code>true</code>).
	 */
	CompletableFuture<Void> resolve(ITextViewer viewer, IProgressMonitor monitor);

	/**
	 * Returns whether the content mining is resolved. If it is not resolved,
	 * {{@link #resolve(ITextViewer, IProgressMonitor)}} will be invoked later, triggering the
	 * future to resolve content.
	 *
	 * @return whether the content mining is resolved. If it is not resolved,
	 *         {{@link #resolve(ITextViewer, IProgressMonitor)}} will be invoked later, triggering
	 *         the future to resolve content.
	 */
	boolean isResolved();

	/**
	 * Draw the code mining.
	 *
	 * @param gc the graphics context
	 * @param textWidget the text widget to draw on
	 * @param color the color of the line
	 * @param x the x position of the annotation
	 * @param y the y position of the annotation
	 * @return the size of the draw of mining.
	 */
	Point draw(GC gc, StyledText textWidget, Color color, int x, int y);

	/**
	 * Returns the action to execute when mining is clicked and null otherwise.
	 *
	 * @return the action to execute when mining is clicked and null otherwise.
	 */
	Consumer<MouseEvent> getAction();

	/**
	 * Returns a consumer which is called when mouse is hovered over the code mining. If set, the
	 * implementor needs to take care of setting the cursor if wanted.
	 *
	 * @since 3.27
	 */
	default Consumer<MouseEvent> getMouseHover() {
		return e -> {
			if (e.widget instanceof StyledText st) {
				st.setCursor(st.getDisplay().getSystemCursor(SWT.CURSOR_HAND));
			}
		};
	}

	/**
	 * Returns a consumer which is called when mouse is moved out of code mining. If set, the
	 * implementor needs to take care of resetting the cursor.
	 *
	 * @since 3.27
	 */
	default Consumer<MouseEvent> getMouseOut() {
		return e -> {
			if (e.widget instanceof StyledText st) {
				st.setCursor(null);
			}
		};
	}

	/**
	 * Returns a consumer which is called when mouse is moved inside the code mining.
	 *
	 * @since 3.27
	 */
	default Consumer<MouseEvent> getMouseMove() {
		return null;
	}

	/**
	 * Dispose the mining. Typically shuts down or cancels all related asynchronous operations.
	 */
	void dispose();
}
