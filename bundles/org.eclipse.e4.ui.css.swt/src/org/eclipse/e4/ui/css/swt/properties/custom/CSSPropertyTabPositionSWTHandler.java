/*******************************************************************************
 * Copyright (c) 2013 IBM Corporation and others.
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
 *     Lars Vogel <Lars.Vogel@gmail.com> - Bug 422702
 *******************************************************************************/

package org.eclipse.e4.ui.css.swt.properties.custom;

import org.eclipse.e4.ui.css.core.impl.dom.CssValues.CssText;
import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.CTabFolder;
import org.eclipse.swt.widgets.Control;
import org.w3c.dom.css.CSSValue;

public class CSSPropertyTabPositionSWTHandler extends
AbstractCSSPropertySWTHandler {

	private static final String DEFAULT_TAB_POSITION = "org.eclipse.e4.ui.css.swt.defaultTabPosition"; //$NON-NLS-1$

	/**
	 * Restores the tab position the folder had before CSS styled it.
	 */
	public static void restoreDefaultTabPosition(CTabFolder folder) {
		if (folder.getData(DEFAULT_TAB_POSITION) instanceof Integer position) {
			folder.setData(DEFAULT_TAB_POSITION, null);
			folder.setTabPosition(position);
		}
	}

	private static void storeDefaultTabPosition(CTabFolder folder) {
		if (folder.getData(DEFAULT_TAB_POSITION) == null) {
			folder.setData(DEFAULT_TAB_POSITION, Integer.valueOf(folder.getTabPosition()));
		}
	}

	@Override
	protected void applyCSSProperty(Control control, String property,
			CSSValue value, String pseudo, CSSEngine engine) throws Exception {
		if (!(control instanceof CTabFolder tabFolder) || !(value instanceof CssText text)
				|| text.kind() != CssText.Kind.IDENT) {
			return;
		}

		String position = text.value();
		switch (position.toLowerCase()) {
		case "bottom":
			storeDefaultTabPosition(tabFolder);
			tabFolder.setTabPosition(SWT.BOTTOM);
			break;
		case "top":
			storeDefaultTabPosition(tabFolder);
			tabFolder.setTabPosition(SWT.TOP);
			break;
		}
	}

	@Override
	protected String retrieveCSSProperty(Control control, String property,
			String pseudo, CSSEngine engine) throws Exception {
		if (control instanceof CTabFolder folder) {
			int position = folder.getTabPosition();

			if (position == SWT.TOP) {
				return "top";
			} else {
				return "bottom";
			}
		}
		return null;
	}

}
