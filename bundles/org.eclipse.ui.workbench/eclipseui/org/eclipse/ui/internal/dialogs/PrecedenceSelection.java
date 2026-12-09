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
package org.eclipse.ui.internal.dialogs;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Items of which some are enabled in an order of precedence. The enabled items
 * come first, in their order of precedence, followed by the disabled items in
 * the order of a comparator, so that only the order of the enabled items can be
 * changed.
 *
 * @param <T> the type of the items
 */
public final class PrecedenceSelection<T> {

	private final List<T> enabled;
	private final List<T> disabled = new ArrayList<>();
	private final Comparator<? super T> disabledOrder;

	/**
	 * @param items         all items
	 * @param enabled       the enabled items in their order of precedence; items
	 *                      not contained in <code>items</code> are ignored
	 * @param disabledOrder the order of the disabled items
	 */
	public PrecedenceSelection(List<T> items, List<T> enabled, Comparator<? super T> disabledOrder) {
		this.enabled = new ArrayList<>(enabled.stream().filter(items::contains).distinct().toList());
		this.disabledOrder = disabledOrder;
		items.stream().filter(item -> !this.enabled.contains(item)).forEach(disabled::add);
		disabled.sort(disabledOrder);
	}

	/**
	 * @return all items, the enabled ones first
	 */
	public List<T> getItems() {
		return Stream.concat(enabled.stream(), disabled.stream()).toList();
	}

	/**
	 * @return the enabled items in their order of precedence
	 */
	public List<T> getEnabled() {
		return List.copyOf(enabled);
	}

	public boolean isEnabled(T item) {
		return enabled.contains(item);
	}

	/**
	 * Enables an item with the lowest precedence, or disables it.
	 */
	public void setEnabled(T item, boolean enable) {
		if (enable && disabled.remove(item)) {
			enabled.add(item);
		} else if (!enable && enabled.remove(item)) {
			disabled.add(item);
			disabled.sort(disabledOrder);
		}
	}

	/**
	 * @param offset the number of positions to move the item by, negative for
	 *               a higher precedence
	 * @return whether the item is enabled and can be moved by the offset within
	 *         the enabled items
	 */
	public boolean canMove(T item, int offset) {
		int index = enabled.indexOf(item);
		int newIndex = index + offset;
		return index >= 0 && newIndex >= 0 && newIndex < enabled.size();
	}

	/**
	 * Moves an enabled item within the enabled items, if possible.
	 *
	 * @see #canMove(Object, int)
	 */
	public void move(T item, int offset) {
		if (canMove(item, offset)) {
			int index = enabled.indexOf(item);
			enabled.remove(index);
			enabled.add(index + offset, item);
		}
	}
}
