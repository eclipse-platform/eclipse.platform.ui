/*******************************************************************************
 * Copyright (c) 2000, 2025 IBM Corporation and others.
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
package org.eclipse.jface.text.tests;

import org.junit.platform.suite.api.Suite;
import org.junit.platform.suite.api.SelectClasses;

import org.eclipse.jface.text.tests.codemining.CodeMiningAnnotationReattachTest;
import org.eclipse.jface.text.tests.codemining.CodeMiningFilterTest;
import org.eclipse.jface.text.tests.codemining.CodeMiningLineHeaderAnnotationTest;
import org.eclipse.jface.text.tests.codemining.CodeMiningProjectionViewerTest;
import org.eclipse.jface.text.tests.codemining.CodeMiningRepaintTest;
import org.eclipse.jface.text.tests.codemining.CodeMiningTest;
import org.eclipse.jface.text.tests.codemining.VisibleLinesTest;
import org.eclipse.jface.text.tests.contentassist.AsyncContentAssistTest;
import org.eclipse.jface.text.tests.contentassist.ContextInformationPresenterTest;
import org.eclipse.jface.text.tests.contentassist.ContextInformationTest;
import org.eclipse.jface.text.tests.contentassist.FilteringAsyncContentAssistTests;
import org.eclipse.jface.text.tests.contentassist.IncrementalAsyncContentAssistTests;
import org.eclipse.jface.text.tests.reconciler.AbstractReconcilerTest;
import org.eclipse.jface.text.tests.reconciler.FastAbstractReconcilerTest;
import org.eclipse.jface.text.tests.reconciler.ReconcilerFailureTest;
import org.eclipse.jface.text.tests.reconciler.ReconcilerResetOrderingTest;
import org.eclipse.jface.text.tests.rules.FastPartitionerTest;
import org.eclipse.jface.text.tests.rules.FastPartitionerZeroLengthTest;
import org.eclipse.jface.text.tests.rules.RuleBasedScannerDelimitersTest;
import org.eclipse.jface.text.tests.rules.ScannerColumnTest;
import org.eclipse.jface.text.tests.rules.WordRuleTest;
import org.eclipse.jface.text.tests.source.AnnotationRulerColumnTest;
import org.eclipse.jface.text.tests.source.LineNumberRulerColumnTest;
import org.eclipse.jface.text.tests.source.SourceViewerBackgroundTest;
import org.eclipse.jface.text.tests.source.SourceViewerComputeStyleRangesTest;
import org.eclipse.jface.text.tests.source.inlined.AnnotationOnTabTest;
import org.eclipse.jface.text.tests.source.inlined.InlinedAnnotationFontTest;
import org.eclipse.jface.text.tests.source.inlined.InlinedAnnotationSupportTest;
import org.eclipse.jface.text.tests.source.inlined.LineContentBoundsDrawingTest;
import org.eclipse.jface.text.tests.templates.persistence.TemplatePersistenceDataTest;

/**
 * Test Suite for org.eclipse.jface.text.
 *
 * @since 3.0
 */
@Suite
@SelectClasses({
		AnnotationRulerColumnTest.class,
		LineNumberRulerColumnTest.class,
		SourceViewerBackgroundTest.class,
		SourceViewerComputeStyleRangesTest.class,
		HTML2TextReaderTest.class,
		HyperlinkManagerTest.class,
		TextHoverPopupTest.class,
		TextPresentationTest.class,
		DefaultUndoManagerTest.class,
		TextViewerTest.class,
		TextViewerUndoManagerTest.class,
		DefaultPairMatcherTest.class,
		DefaultPairMatcherTest2.class,
		AsyncContentAssistTest.class,
		FilteringAsyncContentAssistTests.class,
		IncrementalAsyncContentAssistTests.class,
		ContextInformationTest.class,
		ContextInformationPresenterTest.class,

		AbstractReconcilerTest.class,
		FastAbstractReconcilerTest.class,
		ReconcilerFailureTest.class,
		ReconcilerResetOrderingTest.class,

		FastPartitionerZeroLengthTest.class,
		FastPartitionerTest.class,
		ScannerColumnTest.class,
		RuleBasedScannerDelimitersTest.class,
		WordRuleTest.class,

		TemplatePersistenceDataTest.class,
		LineContentBoundsDrawingTest.class,
		AnnotationOnTabTest.class,
		InlinedAnnotationSupportTest.class,
		InlinedAnnotationFontTest.class,
		CodeMiningTest.class,
		CodeMiningRepaintTest.class,
		CodeMiningLineHeaderAnnotationTest.class,
		CodeMiningProjectionViewerTest.class,
		CodeMiningAnnotationReattachTest.class,
		CodeMiningFilterTest.class,
		VisibleLinesTest.class,

		TabsToSpacesConverterTest.class,
		DefaultTextDoubleClickStrategyTest.class,
		MultiSelectionTest.class,
		FindReplaceDocumentAdapterContentProposalProviderTest.class,
		ProjectionViewerTest.class,
		TestWhitespaceCharacterPainter.class
})
public class JFaceTextTestSuite {
	// see @SelectClasses
}
