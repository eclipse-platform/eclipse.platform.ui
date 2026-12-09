/*******************************************************************************
 * Copyright (c) 2026 Vector Informatik GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.ui.tests.dialogs;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Comparator;
import java.util.List;

import org.eclipse.ui.internal.dialogs.PrecedenceSelection;
import org.junit.jupiter.api.Test;

public class PrecedenceSelectionTest {

	private static PrecedenceSelection<String> selection(List<String> enabled) {
		return new PrecedenceSelection<>(List.of("d", "c", "b", "a"), enabled, Comparator.naturalOrder());
	}

	@Test
	public void testEnabledItemsComeFirstInTheirOrder() {
		PrecedenceSelection<String> selection = selection(List.of("c", "a", "unknown"));
		assertEquals(List.of("c", "a"), selection.getEnabled());
		assertEquals(List.of("c", "a", "b", "d"), selection.getItems());
	}

	@Test
	public void testEnabledItemGetsLowestPrecedence() {
		PrecedenceSelection<String> selection = selection(List.of("c", "a"));
		selection.setEnabled("d", true);
		assertEquals(List.of("c", "a", "d", "b"), selection.getItems());
	}

	@Test
	public void testDisabledItemReturnsToTheOrderOfDisabledItems() {
		PrecedenceSelection<String> selection = selection(List.of("c", "a"));
		selection.setEnabled("c", false);
		assertEquals(List.of("a", "b", "c", "d"), selection.getItems());
	}

	@Test
	public void testOnlyEnabledItemsMoveWithinEnabledItems() {
		PrecedenceSelection<String> selection = selection(List.of("c", "a"));
		assertFalse(selection.canMove("c", -1));
		assertFalse(selection.canMove("a", 1));
		assertFalse(selection.canMove("b", -1));
		assertTrue(selection.canMove("a", -1));
		selection.move("a", -1);
		assertEquals(List.of("a", "c", "b", "d"), selection.getItems());
	}
}
