/*******************************************************************************
 *  Copyright (c) 2009, 2015 IBM Corporation and others.
 *
 *  This program and the accompanying materials
 *  are made available under the terms of the Eclipse Public License 2.0
 *  which accompanies this distribution, and is available at
 *  https://www.eclipse.org/legal/epl-2.0/
 *
 *  SPDX-License-Identifier: EPL-2.0
 *
 *  Contributors:
 *      IBM Corporation - initial API and implementation
 *      Remy Chi Jian Suen <remy.suen@gmail.com> - bug 137650
 *******************************************************************************/

package org.eclipse.e4.ui.css.swt.properties.custom;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Label;
import org.w3c.dom.css.CSSValue;

/**
 * We support some additional SWT-specific values
 */
public class CSSPropertyAlignmentSWTHandler extends AbstractCSSPropertySWTHandler{

	private static final String DEFAULT_ALIGNMENT = "org.eclipse.e4.ui.css.swt.defaultAlignment"; //$NON-NLS-1$

	/**
	 * Restores the alignment the button or label had before CSS styled it.
	 */
	public static void restoreDefaultAlignment(Control control) {
		if (control.getData(DEFAULT_ALIGNMENT) instanceof Integer alignment) {
			control.setData(DEFAULT_ALIGNMENT, null);
			if (control instanceof Button button) {
				button.setAlignment(alignment);
			} else if (control instanceof Label label) {
				label.setAlignment(alignment);
			}
		}
	}

	private static void storeDefaultAlignment(Control control, int alignment) {
		if (control.getData(DEFAULT_ALIGNMENT) == null) {
			control.setData(DEFAULT_ALIGNMENT, Integer.valueOf(alignment));
		}
	}

	@Override
	public void applyCSSProperty(Control control, String property,
			CSSValue value, String pseudo, CSSEngine engine) throws Exception {
		if (control instanceof Button button) {
			int alignment = toAlignment(value.getCssText(), true);
			if (alignment != SWT.NONE) {
				storeDefaultAlignment(button, button.getAlignment());
				button.setAlignment(alignment);
			}
		} else if (control instanceof Label label) {
			int alignment = toAlignment(value.getCssText(), false);
			if (alignment != SWT.NONE) {
				storeDefaultAlignment(label, label.getAlignment());
				label.setAlignment(alignment);
			}
		}
	}

	/**
	 * Returns the SWT alignment for the CSS value, or {@link SWT#NONE} for values
	 * that are not supported, such as {@code inherit}.
	 */
	private static int toAlignment(String cssText, boolean button) {
		return switch (cssText.toLowerCase()) {
		case "left" -> SWT.LEFT;
		case "lead" -> SWT.LEAD;
		case "right" -> SWT.RIGHT;
		case "trail" -> SWT.TRAIL;
		case "center" -> SWT.CENTER;
		case "up" -> button ? SWT.UP : SWT.NONE;
		case "down" -> button ? SWT.DOWN : SWT.NONE;
		default -> SWT.NONE;
		};
	}

	@Override
	public String retrieveCSSProperty(Control control, String property,
			String pseudo, CSSEngine engine) throws Exception {
		if (control instanceof Button button) {
			switch(button.getAlignment()){
			case SWT.RIGHT: return "right";  //Note same value as SWT.TRAIL
			case SWT.LEFT: return "left";  //Note same value as SWT.LEAD
			case SWT.CENTER: return "center";
			case SWT.UP: return "up";
			case SWT.DOWN: return "down";
			}
		}
		else if (control instanceof Label label) {
			switch(label.getAlignment()){
			case SWT.RIGHT: return "right";  //Note same value as SWT.TRAIL
			case SWT.LEFT: return "left";  //Note same value as SWT.LEAD
			case SWT.CENTER: return "center";
			}
		}
		return null;
	}
}
