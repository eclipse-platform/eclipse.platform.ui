/*******************************************************************************
 * Copyright (c) 2010, 2015 IBM Corporation and others.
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
package org.eclipse.e4.ui.css.swt.properties.css2;

import org.eclipse.e4.ui.css.core.impl.dom.CssValues.CssList;
import org.eclipse.e4.ui.css.core.impl.dom.CssValues.CssNumeric;
import org.eclipse.e4.ui.css.core.impl.dom.CssValues.CssPrimitive;
import org.eclipse.e4.ui.css.core.dom.properties.css2.AbstractCSSPropertyMarginHandler;
import org.eclipse.e4.ui.css.core.dom.properties.css2.ICSSPropertyMarginHandler;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.CSSSWTConstants;
import org.eclipse.e4.ui.css.swt.helpers.SWTElementHelpers;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Layout;
import org.eclipse.swt.widgets.Widget;
import org.w3c.dom.css.CSSValue;

public class CSSPropertyMarginSWTHandler extends
AbstractCSSPropertyMarginHandler {

	public static final ICSSPropertyMarginHandler INSTANCE = new CSSPropertyMarginSWTHandler();

	private static final int TOP = 0;
	private static final int RIGHT = 1;
	private static final int BOTTOM = 2;
	private static final int LEFT = 3;

	private static final String DEFAULT_MARGINS = "org.eclipse.e4.ui.css.swt.defaultMargins"; //$NON-NLS-1$

	/**
	 * Restores the margins CSS styled on the layout of the control's margin
	 * wrapper to the values they had before.
	 */
	public static void restoreDefaultMargins(Control control) {
		Composite parent = control.getParent();
		if (parent == null || !(parent.getData(DEFAULT_MARGINS) instanceof Integer[] margins)) {
			return;
		}
		parent.setData(DEFAULT_MARGINS, null);
		if (parent.getLayout() instanceof GridLayout layout) {
			for (int side = TOP; side <= LEFT; side++) {
				if (margins[side] != null) {
					setMargin(layout, side, margins[side].intValue());
				}
			}
		}
	}

	private static void storeDefaultMargin(Composite parent, GridLayout layout, int side) {
		Integer[] margins = parent.getData(DEFAULT_MARGINS) instanceof Integer[] stored ? stored : new Integer[4];
		if (margins[side] == null) {
			margins[side] = Integer.valueOf(getMargin(layout, side));
			parent.setData(DEFAULT_MARGINS, margins);
		}
	}

	private static int getMargin(GridLayout layout, int side) {
		return switch (side) {
		case TOP -> layout.marginTop;
		case RIGHT -> layout.marginRight;
		case BOTTOM -> layout.marginBottom;
		default -> layout.marginLeft;
		};
	}

	private static void setMargin(GridLayout layout, int side, int pixelValue) {
		switch (side) {
		case TOP -> layout.marginTop = pixelValue;
		case RIGHT -> layout.marginRight = pixelValue;
		case BOTTOM -> layout.marginBottom = pixelValue;
		default -> layout.marginLeft = pixelValue;
		}
	}

	@Override
	public boolean applyCSSProperty(Object element, String property,
			CSSValue value, String pseudo, CSSEngine engine) throws Exception {

		return super.applyCSSProperty(element, property, value, pseudo, engine);
	}

	@Override
	public void applyCSSPropertyMargin(Object element, CSSValue value,
			String pseudo, CSSEngine engine) throws Exception {

		// If single value then assigned to all four margins
		if (value instanceof CssPrimitive) {
			setMargin(element, TOP, value);
			setMargin(element, RIGHT, value);
			setMargin(element, BOTTOM, value);
			setMargin(element, LEFT, value);
			return;
		}

		if (value instanceof CssList valueList) {
			int length = valueList.getLength();

			if(length < 2 || length > 4) {
				throw new IllegalArgumentException("Invalid margin property list length");
			}

			switch (length) {
			case 4:
				// If four values then assigned top/right/bottom/left
				setMargin(element, TOP, valueList.item(0));
				setMargin(element, RIGHT, valueList.item(1));
				setMargin(element, BOTTOM, valueList.item(2));
				setMargin(element, LEFT, valueList.item(3));
				break;
			case 3:
				// If three values then assigned top=v1, left=v2, right=v2, bottom=v3
				setMargin(element, TOP, valueList.item(0));
				setMargin(element, RIGHT, valueList.item(1));
				setMargin(element, BOTTOM, valueList.item(2));
				setMargin(element, LEFT, valueList.item(1));
				break;
			case 2:
				// If two values then assigned top/bottom=v1, left/right=v2
				setMargin(element, TOP, valueList.item(0));
				setMargin(element, RIGHT, valueList.item(1));
				setMargin(element, BOTTOM, valueList.item(0));
				setMargin(element, LEFT, valueList.item(1));
			}
		} else {
			throw new IllegalArgumentException("Invalid margin property value");
		}
	}

	@Override
	public void applyCSSPropertyMarginTop(Object element, CSSValue value,
			String pseudo, CSSEngine engine) throws Exception {
		setMargin(element, TOP, value);
	}

	@Override
	public void applyCSSPropertyMarginRight(Object element, CSSValue value,
			String pseudo, CSSEngine engine) throws Exception {
		setMargin(element, RIGHT, value);
	}

	@Override
	public void applyCSSPropertyMarginBottom(Object element, CSSValue value,
			String pseudo, CSSEngine engine) throws Exception {
		setMargin(element, BOTTOM, value);
	}

	@Override
	public void applyCSSPropertyMarginLeft(Object element, CSSValue value,
			String pseudo, CSSEngine engine) throws Exception {
		setMargin(element, LEFT, value);
	}

	@Override
	public String retrieveCSSPropertyMargin(Object element, String pseudo,
			CSSEngine engine) throws Exception {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public String retrieveCSSPropertyMarginTop(Object element, String pseudo,
			CSSEngine engine) throws Exception {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public String retrieveCSSPropertyMarginRight(Object element, String pseudo,
			CSSEngine engine) throws Exception {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public String retrieveCSSPropertyMarginBottom(Object element,
			String pseudo, CSSEngine engine) throws Exception {
		// TODO Auto-generated method stub
		return null;
	}

	@Override
	public String retrieveCSSPropertyMarginLeft(Object element, String pseudo,
			CSSEngine engine) throws Exception {
		// TODO Auto-generated method stub
		return null;
	}

	private GridLayout getLayout(Control control) {
		if (control == null) {
			return null;
		}
		Composite parent = control.getParent();
		if (parent == null) {
			return null;
		}
		if(parent.getData(CSSSWTConstants.MARGIN_WRAPPER_KEY) == null) {
			return null;
		}

		Layout layout = parent.getLayout();
		if (layout == null || ! (layout instanceof GridLayout)) {
			return null;
		}
		return (GridLayout) layout;
	}

	private void setMargin(Object element, int side, CSSValue value) {
		if (!(value instanceof CssNumeric numeric)) {
			return;
		}
		int pixelValue = (int) numeric.value();

		Widget widget = SWTElementHelpers.getWidget(element);

		if(! (widget instanceof Control)) {
			return;
		}

		GridLayout layout = getLayout((Control) widget);
		if(layout == null) {
			return;
		}
		storeDefaultMargin(((Control) widget).getParent(), layout, side);
		setMargin(layout, side, pixelValue);
	}
}
