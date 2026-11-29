/*******************************************************************************
 * Copyright (c) 2017, 2025 Stephan Wahlbrink and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Stephan Wahlbrink <sw@wahlbrink.eu>
 *******************************************************************************/
package org.eclipse.jface.text.tests.contentassist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ST;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

import org.eclipse.core.runtime.Platform;

import org.eclipse.text.tests.Accessor;

import org.eclipse.jface.text.IDocument;
import org.eclipse.jface.text.contentassist.ContentAssistant;
import org.eclipse.jface.text.contentassist.IContentAssistant;
import org.eclipse.jface.text.contentassist.IContextInformationValidator;


public class ContextInformationTest extends AbstractContentAssistTest {


	private Shell infoShell;


	private ContentAssistant createBarContentAssist() {
		ContentAssistant contentAssistant= new ContentAssistant();
		contentAssistant.setContentAssistProcessor(new BarContentAssistProcessor(), IDocument.DEFAULT_CONTENT_TYPE);
		return contentAssistant;
	}

	@Test
	public void testContextInfo() throws Exception {
		setupSourceViewer(createBarContentAssist(), BarContentAssistProcessor.PROPOSAL);

		selectAndReveal(4, 0);
		processEvents();

		final List<Shell> beforeShells= getCurrentShells();
		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 0", getInfoText(this.infoShell));

		selectAndReveal(8, 0);
		processEvents();

		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 1", getInfoText(this.infoShell));
	}

	@Test
	public void testContextInfo_hide_Bug512251() throws Exception {
		setupSourceViewer(createBarContentAssist(), BarContentAssistProcessor.PROPOSAL);

		selectAndReveal(4, 0);
		processEvents();

		final List<Shell> beforeShells= getCurrentShells();
		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);

