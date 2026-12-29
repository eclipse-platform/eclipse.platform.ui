/*******************************************************************************
 * Copyright (c) 2023 Vector Informatik GmbH and others.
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

package org.eclipse.ui.internal.findandreplace;

import static java.lang.System.lineSeparator;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.widgets.Shell;

import org.eclipse.jface.text.Document;
import org.eclipse.jface.text.IFindReplaceTarget;
import org.eclipse.jface.text.IFindReplaceTargetExtension3;
import org.eclipse.jface.text.TextSelection;
import org.eclipse.jface.text.TextViewer;

import org.eclipse.ui.internal.findandreplace.status.FindAllStatus;
import org.eclipse.ui.internal.findandreplace.status.FindStatus;
import org.eclipse.ui.internal.findandreplace.status.FindStatus.StatusCode;
import org.eclipse.ui.internal.findandreplace.status.IFindReplaceStatus;
import org.eclipse.ui.internal.findandreplace.status.InvalidRegExStatus;
import org.eclipse.ui.internal.findandreplace.status.NoStatus;
import org.eclipse.ui.internal.findandreplace.status.ReplaceAllStatus;

import org.eclipse.ui.texteditor.IFindReplaceTargetExtension2;


public class FindReplaceLogicTest {
	private static final String LINE_STRING= "line";

	private static final int LINE_STRING_LENGTH= LINE_STRING.length();

	Shell parentShell;

	private IFindReplaceLogic setupFindReplaceLogicObject(TextViewer target) {
		IFindReplaceLogic findReplaceLogic= new FindReplaceLogic();
		if (target != null) {
			findReplaceLogic.updateTarget(target.getFindReplaceTarget(), true);
		}

		return findReplaceLogic;
	}

	private TextViewer setupTextViewer(String contentText) {
		TextViewer textViewer= new TextViewer(parentShell, SWT.BORDER | SWT.V_SCROLL | SWT.H_SCROLL);
		textViewer.setDocument(new Document(contentText));
		textViewer.getControl().setFocus();
		return textViewer;
	}

	private static IFindReplaceStatus performReplaceAndFind(IFindReplaceLogic findReplaceLogic) {
		IFindReplaceStatus replaceStatus= findReplaceLogic.performSelectAndReplace();
		if (!replaceStatus.wasSuccessful()) {
			return replaceStatus;
		}
		return findReplaceLogic.performSearch();
	}

	private void setFindAndReplaceString(IFindReplaceLogic findReplaceLogic, String findString, String replaceString) {
		findReplaceLogic.setFindStringAndSearchIncrementally(findString);
		findReplaceLogic.setReplaceString(replaceString);
	}

	@AfterEach
	public void disposeShell() {
		if (parentShell != null) {
			parentShell.dispose();
		}
	}

	@BeforeEach
	public void setupShell() {
		parentShell= new Shell();
	}

	@Test
	public void testPerformReplaceAllBackwards() {
		TextViewer textViewer= setupTextViewer("");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);

		performReplaceAllBaseTestcases(findReplaceLogic, textViewer);
	}

	@Test
	public void testPerformReplaceAllForwards() {
		TextViewer textViewer= setupTextViewer("");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);

		performReplaceAllBaseTestcases(findReplaceLogic, textViewer);
	}

	/**
	 * Expects the TextViewer to contain a document with "aaaa"
	 *
	 * @param findReplaceLogic logic-object that will be tested
	 * @param textViewer textviewer-object that contains the contents on which findReplaceLogic
	 *            operates
	 */
	private void performReplaceAllBaseTestcases(IFindReplaceLogic findReplaceLogic, TextViewer textViewer) {
		textViewer.setDocument(new Document("aaaa"));

		setFindAndReplaceString(findReplaceLogic, "a", "b");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();
		assertEquals("bbbb", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 4);

		setFindAndReplaceString(findReplaceLogic, "b", "aa");
		status= findReplaceLogic.performReplaceAll();
		assertEquals("aaaaaaaa", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 4);

		setFindAndReplaceString(findReplaceLogic, "b", "c");
		status= findReplaceLogic.performReplaceAll();
		assertEquals("aaaaaaaa", textViewer.getDocument().get());
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);

		setFindAndReplaceString(findReplaceLogic, "aaaaaaaa", "d");
		status= findReplaceLogic.performReplaceAll(); // https://github.com/eclipse-platform/eclipse.platform.ui/issues/1203
		assertEquals("d", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 1);

		setFindAndReplaceString(findReplaceLogic, "d", "");
		status= findReplaceLogic.performReplaceAll();
		assertEquals("", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 1);

		textViewer.getDocument().set("f");
		setFindAndReplaceString(findReplaceLogic, "f", "");
		status= findReplaceLogic.performReplaceAll();
		assertEquals("", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 1);

		IFindReplaceTarget mockFindReplaceTarget= Mockito.mock(IFindReplaceTarget.class);
		Mockito.when(mockFindReplaceTarget.isEditable()).thenReturn(false);

		findReplaceLogic.updateTarget(mockFindReplaceTarget, false);
		setFindAndReplaceString(findReplaceLogic, "a", "b");
		status= findReplaceLogic.performReplaceAll();
		expectStatusIsCode(status, FindStatus.StatusCode.READONLY);
	}

	@Test
	public void testPerformReplaceAllForwardRegEx() {
		TextViewer textViewer= setupTextViewer("hello@eclipse.com looks.almost@like_an_email");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.REGEX);
		findReplaceLogic.activate(SearchOptions.FORWARD);

		setFindAndReplaceString(findReplaceLogic, ".+\\@.+\\.com", "");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();
		assertEquals(" looks.almost@like_an_email", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 1);

		setFindAndReplaceString(findReplaceLogic, "( looks.)|(like_)", "");
		status= findReplaceLogic.performReplaceAll();
		assertEquals("almost@an_email", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 2);

		setFindAndReplaceString(findReplaceLogic, "[", "");
		status= findReplaceLogic.performReplaceAll();
		assertEquals("almost@an_email", textViewer.getDocument().get());
		expectStatusIsMessageWithString(status, "Unclosed character class near index 0" + lineSeparator()
				+ "[" + lineSeparator()
				+ "^");
	}

	@Test
	public void testPerformReplaceAllForward() {
		TextViewer textViewer= setupTextViewer("hello@eclipse.com looks.almost@like_an_email");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.REGEX);
		findReplaceLogic.activate(SearchOptions.FORWARD);

		setFindAndReplaceString(findReplaceLogic, ".+\\@.+\\.com", "");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();
		assertEquals(" looks.almost@like_an_email", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 1);

		setFindAndReplaceString(findReplaceLogic, "( looks.)|(like_)", "");
		status= findReplaceLogic.performReplaceAll();
		assertEquals("almost@an_email", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 2);

		setFindAndReplaceString(findReplaceLogic, "[", "");
		status= findReplaceLogic.performReplaceAll();
		assertEquals("almost@an_email", textViewer.getDocument().get());
		expectStatusIsMessageWithString(status, "Unclosed character class near index 0" + lineSeparator()
				+ "[" + lineSeparator()
				+ "^");
	}

	@Test
	public void testPerformSelectAndReplace() {
		TextViewer textViewer= setupTextViewer("Hello<replace>World<replace>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		setFindAndReplaceString(findReplaceLogic, "<replace>", " ");

		findReplaceLogic.performSearch(); // select first, then replace. We don't need to perform a second search
		IFindReplaceStatus status= findReplaceLogic.performSelectAndReplace();
		assertEquals("Hello World<replace>!", textViewer.getDocument().get());
		expectStatusEmpty(status);

		status= findReplaceLogic.performSelectAndReplace(); // perform the search yourself and replace that automatically
		assertEquals("Hello World !", textViewer.getDocument().get());
		expectStatusEmpty(status);
	}

	@Test
	public void testPerformSelectAndReplaceRegEx() {
		TextViewer textViewer= setupTextViewer("Hello<replace>World<replace>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);
		setFindAndReplaceString(findReplaceLogic, "<(\\w*)>", " ");

		findReplaceLogic.performSearch();
		IFindReplaceStatus status= findReplaceLogic.performSelectAndReplace();
		assertTrue(status.wasSuccessful());
		assertEquals("Hello World<replace>!", textViewer.getDocument().get());
		expectStatusEmpty(status);

		status= findReplaceLogic.performSelectAndReplace();
		assertTrue(status.wasSuccessful());
		assertEquals("Hello World !", textViewer.getDocument().get());
		expectStatusEmpty(status);

		status= findReplaceLogic.performSelectAndReplace();
		assertFalse(status.wasSuccessful(), "Status wasn't correctly returned");
		assertEquals("Hello World !", textViewer.getDocument().get(), "Text shouldn't have been changed");
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}

	@Test
	public void testPerformSelectAndReplaceRegExWithLinebreaks() {
		TextViewer textViewer= setupTextViewer("""
				Hello
				World
				!""");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);
		findReplaceLogic.deactivate(SearchOptions.WRAP);

		setFindAndReplaceString(findReplaceLogic, "o$", "o!");
		IFindReplaceStatus status= findReplaceLogic.performSelectAndReplace();
		assertTrue(status.wasSuccessful());
		assertEquals("""
				Hello!
				World
				!""", textViewer.getDocument().get());
		expectStatusEmpty(status);

		setFindAndReplaceString(findReplaceLogic, """
				d
				!""", "d!");
		status= findReplaceLogic.performSelectAndReplace();
		assertTrue(status.wasSuccessful());
		assertEquals("""
				Hello!
				World!""", textViewer.getDocument().get());
		expectStatusEmpty(status);

		setFindAndReplaceString(findReplaceLogic, """
				 """, " ");
		status= findReplaceLogic.performSelectAndReplace();
		assertFalse(status.wasSuccessful(), "Status wasn't correctly returned");
		assertEquals("""
				Hello!
				World!""", textViewer.getDocument().get(), "Text shouldn't have been changed");
	}

	@Test
	public void testPerformSelectAndReplaceWithConfigurationChanges() {
		TextViewer textViewer= setupTextViewer("Hello<replace>World<replace>!<replace>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "<(\\w*)>", " ");
		IFindReplaceStatus status= findReplaceLogic.performSelectAndReplace();
		assertTrue(status.wasSuccessful());
		assertEquals("Hello World<replace>!<replace>!", textViewer.getDocument().get());
		expectStatusEmpty(status);

		setFindAndReplaceString(findReplaceLogic, "<replace>", " ");
		findReplaceLogic.deactivate(SearchOptions.REGEX);
		status= findReplaceLogic.performSelectAndReplace();
		assertTrue(status.wasSuccessful());
		assertEquals("Hello World !<replace>!", textViewer.getDocument().get());
		expectStatusEmpty(status);

		setFindAndReplaceString(findReplaceLogic, "<(\\w*)>", " ");
		findReplaceLogic.activate(SearchOptions.REGEX);
		status= findReplaceLogic.performSelectAndReplace();
		assertTrue(status.wasSuccessful());
		assertEquals("Hello World ! !", textViewer.getDocument().get());
		expectStatusEmpty(status);

		status= findReplaceLogic.performSelectAndReplace();
		assertFalse(status.wasSuccessful(), "Status wasn't correctly returned");
		assertEquals("Hello World ! !", textViewer.getDocument().get(), "Text shouldn't have been changed");
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}

	@Test
	public void testPerformSelectAndReplaceBackward() {
		TextViewer textViewer= setupTextViewer("Hello<replace>World<replace>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.deactivate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.WRAP); // this only works if the search was wrapped
		setFindAndReplaceString(findReplaceLogic, "<replace>", " ");

		IFindReplaceStatus status= findReplaceLogic.performSearch(); // select first, then replace. We don't need to perform a second search
		expectStatusIsCode(status, FindStatus.StatusCode.WRAPPED);
		findReplaceLogic.performSelectAndReplace();
		assertEquals("Hello<replace>World !", textViewer.getDocument().get());

		status= findReplaceLogic.performSelectAndReplace(); // perform the search yourself and replace that automatically
		assertEquals("Hello World !", textViewer.getDocument().get());
		expectStatusEmpty(status);
	}

	@Test
	public void testPerformSelectAndReplace_targetRefusesReplacement() {
		IFindReplaceTarget mockedTarget= Mockito.mock(IFindReplaceTarget.class);
		when(mockedTarget.getSelectionText()).thenReturn("Hello");
		when(mockedTarget.getSelection()).thenReturn(new Point(0, "Hello".length()));
		when(mockedTarget.isEditable()).thenReturn(true);
		Mockito.doThrow(new IllegalStateException()).when(mockedTarget).replaceSelection(anyString());

		IFindReplaceLogic findReplaceLogic= new FindReplaceLogic();
		findReplaceLogic.updateTarget(mockedTarget, true);
		setFindAndReplaceString(findReplaceLogic, "Hello", "Bye");

		IFindReplaceStatus status= findReplaceLogic.performSelectAndReplace();
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}

	@Test
	public void testPerformSearchAndReplace_targetRefusesSearch() {
		IFindReplaceTarget mockedTarget= Mockito.mock(IFindReplaceTarget.class);
		when(mockedTarget.getSelectionText()).thenReturn("Hi");
		when(mockedTarget.getSelection()).thenReturn(new Point(0, "Hi".length()));
		when(mockedTarget.isEditable()).thenReturn(true);
		when(mockedTarget.findAndSelect(anyInt(), anyString(), anyBoolean(), anyBoolean(), anyBoolean()))
				.thenThrow(new IllegalStateException());

		IFindReplaceLogic findReplaceLogic= new FindReplaceLogic();
		findReplaceLogic.updateTarget(mockedTarget, true);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		setFindAndReplaceString(findReplaceLogic, "Hello", "Bye");

		IFindReplaceStatus status= findReplaceLogic.performSearch();
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);

		status= findReplaceLogic.performSelectAndReplace();
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
		verify(mockedTarget, never()).replaceSelection(anyString());
	}

	@Test
	public void testPerformReplaceAndFind_caseInsensitive() {
		TextViewer textViewer= setupTextViewer("Hello<replace>World<replace>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		setFindAndReplaceString(findReplaceLogic, "<Replace>", " ");

		IFindReplaceStatus status= performReplaceAndFind(findReplaceLogic);
		assertTrue(status.wasSuccessful(), "replace should have been performed");
		assertEquals("Hello World<replace>!", textViewer.getDocument().get());
		assertEquals("<replace>", findReplaceLogic.getTarget().getSelectionText());
		expectStatusEmpty(status);

		setFindAndReplaceString(findReplaceLogic, "<replace>", " ");
		status= performReplaceAndFind(findReplaceLogic);
		assertEquals("Hello World !", textViewer.getDocument().get());
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);

		status= performReplaceAndFind(findReplaceLogic);
		assertFalse(status.wasSuccessful(), "replace should not have been performed");
		assertEquals("Hello World !", textViewer.getDocument().get(), "Text shouldn't have been changed");
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}

	@Test
	public void testPerformReplaceAndFind_caseSensitive() {
		TextViewer textViewer= setupTextViewer("Hello<Replace>World<replace>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.CASE_SENSITIVE);
		setFindAndReplaceString(findReplaceLogic, "<replace>", " ");

		performReplaceAndFind(findReplaceLogic);
		assertEquals("Hello<Replace>World !", textViewer.getDocument().get());
		assertEquals(" ", findReplaceLogic.getTarget().getSelectionText());

		IFindReplaceStatus status= performReplaceAndFind(findReplaceLogic);
		assertFalse(status.wasSuccessful(), "replace should not have been performed");
		assertEquals("Hello<Replace>World !", textViewer.getDocument().get());
		assertEquals(" ", findReplaceLogic.getTarget().getSelectionText());
	}

	@Test
	public void testPerformReplaceAndFind_caseSensitiveAndIncremental() {
		TextViewer textViewer= setupTextViewer("Hello<replace>World<replace>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		setFindAndReplaceString(findReplaceLogic, "<Replace>", " ");

		IFindReplaceStatus status= performReplaceAndFind(findReplaceLogic);
		assertTrue(status.wasSuccessful(), "replace should have been performed");
		assertEquals("Hello World<replace>!", textViewer.getDocument().get());
		assertEquals("<replace>", findReplaceLogic.getTarget().getSelectionText());
		expectStatusEmpty(status);

		setFindAndReplaceString(findReplaceLogic, "<replace>", " ");
		status= performReplaceAndFind(findReplaceLogic);
		assertEquals("Hello World !", textViewer.getDocument().get());
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);

		status= performReplaceAndFind(findReplaceLogic);
		assertFalse(status.wasSuccessful(), "replace should not have been performed");
		assertEquals("Hello World !", textViewer.getDocument().get(), "Text shouldn't have been changed");
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}

	@Test
	public void testPerformReplaceAndFindRegEx() {
		TextViewer textViewer= setupTextViewer("Hello<replace>World<replace>!<r>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		executeReplaceAndFindRegExTest(textViewer, findReplaceLogic);
	}

	@Test
	public void testPerformReplaceAndFindRegEx_incrementalActive() {
		TextViewer textViewer= setupTextViewer("Hello<replace>World<replace>!<r>!");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		findReplaceLogic.activate(SearchOptions.REGEX);

		executeReplaceAndFindRegExTest(textViewer, findReplaceLogic);
	}

	@Test
	public void testPerformReplaceAndFindRegEx_withInvalidEscapeInReplace() {
		TextViewer textViewer= setupTextViewer("Hello");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "Hello", "Hello\\");
		IFindReplaceStatus status= performReplaceAndFind(findReplaceLogic);
		assertFalse(status.wasSuccessful());
		assertEquals("Hello", textViewer.getDocument().get());
		assertEquals("Hello", findReplaceLogic.getTarget().getSelectionText());
		assertInstanceOf(InvalidRegExStatus.class, status);

		setFindAndReplaceString(findReplaceLogic, "Hello", "Hello" + System.lineSeparator());

		status= performReplaceAndFind(findReplaceLogic);
		assertEquals("Hello" + System.lineSeparator(), textViewer.getDocument().get());
		assertEquals("Hello" + System.lineSeparator(), findReplaceLogic.getTarget().getSelectionText());
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}

	private void executeReplaceAndFindRegExTest(TextViewer textViewer, IFindReplaceLogic findReplaceLogic) {
		setFindAndReplaceString(findReplaceLogic, "<(\\w*)>", " ");

		IFindReplaceStatus status= performReplaceAndFind(findReplaceLogic);
		assertTrue(status.wasSuccessful());
		assertEquals("Hello World<replace>!<r>!", textViewer.getDocument().get());
		assertEquals("<replace>", findReplaceLogic.getTarget().getSelectionText());
		expectStatusEmpty(status);

		status= performReplaceAndFind(findReplaceLogic);
		assertTrue(status.wasSuccessful());
		assertEquals("Hello World !<r>!", textViewer.getDocument().get());
		assertEquals("<r>", findReplaceLogic.getTarget().getSelectionText());
		expectStatusEmpty(status);

		setFindAndReplaceString(findReplaceLogic, "<(\\w)>", " ");
		status= performReplaceAndFind(findReplaceLogic);
		assertEquals("Hello World ! !", textViewer.getDocument().get());
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);

		setFindAndReplaceString(findReplaceLogic, "<(\\w*)>", " ");
		status= performReplaceAndFind(findReplaceLogic);
		assertFalse(status.wasSuccessful(), "Status wasn't correctly returned");
		assertEquals("Hello World ! !", textViewer.getDocument().get(), "Text shouldn't have been changed");
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}

	@Test
	public void testPerformSearchAndReplaceRegEx_incrementalActive() {
		TextViewer textViewer= setupTextViewer("some text");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		findReplaceLogic.activate(SearchOptions.REGEX);

		findReplaceLogic.setFindStringAndSearchIncrementally("text");
		textViewer.setSelectedRange(0, 0);

		findReplaceLogic.setReplaceString("");
		findReplaceLogic.performSelectAndReplace();

		assertEquals("some ", textViewer.getDocument().get());
	}

	@Test
	public void testPerformSelectAllForward() {
		TextViewer textViewer= setupTextViewer("AbAbAbAb");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);

		findReplaceLogic.setFindStringAndSearchIncrementally("c");
		IFindReplaceStatus status= findReplaceLogic.performSelectAll();
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);

		findReplaceLogic.setFindStringAndSearchIncrementally("b");
		status= findReplaceLogic.performSelectAll();
		expectStatusIsFindAllWithCount(status, 4);
		// I don't have access to getAllSelectionPoints or similar (not yet implemented), so I cannot really test for correct behavior
		// related to https://github.com/eclipse-platform/eclipse.platform.ui/issues/1047

		findReplaceLogic.setFindStringAndSearchIncrementally("AbAbAbAb");
		status= findReplaceLogic.performSelectAll();
		expectStatusIsFindAllWithCount(status, 1);
	}

	@Test
	public void testPerformSelectAllRegEx() {
		TextViewer textViewer= setupTextViewer("AbAbAbAb");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		findReplaceLogic.setFindStringAndSearchIncrementally("c.*");
		IFindReplaceStatus status= findReplaceLogic.performSelectAll();
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);

		findReplaceLogic.setFindStringAndSearchIncrementally("(Ab)*");
		status= findReplaceLogic.performSelectAll();
		expectStatusIsFindAllWithCount(status, 1);

		findReplaceLogic.setFindStringAndSearchIncrementally("Ab(Ab)+Ab(Ab)+(Ab)+");
		status= findReplaceLogic.performSelectAll();
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}


	@Test
	public void testPerformSelectAllBackward() {
		TextViewer textViewer= setupTextViewer("AbAbAbAb");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.deactivate(SearchOptions.FORWARD);

		findReplaceLogic.setFindStringAndSearchIncrementally("b");
		IFindReplaceStatus status= findReplaceLogic.performSelectAll();
		expectStatusIsFindAllWithCount(status, 4);
		// I don't have access to getAllSelectionPoints or similar (not yet implemented), so I cannot really test for correct behavior
		// related to https://github.com/eclipse-platform/eclipse.platform.ui/issues/1047

		findReplaceLogic.setFindStringAndSearchIncrementally("AbAbAbAb");
		status= findReplaceLogic.performSelectAll();
		expectStatusIsFindAllWithCount(status, 1);
	}

	@Test
	public void testPerformSelectAllOnReadonlyTarget() {
		TextViewer textViewer= setupTextViewer("Ab Ab");
		textViewer.setEditable(false);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.setFindStringAndSearchIncrementally("Ab");
		IFindReplaceStatus status= findReplaceLogic.performSelectAll();
		expectStatusIsFindAllWithCount(status, 2);
	}

	@Test
	public void testSelectWholeWords() {
		TextViewer textViewer= setupTextViewer("Hello World of get and getters, set and setters");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.WHOLE_WORD);
		findReplaceLogic.deactivate(SearchOptions.WRAP);

		findReplaceLogic.setFindStringAndSearchIncrementally("get");
		findReplaceLogic.performSearch();
		IFindReplaceStatus status= findReplaceLogic.performSearch();
		expectStatusIsCode(status, FindStatus.StatusCode.NO_MATCH);
	}

	@Test
	public void testSelectInSearchScope_withZeroLengthSelection() {
		String originalContents= "line1" + lineSeparator() + "line2" + lineSeparator() + "line3";
		TextViewer textViewer= setupTextViewer(originalContents);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);

		int lineLength= ("line1" + lineSeparator()).length();
		textViewer.setSelection(new TextSelection(lineLength + 1, 0));
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		setFindAndReplaceString(findReplaceLogic, "l", "");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();

		expectStatusIsReplaceAllWithCount(status, 1);
		assertEquals("line1" + lineSeparator() + "ine2" + lineSeparator() + "line3", textViewer.getTextWidget().getText());
	}

	@Test
	public void testSelectInSearchScope_withZeroLengthSelectionAtBeginningOfLine() {
		String originalContents= "line1" + lineSeparator() + "line2" + lineSeparator() + "line3";
		TextViewer textViewer= setupTextViewer(originalContents);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);

		int lineLength= ("line1" + lineSeparator()).length();
		textViewer.setSelection(new TextSelection(lineLength, 0));
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		setFindAndReplaceString(findReplaceLogic, "l", "");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();

		expectStatusIsReplaceAllWithCount(status, 1);
		assertEquals("line1" + lineSeparator() + "ine2" + lineSeparator() + "line3", textViewer.getTextWidget().getText());
	}

	@Test
	public void testSelectInSearchScope_withSingleLineelection() {
		String originalContents= "line1" + lineSeparator() + "line2" + lineSeparator() + "line3";
		TextViewer textViewer= setupTextViewer(originalContents);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);

		int lineLength= ("line1" + lineSeparator()).length();
		textViewer.setSelection(new TextSelection(lineLength + 1, 3));
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		setFindAndReplaceString(findReplaceLogic, "l", "");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();

		expectStatusIsReplaceAllWithCount(status, 1);
		assertEquals("line1" + lineSeparator() + "ine2" + lineSeparator() + "line3", textViewer.getTextWidget().getText());
	}

	@Test
	public void testSelectInSearchScope_withMultiLineSelection() {
		String originalContents= "line1" + lineSeparator() + "line2" + lineSeparator() + "line3";
		TextViewer textViewer= setupTextViewer(originalContents);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);

		int beginningOfSecondLine= originalContents.indexOf("l", 1);
		textViewer.setSelection(new TextSelection(beginningOfSecondLine, originalContents.substring(beginningOfSecondLine).length()));
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		setFindAndReplaceString(findReplaceLogic, "l", "");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();

		expectStatusIsReplaceAllWithCount(status, 2);
		assertEquals("line1" + lineSeparator() + "ine2" + lineSeparator() + "ine3", textViewer.getTextWidget().getText());
	}

	@Test
	public void testSelectInSearchScope_withSelectionEndingAtBeginningOfLine() {
		String originalContents= "line1" + lineSeparator() + "line2" + lineSeparator() + "line3";
		TextViewer textViewer= setupTextViewer(originalContents);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);

		int beginningOfSecondLine= originalContents.indexOf("l", 1);
		int lineLength= ("line1" + lineSeparator()).length();
		textViewer.setSelection(new TextSelection(beginningOfSecondLine, lineLength));
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		setFindAndReplaceString(findReplaceLogic, "l", "");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();

		// Selection ending at beginning of new line should not include that line in search scope
		expectStatusIsReplaceAllWithCount(status, 1);
		assertEquals("line1" + lineSeparator() + "ine2" + lineSeparator() + "line3", textViewer.getTextWidget().getText());
	}

	@Test
	public void testSelectInSearchScope_changeScope() {
		String originalContents= "line1" + lineSeparator() + "line2" + lineSeparator() + "line3";
		TextViewer textViewer= setupTextViewer(originalContents);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);

		textViewer.setSelection(new TextSelection(8, 10));
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		findReplaceLogic.activate(SearchOptions.GLOBAL);
		textViewer.setSelection(new TextSelection(0, 2));
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		setFindAndReplaceString(findReplaceLogic, "l", "");
		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();

		expectStatusIsReplaceAllWithCount(status, 1);
		assertEquals("ine1" + lineSeparator() + "line2" + lineSeparator() + "line3", textViewer.getTextWidget().getText());
	}

	@Test
	public void testWholeWordSearchAvailable() {
		String originalContents= "line1" + lineSeparator() + "line2" + lineSeparator() + "line3";
		TextViewer textViewer= setupTextViewer(originalContents);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);

		Predicate<String> isConsideredWholeWord= string -> {
			findReplaceLogic.setFindStringAndSearchIncrementally(string);
			return findReplaceLogic.isAvailable(SearchOptions.WHOLE_WORD);
		};

		assertTrue(isConsideredWholeWord.test("oneword"));
		assertTrue(isConsideredWholeWord.test("stilläoneäword"));
		assertFalse(isConsideredWholeWord.test("two.words"));
		assertFalse(isConsideredWholeWord.test("two words"));
		assertTrue(isConsideredWholeWord.test("oneword"));
		assertTrue(isConsideredWholeWord.test("twöwords"));

		findReplaceLogic.activate(SearchOptions.REGEX);

		assertFalse(isConsideredWholeWord.test("oneword"));
		assertFalse(isConsideredWholeWord.test("stilläoneäword"));
		assertFalse(isConsideredWholeWord.test("two.words"));
		assertFalse(isConsideredWholeWord.test("two words"));

		assertFalse(isConsideredWholeWord.test(""));
	}

	@Test
	public void testWholeWordRemainsAvailableWhenUnavailableRegexIsActivated() {
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(null);
		findReplaceLogic.setFindStringAndSearchIncrementally("word");
		assertFalse(findReplaceLogic.isAvailable(SearchOptions.REGEX)); // null target has no regex support
		assertTrue(findReplaceLogic.isAvailable(SearchOptions.WHOLE_WORD));

		findReplaceLogic.activate(SearchOptions.REGEX);

		// Activating an unavailable option has no effective impact, so whole-word must remain available
		assertTrue(findReplaceLogic.isAvailable(SearchOptions.WHOLE_WORD));
	}

	@Test
	public void testReplaceInScopeStaysInScope() {
		TextViewer textViewer= setupTextViewer(LINE_STRING + lineSeparator() + LINE_STRING + lineSeparator() + LINE_STRING);
		int lineSeparatorLength= lineSeparator().length();
		textViewer.setSelectedRange(LINE_STRING_LENGTH + lineSeparatorLength, 2 * LINE_STRING_LENGTH + lineSeparatorLength);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		findReplaceLogic.activate(SearchOptions.WRAP);
		setFindAndReplaceString(findReplaceLogic, LINE_STRING, "");
		IFindReplaceStatus status= findReplaceLogic.performSelectAndReplace();
		assertEquals(LINE_STRING + lineSeparator() + lineSeparator() + LINE_STRING, textViewer.getTextWidget().getText());
		expectStatusEmpty(status);

		status= findReplaceLogic.performSelectAndReplace();
		assertEquals(LINE_STRING + lineSeparator() + lineSeparator(), textViewer.getTextWidget().getText());
		expectStatusEmpty(status);

		status= findReplaceLogic.performSelectAndReplace();
		assertEquals(LINE_STRING + lineSeparator() + lineSeparator(), textViewer.getTextWidget().getText());
		expectStatusIsCode(status, StatusCode.NO_MATCH);
	}

	@Test
	public void testSearchInScopeBeginsSearchInScope() {
		int lineSeparatorLength= lineSeparator().length();
		TextViewer textViewer= setupTextViewer(LINE_STRING + lineSeparator() + LINE_STRING + lineSeparator() + LINE_STRING);
		textViewer.setSelectedRange(LINE_STRING_LENGTH + lineSeparatorLength, 2 * LINE_STRING_LENGTH + lineSeparatorLength);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.deactivate(SearchOptions.GLOBAL);
		findReplaceLogic.setFindStringAndSearchIncrementally(LINE_STRING);
		IFindReplaceStatus status= findReplaceLogic.performSearch();
		expectStatusEmpty(status);
		assertNotEquals(0, findReplaceLogic.getTarget().getSelection().x);
		assertNotEquals(textViewer.getDocument().get().length() - LINE_STRING_LENGTH, findReplaceLogic.getTarget().getSelection().x);
	}

	/**
	 * The TextViewer implementation of IFindReplaceLogic is misleading and not adhering to the
	 * Interface: IFindReplaceTargetExtension3#replaceSelection will NOT replace the selection if
	 * nothing was previously found. This does not generally have to be the case and thus we mock a
	 * target that is setup like this:
	 *
	 * The text contained is {@code ~SELECTEDTEXT~abcd} with ~ marking the boundaries of the
	 * selection. We perform a search for "NOTFOUND" first - the selection stays put since the
	 * string was not found. At this point, we do not want to perform
	 * {@code replaceSelection("NOTFOUND")} since an implementation adhering to the specification of
	 * the function would just overwrite the current selection.
	 */
	@Test
	public void onlySelectAndReplacesIfFindSuccessfulOnCustomTarget() {
		IFindReplaceTarget mockedTarget= Mockito.mock(IFindReplaceTarget.class, withSettings().extraInterfaces(IFindReplaceTargetExtension3.class, IFindReplaceTargetExtension2.class));

		when(mockedTarget.getSelectionText()).thenReturn("SELECTEDTEXT");
		when(mockedTarget.getSelection()).thenReturn(new Point(0, "SELECTEDTEXT".length()));
		when(mockedTarget.isEditable()).thenReturn(true);
		when(mockedTarget.findAndSelect(anyInt(), anyString(), anyBoolean(), anyBoolean(), anyBoolean())).thenReturn(-1);
		when(((IFindReplaceTargetExtension2) mockedTarget).validateTargetState()).thenReturn(true);

		IFindReplaceLogic findReplaceLogic= new FindReplaceLogic();
		findReplaceLogic.updateTarget(mockedTarget, true);
		setFindAndReplaceString(findReplaceLogic, "NOTFOUND", "");
		findReplaceLogic.performSelectAndReplace();

		verify((IFindReplaceTargetExtension3) mockedTarget, never()).replaceSelection(anyString(), anyBoolean());
	}

	@Test
	public void testPerformSelectAndReplace_notEditable() {
		TextViewer textViewer= setupTextViewer("Hello World");
		IFindReplaceLogic findReplaceLogic= new FindReplaceLogic();
		findReplaceLogic.updateTarget(textViewer.getFindReplaceTarget(), false);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		setFindAndReplaceString(findReplaceLogic, "World", "Eclipse");

		IFindReplaceStatus status= findReplaceLogic.performSelectAndReplace();
		expectStatusIsCode(status, FindStatus.StatusCode.READONLY);
		assertEquals("Hello World", textViewer.getDocument().get());

		status= performReplaceAndFind(findReplaceLogic);
		expectStatusIsCode(status, FindStatus.StatusCode.READONLY);
		assertEquals("Hello World", textViewer.getDocument().get());
	}

	@Test
	public void testPerformSelectAndReplace_targetStateInvalid() {
		IFindReplaceTarget mockedTarget= Mockito.mock(IFindReplaceTarget.class, withSettings().extraInterfaces(IFindReplaceTargetExtension2.class));
		when(mockedTarget.getSelectionText()).thenReturn("Hello");
		when(mockedTarget.getSelection()).thenReturn(new Point(0, "Hello".length()));
		when(mockedTarget.isEditable()).thenReturn(true);
		when(((IFindReplaceTargetExtension2) mockedTarget).validateTargetState()).thenReturn(false);

		IFindReplaceLogic findReplaceLogic= new FindReplaceLogic();
		findReplaceLogic.updateTarget(mockedTarget, true);
		setFindAndReplaceString(findReplaceLogic, "Hello", "Bye");
		IFindReplaceStatus status= findReplaceLogic.performSelectAndReplace();

		expectStatusIsCode(status, FindStatus.StatusCode.READONLY);
		verify(mockedTarget, never()).replaceSelection(anyString());
	}

	@Test
	public void testPerformReplaceAll_notEditable() {
		TextViewer textViewer= setupTextViewer("Hello World");
		IFindReplaceLogic findReplaceLogic= new FindReplaceLogic();
		findReplaceLogic.updateTarget(textViewer.getFindReplaceTarget(), false);
		setFindAndReplaceString(findReplaceLogic, "World", "Eclipse");

		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();
		expectStatusIsCode(status, FindStatus.StatusCode.READONLY);
		assertEquals("Hello World", textViewer.getDocument().get());
	}

	@Test
	public void testPerformReplaceAll_targetStateInvalid() {
		IFindReplaceTarget mockedTarget= Mockito.mock(IFindReplaceTarget.class, withSettings().extraInterfaces(IFindReplaceTargetExtension2.class));
		when(mockedTarget.isEditable()).thenReturn(true);
		when(((IFindReplaceTargetExtension2) mockedTarget).validateTargetState()).thenReturn(false);

		IFindReplaceLogic findReplaceLogic= new FindReplaceLogic();
		findReplaceLogic.updateTarget(mockedTarget, true);
		setFindAndReplaceString(findReplaceLogic, "Hello", "Bye");

		IFindReplaceStatus status= findReplaceLogic.performReplaceAll();
		expectStatusIsCode(status, FindStatus.StatusCode.READONLY);
		verify(mockedTarget, never()).replaceSelection(anyString());
	}

	@Test
	public void testCanReplaceAfterWrap() {
		TextViewer textViewer= setupTextViewer(LINE_STRING + lineSeparator() + LINE_STRING);
		textViewer.setSelectedRange(LINE_STRING_LENGTH + lineSeparator().length(), 0);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.WRAP);
		setFindAndReplaceString(findReplaceLogic, LINE_STRING, "");

		findReplaceLogic.performSelectAndReplace();
		assertEquals(LINE_STRING + lineSeparator(), textViewer.getTextWidget().getText());
		findReplaceLogic.performSelectAndReplace();
		assertEquals(lineSeparator(), textViewer.getTextWidget().getText());
	}

	@Test
	public void testDontSelectAndReplaceIfFindNotSuccessful() {
		String setupString= "ABCD" + lineSeparator() + LINE_STRING;
		TextViewer textViewer= setupTextViewer(setupString);
		textViewer.setSelectedRange(0, 4);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.WRAP);
		setFindAndReplaceString(findReplaceLogic, "NOTFOUND", "");
		findReplaceLogic.performSelectAndReplace();
		// ensure nothing was replaced
		assertEquals(setupString, textViewer.getTextWidget().getText());
		// ensure the selection was not overridden
		assertEquals(0, findReplaceLogic.getTarget().getSelection().x);
		assertEquals(4, findReplaceLogic.getTarget().getSelection().y);
	}

	@Test
	public void testResetIncrementalBaseLocation() {
		String setupString= "test\ntest\ntest";
		TextViewer textViewer= setupTextViewer(setupString);
		textViewer.setSelectedRange(0, 0);
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.WRAP);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);

		findReplaceLogic.setFindStringAndSearchIncrementally("test");
		assertEquals(new Point(0, 4), textViewer.getSelectedRange());
		textViewer.setSelectedRange(5, 0);
		findReplaceLogic.resetIncrementalBaseLocation();
		findReplaceLogic.performSearch();
		assertEquals(new Point(5, 4), textViewer.getSelectedRange());
		textViewer.setSelectedRange(7, 0);
		findReplaceLogic.resetIncrementalBaseLocation();
		findReplaceLogic.performSearch();
		assertEquals(new Point(10, 4), textViewer.getSelectedRange());
		textViewer.setSelectedRange(10, 0);
		findReplaceLogic.resetIncrementalBaseLocation();
		findReplaceLogic.performSearch();
		assertEquals(new Point(10, 4), textViewer.getSelectedRange());
		// Verify that after clearing the search, caret goes back to last active location
		findReplaceLogic.setFindStringAndSearchIncrementally("");
		findReplaceLogic.performSearch();
		assertEquals(new Point(10, 4), textViewer.getSelectedRange());
	}

	@Test
	public void testRestoreSelectionOnEmptyFindStringInIncrementalMode() {
		String setupString= "test\ntest\ntest";
		TextViewer textViewer= setupTextViewer(setupString);
		textViewer.setSelectedRange(5, 0); // Set initial selection
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.WRAP);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);

		findReplaceLogic.resetIncrementalBaseLocation(); // Set base location
		findReplaceLogic.setFindStringAndSearchIncrementally("test");
		assertEquals(new Point(5, 4), textViewer.getSelectedRange());
		findReplaceLogic.setFindStringAndSearchIncrementally(""); // Clear the find string
		assertEquals(new Point(5, 0), textViewer.getSelectedRange()); // Restored to base location
	}

	@Test
	public void testNoRestoreOnEmptyFindStringWhenNotIncremental() {
		String setupString= "test\ntest\ntest";
		TextViewer textViewer= setupTextViewer(setupString);
		textViewer.setSelectedRange(5, 0); // Set initial selection
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.WRAP);
		// Do NOT activate incremental mode

		findReplaceLogic.resetIncrementalBaseLocation();
		findReplaceLogic.setFindStringAndSearchIncrementally("test");
		assertEquals(new Point(5, 0), textViewer.getSelectedRange());
		findReplaceLogic.setFindStringAndSearchIncrementally(""); // Clear the find string
		// Will not restore selection since incremental mode is not active
		assertEquals(new Point(5, 0), textViewer.getSelectedRange()); // Remains unchanged
	}

	@Test
	public void testIncrementalSearch_inactive() {
		TextViewer textViewer= setupTextViewer("Test Test Test Test");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);

		assertEquals(new Point(0, 0), findReplaceLogic.getTarget().getSelection());
		IFindReplaceStatus status= findReplaceLogic.setFindStringAndSearchIncrementally("Test");
		assertEquals(new Point(0, 0), findReplaceLogic.getTarget().getSelection());
		expectStatusEmpty(status);
	}

	@Test
	public void testIncrementalSearchStatus() {
		TextViewer textViewer= setupTextViewer("Test Test");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.WRAP);
		textViewer.setSelectedRange(6, 0);
		findReplaceLogic.resetIncrementalBaseLocation();

		expectStatusEmpty(findReplaceLogic.setFindStringAndSearchIncrementally("es"));
		assertEquals(new Point(6, 2), findReplaceLogic.getTarget().getSelection());

		expectStatusIsCode(findReplaceLogic.setFindStringAndSearchIncrementally("Te"), FindStatus.StatusCode.WRAPPED);
		assertEquals(new Point(0, 2), findReplaceLogic.getTarget().getSelection());

		expectStatusIsCode(findReplaceLogic.setFindStringAndSearchIncrementally("Tex"), FindStatus.StatusCode.NO_MATCH);
	}

	@Test
	public void testIncrementalSearch_active() {
		TextViewer textViewer= setupTextViewer("Test Test Test Test");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		assertEquals(new Point(0, 0), findReplaceLogic.getTarget().getSelection());

		findReplaceLogic.setFindStringAndSearchIncrementally("Test");
		assertEquals(new Point(0, 4), findReplaceLogic.getTarget().getSelection());

		findReplaceLogic.setFindStringAndSearchIncrementally("Test"); // incremental search is idempotent
		assertEquals(new Point(0, 4), findReplaceLogic.getTarget().getSelection());

		findReplaceLogic.setFindStringAndSearchIncrementally("T");
		assertEquals(new Point(0, 1), findReplaceLogic.getTarget().getSelection());

		findReplaceLogic.setFindStringAndSearchIncrementally("Te");
		assertEquals(new Point(0, 2), findReplaceLogic.getTarget().getSelection());

		findReplaceLogic.setFindStringAndSearchIncrementally(""); // clears the incremental search input, restoring the caret to the base location
		assertEquals(new Point(0, 0), findReplaceLogic.getTarget().getSelection());
	}

	@Test
	public void testIncrementBaseLocationWithRegEx() {
		TextViewer textViewer= setupTextViewer("Test Test Test Test Test");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		findReplaceLogic.activate(SearchOptions.FORWARD);

		findReplaceLogic.setFindStringAndSearchIncrementally("Test");
		assertEquals(new Point(0, 4), findReplaceLogic.getTarget().getSelection());

		findReplaceLogic.activate(SearchOptions.REGEX);
		findReplaceLogic.deactivate(SearchOptions.INCREMENTAL);
		findReplaceLogic.performSearch();
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		assertEquals(new Point(5, 4), findReplaceLogic.getTarget().getSelection());
		findReplaceLogic.deactivate(SearchOptions.INCREMENTAL);
		findReplaceLogic.performSearch();
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		assertEquals(new Point(10, 4), findReplaceLogic.getTarget().getSelection());
		findReplaceLogic.deactivate(SearchOptions.REGEX);

		findReplaceLogic.setFindStringAndSearchIncrementally("Test");
		assertEquals(new Point(10, 4), findReplaceLogic.getTarget().getSelection());
		findReplaceLogic.performSearch();
		assertEquals(new Point(15, 4), findReplaceLogic.getTarget().getSelection());
	}

	@Test
	public void testIncrementalSearchNoUpdateIfAlreadyOnWord() {
		TextViewer textViewer= setupTextViewer("hellohello");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		textViewer.setSelectedRange(0, 4);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		textViewer.setSelectedRange(0, 0);
		findReplaceLogic.setFindStringAndSearchIncrementally("hello");
		assertEquals(new Point(0, 5), findReplaceLogic.getTarget().getSelection());
	}

	@Test
	public void testIncrementalSearchBackwardNoUpdateIfAlreadyOnWord() {
		TextViewer textViewer= setupTextViewer("hellohello");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.deactivate(SearchOptions.FORWARD);
		textViewer.setSelectedRange(5, 5);
		findReplaceLogic.activate(SearchOptions.INCREMENTAL);
		textViewer.setSelectedRange(5, 0);
		findReplaceLogic.setFindStringAndSearchIncrementally("hello");
		assertEquals(new Point(5, 5), findReplaceLogic.getTarget().getSelection());
	}

	@Test
	public void testSearchOptionListenerCalledOnActivation() {
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(null);
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionActivationChangedListener(SearchOptions.CASE_SENSITIVE, receivedValues::add);

		findReplaceLogic.activate(SearchOptions.CASE_SENSITIVE);

		assertEquals(List.of(true), receivedValues);
	}

	@Test
	public void testSearchOptionListenerCalledOnDeactivation() {
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(null);
		findReplaceLogic.activate(SearchOptions.CASE_SENSITIVE);
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionActivationChangedListener(SearchOptions.CASE_SENSITIVE, receivedValues::add);

		findReplaceLogic.deactivate(SearchOptions.CASE_SENSITIVE);

		assertEquals(List.of(false), receivedValues);
	}

	@Test
	public void testSearchOptionListenerNotCalledWhenAlreadyActive() {
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(null);
		findReplaceLogic.activate(SearchOptions.CASE_SENSITIVE);
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionActivationChangedListener(SearchOptions.CASE_SENSITIVE, receivedValues::add);

		findReplaceLogic.activate(SearchOptions.CASE_SENSITIVE);

		assertTrue(receivedValues.isEmpty());
	}

	@Test
	public void testSearchOptionListenerNotCalledWhenAlreadyInactive() {
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(null);
		// CASE_SENSITIVE is inactive by default
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionActivationChangedListener(SearchOptions.CASE_SENSITIVE, receivedValues::add);

		findReplaceLogic.deactivate(SearchOptions.CASE_SENSITIVE);

		assertTrue(receivedValues.isEmpty());
	}

	@Test
	public void testMultipleListenersForSameOptionAllNotified() {
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(null);
		List<Boolean> received1= new ArrayList<>();
		List<Boolean> received2= new ArrayList<>();
		findReplaceLogic.addSearchOptionActivationChangedListener(SearchOptions.CASE_SENSITIVE, received1::add);
		findReplaceLogic.addSearchOptionActivationChangedListener(SearchOptions.CASE_SENSITIVE, received2::add);

		findReplaceLogic.activate(SearchOptions.CASE_SENSITIVE);

		assertEquals(List.of(true), received1);
		assertEquals(List.of(true), received2);
	}

	@Test
	public void testAvailabilityListenerCalledWhenRegexActivationMakesWholeWordUnavailable() {
		TextViewer textViewer= setupTextViewer("");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.setFindStringAndSearchIncrementally("word");
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionAvailabilityChangedListener(SearchOptions.WHOLE_WORD, receivedValues::add);

		findReplaceLogic.activate(SearchOptions.REGEX);

		assertEquals(List.of(false), receivedValues);
	}

	@Test
	public void testAvailabilityListenerCalledWhenRegexDeactivationMakesWholeWordAvailable() {
		TextViewer textViewer= setupTextViewer("");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.setFindStringAndSearchIncrementally("word");
		findReplaceLogic.activate(SearchOptions.REGEX);
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionAvailabilityChangedListener(SearchOptions.WHOLE_WORD, receivedValues::add);

		findReplaceLogic.deactivate(SearchOptions.REGEX);

		assertEquals(List.of(true), receivedValues);
	}

	@Test
	public void testAvailabilityListenerCalledWhenFindStringBecomesNonWord() {
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(null);
		findReplaceLogic.setFindStringAndSearchIncrementally("word");
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionAvailabilityChangedListener(SearchOptions.WHOLE_WORD, receivedValues::add);

		findReplaceLogic.setFindStringAndSearchIncrementally("hello world");

		assertEquals(List.of(false), receivedValues);
	}

	@Test
	public void testAvailabilityListenerCalledWhenFindStringBecomesWord() {
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(null);
		findReplaceLogic.setFindStringAndSearchIncrementally("hello world");
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionAvailabilityChangedListener(SearchOptions.WHOLE_WORD, receivedValues::add);

		findReplaceLogic.setFindStringAndSearchIncrementally("word");

		assertEquals(List.of(true), receivedValues);
	}

	@Test
	public void testAvailabilityListenerNotCalledWhenAvailabilityUnchanged() {
		TextViewer textViewer= setupTextViewer("");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.setFindStringAndSearchIncrementally("hello world");
		List<Boolean> receivedValues= new ArrayList<>();
		findReplaceLogic.addSearchOptionAvailabilityChangedListener(SearchOptions.WHOLE_WORD, receivedValues::add);

		// WHOLE_WORD is already unavailable due to non-word string; activating REGEX
		// does not change its availability
		findReplaceLogic.activate(SearchOptions.REGEX);

		assertTrue(receivedValues.isEmpty());
	}

	@Test
	public void testPerformReplaceAllWithEmptyStringAfterSelectAll() {
		TextViewer textViewer= setupTextViewer("foo foo foo");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);

		setFindAndReplaceString(findReplaceLogic, "foo", "");
		IFindReplaceStatus status= findReplaceLogic.performSelectAll();
		expectStatusIsFindAllWithCount(status, 3);

		status= findReplaceLogic.performReplaceAll();
		assertEquals("  ", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(status, 3);
		assertEquals(0, textViewer.getSelectedRange().y);
	}

	private void expectStatusEmpty(IFindReplaceStatus status) {
		assertInstanceOf(NoStatus.class, status);
	}

	private void expectStatusIsCode(IFindReplaceStatus status, FindStatus.StatusCode code) {
		assertInstanceOf(FindStatus.class, status);
		assertEquals(code, ((FindStatus) status).getMessageCode());
	}

	private void expectStatusIsReplaceAllWithCount(IFindReplaceStatus status, int count) {
		assertInstanceOf(ReplaceAllStatus.class, status);
		assertEquals(count, ((ReplaceAllStatus) status).getReplaceCount());
	}

	private void expectStatusIsFindAllWithCount(IFindReplaceStatus status, int count) {
		assertInstanceOf(FindAllStatus.class, status);
		assertEquals(count, ((FindAllStatus) status).getSelectCount());
	}

	private void expectStatusIsMessageWithString(IFindReplaceStatus status, String message) {
		assertInstanceOf(InvalidRegExStatus.class, status);
		assertEquals(message, ((InvalidRegExStatus) status).getMessage());
	}

	// -----------------------------------------------------------------------
	// Counter placeholder #{start,step,pad} integration tests
	// -----------------------------------------------------------------------

	@Test
	public void testReplaceAll_withCounter_paddedAscending() {
		TextViewer textViewer= setupTextViewer("a a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,3}");
		findReplaceLogic.performReplaceAll();

		assertEquals("001 002 003", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(findReplaceLogic, 3);
	}

	@Test
	public void testReplaceAll_withCounter_unpaddedLargeStep() {
		TextViewer textViewer= setupTextViewer("x x x");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "x", "#{10,10,0}");
		findReplaceLogic.performReplaceAll();

		assertEquals("10 20 30", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(findReplaceLogic, 3);
	}

	@Test
	public void testReplaceAll_withCounter_resetsOnNewReplaceString() {
		TextViewer textViewer= setupTextViewer("a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,0}");
		findReplaceLogic.performReplaceAll();
		assertEquals("1 2", textViewer.getDocument().get());

		// Reset document and perform again with the same replace string set anew
		textViewer.setDocument(new Document("a a"));
		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,0}");
		findReplaceLogic.performReplaceAll();
		assertEquals("1 2", textViewer.getDocument().get());
	}

	@Test
	public void testReplaceAll_withCounter_counterResetsBetweenReplaceAllCalls() {
		TextViewer textViewer= setupTextViewer("a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,0}");
		findReplaceLogic.performReplaceAll();
		assertEquals("1 2", textViewer.getDocument().get());

		// Second Replace All on new content must restart from 1, not continue from 3
		textViewer.setDocument(new Document("a a"));
		findReplaceLogic.performReplaceAll();
		assertEquals("1 2", textViewer.getDocument().get());
	}

	@Test
	public void testReplaceAll_withCounter_descendingSequence() {
		TextViewer textViewer= setupTextViewer("z z z z");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "z", "#{10,-2,0}");
		findReplaceLogic.performReplaceAll();

		assertEquals("10 8 6 4", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(findReplaceLogic, 4);
	}

	@Test
	public void testReplaceAll_withCounter_combinedWithLiteralText() {
		TextViewer textViewer= setupTextViewer("x x");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "x", "item_#{1,1,2}");
		findReplaceLogic.performReplaceAll();

		assertEquals("item_01 item_02", textViewer.getDocument().get());
	}

	@Test
	public void testReplaceAll_withoutCounter_behavesAsPlainReplace() {
		TextViewer textViewer= setupTextViewer("a a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "b");
		findReplaceLogic.performReplaceAll();

		assertEquals("b b b", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(findReplaceLogic, 3);
	}

	@Test
	public void testReplaceAll_withCounter_andRegex() {
		TextViewer textViewer= setupTextViewer("aa bb cc");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "(\\w+)", "$1_#{1,1,2}");
		findReplaceLogic.performReplaceAll();

		assertEquals("aa_01 bb_02 cc_03", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(findReplaceLogic, 3);
	}

	@Test
	public void testSelectAndReplace_withCounter_incrementsAcrossCalls() {
		TextViewer textViewer= setupTextViewer("a a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,0}");

		findReplaceLogic.performSearch();
		findReplaceLogic.performSelectAndReplace();
		assertEquals("1 a a", textViewer.getDocument().get());

		findReplaceLogic.performSelectAndReplace();
		assertEquals("1 2 a", textViewer.getDocument().get());

		findReplaceLogic.performSelectAndReplace();
		assertEquals("1 2 3", textViewer.getDocument().get());
	}

	@Test
	public void testSelectAndReplace_withCounter_continuesWhenSameReplaceStringIsSetAgain() {
		TextViewer textViewer= setupTextViewer("a a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,0}");
		findReplaceLogic.performSearch();
		findReplaceLogic.performSelectAndReplace();
		assertEquals("1 a a", textViewer.getDocument().get());

		// e.g. a modify event of the replace field without actual text change
		findReplaceLogic.setReplaceString("#{1,1,0}");
		findReplaceLogic.performSelectAndReplace();
		assertEquals("1 2 a", textViewer.getDocument().get());
	}

	@Test
	public void testSelectAndReplace_withCounter_restartsWhenReplaceStringChanges() {
		TextViewer textViewer= setupTextViewer("a a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,0}");
		findReplaceLogic.performSearch();
		findReplaceLogic.performSelectAndReplace();
		findReplaceLogic.performSelectAndReplace();
		assertEquals("1 2 a", textViewer.getDocument().get());

		findReplaceLogic.setReplaceString("x#{1,1,0}");
		findReplaceLogic.performSelectAndReplace();
		assertEquals("1 2 x1", textViewer.getDocument().get());
	}

	@Test
	public void testReplaceAll_withCounter_withoutRegex_insertsPlaceholderLiterally() {
		TextViewer textViewer= setupTextViewer("a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);

		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,3}");
		findReplaceLogic.performReplaceAll();

		assertEquals("#{1,1,3} #{1,1,3}", textViewer.getDocument().get());
		expectStatusIsReplaceAllWithCount(findReplaceLogic, 2);
	}

	@Test
	public void testReplaceAll_withCounter_paddingExcludesMinusSign() {
		TextViewer textViewer= setupTextViewer("a a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{-1,1,2}");
		findReplaceLogic.performReplaceAll();

		assertEquals("-01 00 01", textViewer.getDocument().get());
	}

	@Test
	public void testReplaceAll_withCounter_onlyFirstPlaceholderIsExpanded() {
		TextViewer textViewer= setupTextViewer("a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{1,1,0}-#{5,1,0}");
		findReplaceLogic.performReplaceAll();

		assertEquals("1-#{5,1,0} 2-#{5,1,0}", textViewer.getDocument().get());
	}

	@Test
	public void testReplaceAll_withCounter_escapedDollarInFrontOfPlaceholder() {
		TextViewer textViewer= setupTextViewer("a a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "\\$#{1,1,0}");
		findReplaceLogic.performReplaceAll();

		assertEquals("$1 $2", textViewer.getDocument().get());
	}

	@Test
	public void testReplaceAll_withCounter_tooLargeNumbersAreInsertedLiterally() {
		TextViewer textViewer= setupTextViewer("a");
		IFindReplaceLogic findReplaceLogic= setupFindReplaceLogicObject(textViewer);
		findReplaceLogic.activate(SearchOptions.FORWARD);
		findReplaceLogic.activate(SearchOptions.REGEX);

		setFindAndReplaceString(findReplaceLogic, "a", "#{99999999999,1,0}");
		findReplaceLogic.performReplaceAll();

		assertEquals("#{99999999999,1,0}", textViewer.getDocument().get());
	}

}
