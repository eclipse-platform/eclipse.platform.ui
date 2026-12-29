/*******************************************************************************
 * Copyright (c) 2026 Lars Vogel and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Lars Vogel <Lars.Vogel@vogella.com> - initial API and implementation
 *******************************************************************************/
package org.eclipse.e4.ui.css.swt.properties.custom;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.core.impl.dom.CssValues.CssNumber;
import org.eclipse.e4.ui.css.core.impl.dom.CssValues.CssNumeric;
import org.eclipse.e4.ui.css.core.impl.dom.CssValues.CssUnit;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.widgets.Control;
import org.w3c.dom.css.CSSValue;

/**
 * Applies the CSS properties that map directly onto a single
 * {@link CTabFolder} setter.
 */
public class CSSPropertyCTabFolderSWTHandler extends AbstractCSSPropertySWTHandler {

	private record BooleanProperty(BiConsumer<CTabFolder, Boolean> setter, Predicate<CTabFolder> getter) {
	}

	/**
	 * @param defaultGetter reads the value to restore when the CSS rule no
	 *                      longer applies
	 */
	private record IntProperty(Function<CSSValue, Integer> parser, BiConsumer<CTabFolder, Integer> setter,
			ToIntFunction<CTabFolder> getter, ToIntFunction<CTabFolder> defaultGetter) {
	}

	private static final String DEFAULT_VALUES = "org.eclipse.e4.ui.css.swt.defaultCTabFolderValues"; //$NON-NLS-1$

	/**
	 * Properties that hold the folder's state rather than its style, so a reset
	 * must not restore them.
	 */
	private static final Set<String> STATE_PROPERTIES = Set.of("swt-maximized", "swt-minimized"); //$NON-NLS-1$ //$NON-NLS-2$

	private static final Map<String, BooleanProperty> BOOLEAN_PROPERTIES = Map.ofEntries(
			Map.entry("border-visible", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setBorderVisible, CTabFolder::getBorderVisible)),
			Map.entry("swt-maximize-visible", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setMaximizeVisible, CTabFolder::getMaximizeVisible)),
			Map.entry("swt-minimize-visible", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setMinimizeVisible, CTabFolder::getMinimizeVisible)),
			Map.entry("swt-maximized", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setMaximized, CTabFolder::getMaximized)),
			Map.entry("swt-minimized", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setMinimized, CTabFolder::getMinimized)),
			Map.entry("swt-simple", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setSimple, CTabFolder::getSimple)),
			Map.entry("swt-single", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setSingle, CTabFolder::getSingle)),
			Map.entry("swt-unselected-close-visible", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setUnselectedCloseVisible, CTabFolder::getUnselectedCloseVisible)),
			Map.entry("swt-unselected-image-visible", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setUnselectedImageVisible, CTabFolder::getUnselectedImageVisible)),
			Map.entry("swt-selected-image-visible", //$NON-NLS-1$
					new BooleanProperty(CTabFolder::setSelectedImageVisible, CTabFolder::getSelectedImageVisible)));

	private static final Map<String, IntProperty> INT_PROPERTIES = Map.of(
			"swt-tab-height", //$NON-NLS-1$
			new IntProperty(
					value -> value instanceof CssNumeric numeric && numeric.unit() == CssUnit.PX
							? Integer.valueOf((int) numeric.value())
							: null,
					// getTabHeight() cannot tell a height the application fixed from the computed
					// one, so the computed height is restored rather than fixed at its current value
					CTabFolder::setTabHeight, CTabFolder::getTabHeight, folder -> SWT.DEFAULT),
			"swt-tab-text-minimum-characters", //$NON-NLS-1$
			new IntProperty(
					value -> value instanceof CssNumber number ? Integer.valueOf((int) number.value()) : null,
					CTabFolder::setMinimumCharacters, CTabFolder::getMinimumCharacters,
					CTabFolder::getMinimumCharacters));

	/**
	 * Restores the values the folder had before CSS styled it.
	 */
	public static void restoreDefaultValues(CTabFolder folder) {
		if (!(folder.getData(DEFAULT_VALUES) instanceof Map<?, ?> defaults)) {
			return;
		}
		folder.setData(DEFAULT_VALUES, null);
		defaults.forEach((property, value) -> {
			BooleanProperty booleanProperty = BOOLEAN_PROPERTIES.get(property);
			if (booleanProperty != null) {
				booleanProperty.setter().accept(folder, (Boolean) value);
			}
			IntProperty intProperty = INT_PROPERTIES.get(property);
			if (intProperty != null) {
				intProperty.setter().accept(folder, (Integer) value);
			}
		});
	}

	private static void storeDefaultValue(CTabFolder folder, String property, Object value) {
		if (STATE_PROPERTIES.contains(property)) {
			return;
		}
		@SuppressWarnings("unchecked")
		Map<String, Object> defaults = (Map<String, Object>) folder.getData(DEFAULT_VALUES);
		if (defaults == null) {
			defaults = new HashMap<>();
			folder.setData(DEFAULT_VALUES, defaults);
		}
		defaults.put(property, value);
	}

	private static boolean hasDefaultValue(CTabFolder folder, String property) {
		return folder.getData(DEFAULT_VALUES) instanceof Map<?, ?> defaults && defaults.containsKey(property);
	}

	@Override
	protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine)
			throws Exception {
		if (!(control instanceof CTabFolder folder)) {
			return;
		}
		BooleanProperty booleanProperty = BOOLEAN_PROPERTIES.get(property);
		if (booleanProperty != null) {
			Boolean newValue = (Boolean) engine.convert(value, Boolean.class, null);
			if (!hasDefaultValue(folder, property)) {
				storeDefaultValue(folder, property, Boolean.valueOf(booleanProperty.getter().test(folder)));
			}
			booleanProperty.setter().accept(folder, newValue);
			return;
		}
		IntProperty intProperty = INT_PROPERTIES.get(property);
		if (intProperty != null) {
			Integer parsed = intProperty.parser().apply(value);
			if (parsed != null) {
				if (!hasDefaultValue(folder, property)) {
					storeDefaultValue(folder, property, Integer.valueOf(intProperty.defaultGetter().applyAsInt(folder)));
				}
				intProperty.setter().accept(folder, parsed);
			}
		}
	}

	@Override
	protected String retrieveCSSProperty(Control control, String property, String pseudo, CSSEngine engine)
			throws Exception {
		if (!(control instanceof CTabFolder folder)) {
			return null;
		}
		BooleanProperty booleanProperty = BOOLEAN_PROPERTIES.get(property);
		if (booleanProperty != null) {
			return Boolean.toString(booleanProperty.getter().test(folder));
		}
		IntProperty intProperty = INT_PROPERTIES.get(property);
		if (intProperty != null) {
			return Integer.toString(intProperty.getter().applyAsInt(folder));
		}
		return null;
	}
}