		selectAndReveal(8, 0);
		processEvents();

		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);

		// ITextEditorActionConstants.DELETE_LINE
		getDocument().set("");

		new Accessor(getContentAssistant(), ContentAssistant.class).invoke("hide");
	}

	@Test
	public void testContextInfo_hide_focusOut() throws Exception {
		// opens source viewer shell:
		setupSourceViewer(createBarContentAssist(), BarContentAssistProcessor.PROPOSAL);

		selectAndReveal(4, 0);
		processEvents();

		final List<Shell> beforeShells= getCurrentShells();
		// opens content assist shell:
		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 0", getInfoText(this.infoShell));

		selectAndReveal(8, 0);
		processEvents();

		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 1", getInfoText(this.infoShell));

		// Hide all
		getButton().setFocus();
		// hides and disposes Shell (by org.eclipse.jface.text.contentassist.ContentAssistant.hide()):
		processEvents();
		assumeFalse(Platform.OS_MACOSX.equals(Platform.getOS()), "Test fails on Mac: Bug 558989");
		assumeFalse(Platform.OS_LINUX.equals(Platform.getOS()), "Test fails on CentOS 8: See https://github.com/eclipse-platform/eclipse.platform.text/pull/162");
		assertTrue(this.infoShell.isDisposed(), "Shell not disposed:" + this.infoShell);
	}

	@Test
	public void testContextInfo_hide_keyEsc() throws Exception {
		setupSourceViewer(createBarContentAssist(), BarContentAssistProcessor.PROPOSAL);

		selectAndReveal(4, 0);
		processEvents();

		final List<Shell> beforeShells= getCurrentShells();
		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 0", getInfoText(this.infoShell));

		selectAndReveal(8, 0);
		processEvents();

		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 1", getInfoText(this.infoShell));

		emulatePressEscKey();
		processEvents();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 0", getInfoText(this.infoShell));

		emulatePressEscKey();
		processEvents();
		assertTrue(this.infoShell.isDisposed() || !this.infoShell.isVisible());
	}

	@Test
	public void testContextInfo_hide_validRange() throws Exception {
		setupSourceViewer(createBarContentAssist(), BarContentAssistProcessor.PROPOSAL + '\n');

		selectAndReveal(4, 0);
		processEvents();

		final List<Shell> beforeShells= getCurrentShells();
		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 0", getInfoText(this.infoShell));

		selectAndReveal(8, 0);
		processEvents();

		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 1", getInfoText(this.infoShell));

		emulatePressArrowKey(SWT.ARROW_LEFT);
		processEvents();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 0", getInfoText(this.infoShell));

		emulatePressArrowKey(SWT.ARROW_DOWN);
		processEvents();
		assertTrue(this.infoShell.isDisposed() || !this.infoShell.isVisible());
	}


	@Test
	public void testContextInfo_belowPopupDoesNotCoverNextCaretLine() throws Exception {
		openBelowContextInfoOnFirstLine();

		emulatePressArrowKey(SWT.ARROW_DOWN);
		processEvents();
		assertEquals("idx= 0", getInfoText(this.infoShell));
		assertPopupBelowCaretLine();

		emulatePressArrowKey(SWT.ARROW_DOWN);
		processEvents();
		assertEquals("idx= 0", getInfoText(this.infoShell));
		assertPopupBelowCaretLine();
	}

	@Test
	public void testContextInfo_belowPopupFollowsCaretOfSelection() throws Exception {
		openBelowContextInfoOnFirstLine();

		// Shift+Down: the selection start stays on the first line, the caret goes to the next line.
		getSourceViewer().getTextWidget().invokeAction(ST.SELECT_LINE_DOWN);
		postSourceViewerKeyEvent(SWT.ARROW_DOWN, SWT.SHIFT, ST.VerifyKey);
		processEvents();
		assertEquals("idx= 0", getInfoText(this.infoShell));
		assertPopupBelowCaretLine();
	}

	@Test
	public void testContextInfo_belowPopupDoesNotCoverNewLineWhileTyping() throws Exception {
		openBelowContextInfoOnFirstLine();

		typeKey('\r', "\n");
		assertEquals(1, getSourceViewer().getTextWidget().getLineAtOffset(getSourceViewer().getTextWidget().getCaretOffset()));
		assertEquals("idx= 0", getInfoText(this.infoShell));
		assertPopupBelowCaretLine();

		typeKey('x', "x");
		assertEquals("idx= 0", getInfoText(this.infoShell));
		assertPopupBelowCaretLine();
	}

	/**
	 * Sends the key event first and changes the text after it, as typing does. The validation that
	 * the key event queues runs after the text change.
	 */
	private void typeKey(char character, String text) {
		StyledText widget= getSourceViewer().getTextWidget();
		Event event= new Event();
		event.type= ST.VerifyKey;
		event.widget= widget;
		event.display= widget.getDisplay();
		event.character= character;
		event.doit= true;
		widget.notifyListeners(ST.VerifyKey, event);
		int caretOffset= widget.getCaretOffset();
		widget.replaceTextRange(caretOffset, 0, text);
		widget.setCaretOffset(caretOffset + text.length());
		processEvents();
	}

	private void openBelowContextInfoOnFirstLine() {
		ContentAssistant contentAssistant= new ContentAssistant();
		contentAssistant.setContextInformationPopupOrientation(IContentAssistant.CONTEXT_INFO_BELOW);
		contentAssistant.setContentAssistProcessor(new BarContentAssistProcessor() {
			@Override
			public IContextInformationValidator getContextInformationValidator() {
				// The context stays valid on the next lines, as in a multi-line call or struct literal.
				return new ContextInformationValidator() {
					@Override
					public boolean isContextInformationValid(int offset) {
						return this.contextInfo != null && offset >= this.textOffset;
					}
				};
			}
		}, IDocument.DEFAULT_CONTENT_TYPE);
		setupSourceViewer(contentAssistant, BarContentAssistProcessor.PROPOSAL + "\n\n\n");
		// Put the shell at the top of its monitor, so that the popup has space below the lines.
		Shell viewerShell= getSourceViewer().getTextWidget().getShell();
		Rectangle monitorArea= viewerShell.getMonitor().getClientArea();
		viewerShell.setLocation(monitorArea.x, monitorArea.y);
		processEvents();

		selectAndReveal(4, 0);
		processEvents();

		final List<Shell> beforeShells= getCurrentShells();
		triggerContextInformation();
		this.infoShell= findNewShell(beforeShells);
		assertEquals("idx= 0", getInfoText(this.infoShell));
		assertPopupBelowCaretLine();
	}

	private void assertPopupBelowCaretLine() {
		StyledText widget= getSourceViewer().getTextWidget();
		int caretOffset= widget.getCaretOffset();
		Point caret= widget.toDisplay(widget.getLocationAtOffset(caretOffset));
		int lineBottom= caret.y + widget.getLineHeight(caretOffset);
		Rectangle popup= this.infoShell.getBounds();
		assertEquals(lineBottom, popup.y,
				"Popup " + popup + " is not below caret line " + widget.getLineAtOffset(caretOffset) + " (y " + caret.y + " to " + lineBottom + ")");
	}


	static String getInfoText(final Shell shell) {
		assertTrue(shell.isVisible());
		Control[] children= shell.getChildren();
		for (Control child : children) {
			if (child instanceof Text) {
				return ((Text) child).getText();
			}
			if (child instanceof StyledText) {
				return ((StyledText) child).getText();
			}
		}
		return null;
	}

}
