/*******************************************************************************
 * Copyright (c) 2024, 2025 Vector Informatik GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Vector Informatik GmbH - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.internal.findandreplace.overlay;

import static org.eclipse.ui.internal.findandreplace.FindReplaceTestUtil.processPendingEvents;
import static org.eclipse.ui.internal.findandreplace.FindReplaceTestUtil.waitForFocus;
import static org.eclipse.ui.internal.findandreplace.overlay.OverlayAccess.RESTRICT_FIND_REPLACE_OVERLAY_TO_TEXT_EDITORS_PREFERENCE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.util.Arrays;
import java.util.ResourceBundle;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ST;
import org.eclipse.swt.custom.StyledText;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;

import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.InstanceScope;

import org.eclipse.osgi.util.NLS;

import org.eclipse.text.tests.Accessor;

import org.eclipse.jface.bindings.keys.KeyStroke;
import org.eclipse.jface.viewers.ISelection;

import org.eclipse.jface.text.IFindReplaceTarget;
import org.eclipse.jface.text.IMultiTextSelection;
import org.eclipse.jface.text.ITextViewer;
import org.eclipse.jface.text.TextViewer;

import org.eclipse.ui.IWorkbenchPart;
import org.eclipse.ui.IWorkbenchPartSite;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.internal.findandreplace.FindReplaceMessages;
import org.eclipse.ui.internal.findandreplace.FindReplaceUITest;
import org.eclipse.ui.internal.findandreplace.SearchOptions;

import org.eclipse.ui.texteditor.FindReplaceAction;

public class FindReplaceOverlayTest extends FindReplaceUITest<OverlayAccess> {

	private static final String INSTANCE_SCOPE_NODE_NAME= "org.eclipse.ui.editors"; //$NON-NLS-1$

	private static final String USE_FIND_REPLACE_OVERLAY= "useFindReplaceOverlay"; //$NON-NLS-1$

	private static final Rectangle VIEWER_BOUNDS= new Rectangle(0, 0, 800, 400);

	private static final int WIDE_VIEWER_WIDTH= 1600;

	@Override
	public OverlayAccess openUIFromTextViewer(TextViewer viewer) {
		Accessor actionAccessor= new Accessor(getFindReplaceAction(), FindReplaceAction.class);
		actionAccessor.invoke("showOverlayInEditor");
		FindReplaceOverlay overlay= (FindReplaceOverlay) actionAccessor.get("overlay");
		OverlayAccess uiAccess= new OverlayAccess(getFindReplaceTarget(), overlay);
		waitForFocus(uiAccess::hasFocus, testInfo.getTestMethod().get().getName());
		return uiAccess;
	}

	@Override
	protected FindReplaceAction initializeFindReplaceAction() {
		return new FindReplaceAction(
				ResourceBundle.getBundle("org.eclipse.ui.texteditor.ConstructedEditorMessages"),
				"Editor.FindReplace.", createHostPart(getTextViewer()));
	}

	private static IWorkbenchPart createHostPart(TextViewer viewer) {
		// Nothing lays the viewer out in the workbench window's shell, where the test
		// creates it, whereas the overlay needs a host control of a reasonable size.
		viewer.getTextWidget().setBounds(VIEWER_BOUNDS);

		IWorkbenchPartSite site= Mockito.mock(IWorkbenchPartSite.class);
		when(site.getWorkbenchWindow()).thenReturn(PlatformUI.getWorkbench().getActiveWorkbenchWindow());
		IWorkbenchPart part= Mockito.mock(IWorkbenchPart.class);
		when(part.getSite()).thenReturn(site);
		when(part.getAdapter(ITextViewer.class)).thenReturn(viewer);
		when(part.getAdapter(IFindReplaceTarget.class)).thenReturn(viewer.getFindReplaceTarget());
		return part;
	}

	@Test
	public void testOverlayCanOnlyBeOpenedInPartExposingTextViewerWidget() {
		openTextViewer("line");

		assertTrue(FindReplaceOverlay.canOpenInPart(createHostPart(getTextViewer())));
		assertFalse(FindReplaceOverlay.canOpenInPart(Mockito.mock(IWorkbenchPart.class)));
		assertFalse(FindReplaceOverlay.canOpenInPart(null));
	}

	@Test
	public void testOverlayRejectsPartItCannotBeOpenedIn() {
		IWorkbenchPart partWithoutTextViewer= Mockito.mock(IWorkbenchPart.class);

		assertThrows(IllegalArgumentException.class, () -> new FindReplaceOverlay(partWithoutTextViewer, null));
	}

	@Test
	public void testShortcutHintReflectsFocusedInputField() {
		initializeTextViewerWithFindReplaceUI("line");
		OverlayAccess dialog= getDialog();

		String searchForwardHint= KeyStroke.getInstance(SWT.CR).format();

		// The search bar has focus right after opening: its own shortcut hint is shown.
		assertTrue(dialog.getSearchForwardToolTipText().contains(searchForwardHint));

		// Opening the replace bar moves focus there: the search-scoped hint disappears and the
		// replace-scoped hint (which happens to reuse the same shortcut) appears instead.
		dialog.openReplaceDialog();
		assertFalse(dialog.getSearchForwardToolTipText().contains(searchForwardHint));
		assertTrue(dialog.getReplaceToolTipText().contains(searchForwardHint));

		// Closing the replace bar returns focus to the search bar: its hint is shown again.
		dialog.closeReplaceDialog();
		assertTrue(dialog.getSearchForwardToolTipText().contains(searchForwardHint));
	}

	@Test
	public void testDirectionalSearchButtons() {
		initializeTextViewerWithFindReplaceUI("line\nline\nline\nline");
		OverlayAccess dialog= getDialog();

		dialog.setFindText("line");
		IFindReplaceTarget target= getFindReplaceTarget();

		assertEquals(0, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);

		dialog.pressSearch(true);
		assertEquals(5, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);

		dialog.pressSearch(true);
		assertEquals(10, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);

		dialog.pressSearch(false);
		assertEquals(5, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);

		dialog.pressSearch(true);
		assertEquals(10, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);

		dialog.pressSearch(false);
		assertEquals(5, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);

		dialog.pressSearch(false);
		assertEquals(0, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);
	}

	@Test
	public void testIncrementalSearchUpdatesAfterChangingOptions() {
		initializeTextViewerWithFindReplaceUI("alinee\naLinee\nline\nline");
		OverlayAccess dialog= getDialog();
		IFindReplaceTarget target= getFindReplaceTarget();
		dialog.setFindText("Line");
		assertEquals("line", target.getSelectionText());
		assertEquals(new Point(1, 4), target.getSelection());

		dialog.select(SearchOptions.CASE_SENSITIVE);
		assertEquals("Line", target.getSelectionText());
		assertEquals(new Point(8, 4), target.getSelection());

		dialog.unselect(SearchOptions.CASE_SENSITIVE);
		assertEquals(1, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);

		dialog.select(SearchOptions.WHOLE_WORD);
		assertEquals(14, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);

		dialog.unselect(SearchOptions.CASE_SENSITIVE);
		dialog.unselect(SearchOptions.WHOLE_WORD);
		assertEquals(1, (target.getSelection()).x);
		assertEquals(4, (target.getSelection()).y);
		assertEquals("line", target.getSelectionText());
	}

	@Test
	public void testCantOpenReplaceDialogInReadOnlyEditor() {
		openTextViewer("text");
		getTextViewer().setEditable(false);
		initializeFindReplaceUIForTextViewer();
		OverlayAccess dialog= getDialog();

		dialog.openReplaceDialog();
		assertFalse(dialog.isReplaceDialogOpen());
		reopenFindReplaceUIForTextViewer();
		dialog= getDialog();
		assertFalse(dialog.isReplaceDialogOpen());
	}

	@Test
	public void testRememberReplaceExpandState() {
		initializeTextViewerWithFindReplaceUI("text");
		OverlayAccess dialog= getDialog();

		dialog.openReplaceDialog();
		assertTrue(dialog.isReplaceDialogOpen());
		reopenFindReplaceUIForTextViewer();
		dialog= getDialog();
		assertTrue(dialog.isReplaceDialogOpen());

		dialog.closeReplaceDialog();
		reopenFindReplaceUIForTextViewer();
		dialog= getDialog();
		assertFalse(dialog.isReplaceDialogOpen());

		dialog.openReplaceDialog();
		getTextViewer().setEditable(false);
		reopenFindReplaceUIForTextViewer();
		dialog= getDialog();
		assertFalse(dialog.isReplaceDialogOpen());
	}

	@Test
	public void testSearchBackwardsWithRegEx() {
		initializeTextViewerWithFindReplaceUI("text text text");
		IFindReplaceTarget target= getFindReplaceTarget();

		OverlayAccess dialog= getDialog();
		dialog.select(SearchOptions.REGEX);
		dialog.setFindText("text");
		assertEquals(4, target.getSelection().y);
		dialog.pressSearch(true);
		assertEquals("text ".length(), target.getSelection().x);
		dialog.pressSearch(true);
		assertEquals("text text ".length(), target.getSelection().x);
		dialog.pressSearch(false);
		assertEquals("text ".length(), target.getSelection().x);
	}

	@Test
	public void testDisableOverlayViaPreference() {
		initializeTextViewerWithFindReplaceUI("");
		IEclipsePreferences preferences= InstanceScope.INSTANCE.getNode(INSTANCE_SCOPE_NODE_NAME);
		boolean useOverlayPreference= preferences.getBoolean(USE_FIND_REPLACE_OVERLAY, true);
		try {
			preferences.putBoolean(USE_FIND_REPLACE_OVERLAY, false);
			assertFalse(getDialog().isShown(), "dialog should be closed after changing preference");
		} finally {
			preferences.putBoolean(USE_FIND_REPLACE_OVERLAY, useOverlayPreference);
			reopenFindReplaceUIForTextViewer();
		}
	}

	@Test
	public void testOverlayIsOpenedByActionForPartExposingTextViewer() {
		// The part hosting the viewer is no text editor, so this also covers that the
		// action goes by what the part exposes rather than by its type.
		initializeTextViewerWithFindReplaceUI("");
		getDialog().close();
		assertFalse(getDialog().isShown());

		getFindReplaceAction().run();

		assertTrue(getDialog().isShown(), "the action should have opened the overlay");
	}

	/**
	 * User can restrict the overlay to text editors in case they have trouble with it elsewhere, so
	 * we need to ensure that for an editor that is not a StatusTextEditor, the dialog is opened.
	 * <p>
	 * The preference is meant as a temporary fallback for the overlay's generalization to parts
	 * other than text editors. Remove this test together with it.
	 */
	@Test
	public void testOverlayIsNotOpenedForNonTextEditorWhenRestrictedToTextEditors() {
		IEclipsePreferences preferences= InstanceScope.INSTANCE.getNode(INSTANCE_SCOPE_NODE_NAME);
		boolean wasRestricted= preferences.getBoolean(RESTRICT_FIND_REPLACE_OVERLAY_TO_TEXT_EDITORS_PREFERENCE, false);
		Display display= Display.getCurrent();
		Set<Shell> shellsBeforeAction= Set.of(display.getShells());
		try {
			preferences.putBoolean(RESTRICT_FIND_REPLACE_OVERLAY_TO_TEXT_EDITORS_PREFERENCE, true);
			initializeTextViewerWithFindReplaceUI("");
			getDialog().close();
			assertFalse(getDialog().isShown());
			getFindReplaceAction().run();
			assertFalse(getDialog().isShown(), "the action should have opened the dialog (so no overlay should be shown)");
			assertTrue(Arrays.stream(display.getShells()).anyMatch(shell -> !shellsBeforeAction.contains(shell) && shell.isVisible()),
					"the action should have opened the dialog");
		} finally {
			// The dialog is unknown to the overlay test infrastructure, so close every shell the action opened
			for (Shell shell : display.getShells()) {
				if (!shellsBeforeAction.contains(shell)) {
					shell.close();
				}
			}
			preferences.putBoolean(RESTRICT_FIND_REPLACE_OVERLAY_TO_TEXT_EDITORS_PREFERENCE, wasRestricted);
		}
	}

	@Test
	public void testSearchTermStoredInHistoryAfterSearchForward() {
		// After a forward search, the term must be retrievable from history so that
		// the user can navigate back to it in a subsequent session.
		initializeTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		dialog.pressSearch(true);

		// Down-arrow navigates to the most recently stored entry (index 0).
		dialog.setFindText("");
		dialog.simulateKeyboardInteractionInFindInputField(SWT.ARROW_DOWN, false);

		assertEquals("foo", dialog.getFindText());
	}

	@Test
	public void testWholeWordButtonEnabledStateImmediatelyReflectsCurrentSearchTerm() {
		initializeTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();

		dialog.setFindText("foo ");
		dialog.assertDisabled(SearchOptions.WHOLE_WORD);

		dialog.setFindText("foo");
		dialog.assertEnabled(SearchOptions.WHOLE_WORD);
	}

	@Test
	public void testSearchTermStoredInHistoryAfterSearchBackward() {
		// Backward search must persist the term to history just like forward search.
		initializeTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		dialog.pressSearch(false);

		dialog.setFindText("");
		dialog.simulateKeyboardInteractionInFindInputField(SWT.ARROW_DOWN, false);

		assertEquals("foo", dialog.getFindText());
	}

	@Test
	public void testReplaceDoesNothingIfSearchStringIsEmpty() {
		// The overlay refuses replace operations as long as the search string is
		// empty; the document must remain unchanged.
		initializeTextViewerWithFindReplaceUI("text text");
		OverlayAccess dialog= getDialog();
		dialog.setReplaceText("replacement");

		dialog.performReplace();
		assertEquals("text text", getTextViewer().getDocument().get());

		dialog.performReplaceAll();
		assertEquals("text text", getTextViewer().getDocument().get());
	}

	@Test
	public void testSelectAllMarksSearchFieldIfNothingFound() {
		initializeTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		assertFalse(dialog.isFindTextMarkedAsNotFound());

		getTextViewer().getDocument().set("bar");
		dialog.pressSelectAll();
		assertTrue(dialog.isFindTextMarkedAsNotFound());

		getTextViewer().getDocument().set("foo bar foo");
		dialog.pressSelectAll();
		assertFalse(dialog.isFindTextMarkedAsNotFound());
	}

	@Test
	public void testReplaceWithoutMatchMarksSearchFieldAlsoForEmptyReplacement() {
		assertReplaceWithoutMatchMarksSearchField(OverlayAccess::performReplace);
	}

	@Test
	public void testReplaceAllWithoutMatchMarksSearchFieldAlsoForEmptyReplacement() {
		assertReplaceWithoutMatchMarksSearchField(OverlayAccess::performReplaceAll);
	}

	private void assertReplaceWithoutMatchMarksSearchField(Consumer<OverlayAccess> replaceOperation) {
		initializeTextViewerWithFindReplaceUI("foo");
		OverlayAccess dialog= getDialog();
		dialog.openReplaceDialog();
		dialog.setFindText("foo");
		assertEquals("", dialog.getReplaceText());
		assertFalse(dialog.isFindTextMarkedAsNotFound());

		getTextViewer().getDocument().set("bar");
		replaceOperation.accept(dialog);
		assertTrue(dialog.isFindTextMarkedAsNotFound());
		assertEquals("bar", getTextViewer().getDocument().get());
	}

	@Test
	public void testSelectAllSelectsAllOccurrences() {
		initializeTextViewerWithFindReplaceUI("foo bar foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");

		dialog.pressSelectAll();

		ISelection selection= getTextViewer().getSelection();
		assertInstanceOf(IMultiTextSelection.class, selection);
		assertEquals(3, ((IMultiTextSelection) selection).getRegions().length);
	}

	@Test
	public void testSelectAllCountIsShownNextToSearchFieldUntilNextInput() {
		initializeWideTextViewerWithFindReplaceUI("foo bar foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("bar");

		dialog.pressSelectAll();
		assertEquals(selectedMessage(2), dialog.getSearchStatusMessage());
		assertEquals("", dialog.getReplaceStatusMessage());

		dialog.setFindText("");
		assertEquals("", dialog.getSearchStatusMessage());
	}

	@Test
	public void testReplaceAllCountIsShownNextToReplaceFieldUntilNextInput() {
		initializeWideTextViewerWithFindReplaceUI("foo bar foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		dialog.setReplaceText("baz");

		dialog.performReplaceAll();
		assertEquals("baz bar baz bar baz", getTextViewer().getDocument().get());
		assertEquals(replacedMessage(3), dialog.getReplaceStatusMessage());
		assertEquals("", dialog.getSearchStatusMessage());

		dialog.setReplaceText("qux");
		assertEquals("", dialog.getReplaceStatusMessage());
	}

	@Test
	public void testOnlyResultOfLastOperationIsShown() {
		initializeWideTextViewerWithFindReplaceUI("foo bar foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		dialog.setReplaceText("baz");

		dialog.pressSelectAll();
		assertEquals(selectedMessage(3), dialog.getSearchStatusMessage());

		dialog.performReplaceAll();
		assertEquals("", dialog.getSearchStatusMessage());
		assertEquals(replacedMessage(3), dialog.getReplaceStatusMessage());

		dialog.setFindText("bar");
		dialog.pressSelectAll();
		assertEquals(selectedMessage(2), dialog.getSearchStatusMessage());
		assertEquals("", dialog.getReplaceStatusMessage());
	}

	@Test
	public void testNoStatusMessageForWrappedOrUnsuccessfulSearch() {
		initializeWideTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		dialog.pressSelectAll();
		assertEquals(selectedMessage(2), dialog.getSearchStatusMessage());

		dialog.pressSearch(true);
		dialog.pressSearch(true);
		assertEquals("", dialog.getSearchStatusMessage());

		dialog.setFindText("baz");
		dialog.pressSelectAll();
		assertEquals("", dialog.getSearchStatusMessage());
	}

	@Test
	public void testStatusMessageIsClearedWhenCaretMovesInFocusedEditor() {
		initializeWideTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		dialog.setReplaceText("baz");
		StyledText editor= getTextViewer().getTextWidget();
		editor.forceFocus();
		processPendingEvents();

		dialog.pressSelectAll();
		processPendingEvents();
		assertEquals(selectedMessage(2), dialog.getSearchStatusMessage());
		editor.invokeAction(ST.TEXT_START);
		assertEquals("", dialog.getSearchStatusMessage());

		dialog.performReplaceAll();
		processPendingEvents();
		assertEquals(replacedMessage(2), dialog.getReplaceStatusMessage());
		editor.invokeAction(ST.TEXT_END);
		editor.invokeAction(ST.TEXT_START);
		assertEquals("", dialog.getReplaceStatusMessage());
	}

	@Test
	public void testStatusMessageIsClearedOnReopen() {
		initializeWideTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		dialog.pressSelectAll();
		assertEquals(selectedMessage(2), dialog.getSearchStatusMessage());

		dialog.close();
		assertEquals("", dialog.getSearchStatusMessage());

		reopenFindReplaceUIForTextViewer();
		assertEquals("", getDialog().getSearchStatusMessage());
	}

	@Test
	public void testStatusMessageIsOnlyShownWhereItFits() {
		initializeWideTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		Map<Integer, Boolean> toolBarShownWithoutMessage= new LinkedHashMap<>();
		for (int width= 200; width <= WIDE_VIEWER_WIDTH; width+= 20) {
			setViewerWidth(width);
			toolBarShownWithoutMessage.put(width, dialog.isSearchToolBarShown());
		}

		dialog.pressSelectAll();
		assertEquals(selectedMessage(2), dialog.getSearchStatusMessage());

		int minimalTextAreaWidth= dialog.getWidthInFindTextArea("THIS TEXT IS SHORT ");
		boolean messageHiddenInFavorOfToolBar= false;
		for (int width : toolBarShownWithoutMessage.keySet()) {
			setViewerWidth(width);
			String atWidth= " at an editor width of " + width;
			assertEquals(toolBarShownWithoutMessage.get(width), dialog.isSearchToolBarShown(),
					"status message affects the tool bar" + atWidth);
			if (dialog.getSearchStatusMessage().isEmpty()) {
				messageHiddenInFavorOfToolBar|= dialog.isSearchToolBarShown();
			} else {
				assertTrue(dialog.isSearchToolBarShown(), "status message is shown without the tool bar" + atWidth);
				int textAreaWidth= dialog.getFindTextAreaWidth();
				assertTrue(textAreaWidth >= minimalTextAreaWidth,
						"search field is only " + textAreaWidth + " pixels wide next to the status message" + atWidth);
			}
		}
		assertTrue(messageHiddenInFavorOfToolBar, "status message is never hidden in favor of the tool bar");
		assertEquals(selectedMessage(2), dialog.getSearchStatusMessage(), "status message does not reappear in a wide overlay");
	}

	@Test
	public void testReplaceStatusMessageIsNotShownWithoutToolBar() {
		initializeWideTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.openReplaceDialog();
		dialog.setFindText("foo");
		dialog.setReplaceText("value");
		dialog.performReplaceAll();
		String message= dialog.getReplaceStatusMessage();
		assertFalse(message.isEmpty());

		int width= WIDE_VIEWER_WIDTH;
		while (dialog.isSearchToolBarShown()) {
			width-= 20;
			setViewerWidth(width);
		}
		assertEquals("", dialog.getReplaceStatusMessage(), "status message is shown at an editor width of " + width);

		setViewerWidth(WIDE_VIEWER_WIDTH);
		assertEquals(message, dialog.getReplaceStatusMessage());
	}

	private void initializeWideTextViewerWithFindReplaceUI(String content) {
		initializeTextViewerWithFindReplaceUI(content);
		setViewerWidth(WIDE_VIEWER_WIDTH);
	}

	private void setViewerWidth(int width) {
		getTextViewer().getTextWidget().setBounds(new Rectangle(0, 0, width, VIEWER_BOUNDS.height));
		processPendingEvents();
	}

	private static String selectedMessage(int count) {
		return NLS.bind(FindReplaceMessages.FindReplaceOverlay_selectedStatus_label, Integer.valueOf(count));
	}

	private static String replacedMessage(int count) {
		return NLS.bind(FindReplaceMessages.FindReplaceOverlay_replacedStatus_label, Integer.valueOf(count));
	}

	@Test
	public void testSearchTermStoredInHistoryAfterSelectAll() {
		// Selecting all occurrences must persist the search term to history just
		// like the other search operations.
		initializeTextViewerWithFindReplaceUI("foo bar foo");
		OverlayAccess dialog= getDialog();
		dialog.setFindText("foo");
		dialog.pressSelectAll();

		dialog.setFindText("");
		dialog.simulateKeyboardInteractionInFindInputField(SWT.ARROW_DOWN, false);

		assertEquals("foo", dialog.getFindText());
	}

	@Test
	public void testSearchInSelectionButtonIsInverseOfGlobalOption() {
		// The searchInSelection button is the inverse of the GLOBAL option:
		// it is NOT selected when searching globally, and IS selected when searching in selection.
		initializeTextViewerWithFindReplaceUI("text");
		OverlayAccess dialog= getDialog();

		dialog.assertSelected(SearchOptions.GLOBAL);

		dialog.unselect(SearchOptions.GLOBAL);
		dialog.assertUnselected(SearchOptions.GLOBAL);

		dialog.select(SearchOptions.GLOBAL);
		dialog.assertSelected(SearchOptions.GLOBAL);
	}


}
