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
package org.eclipse.e4.ui.internal.workbench.renderers.swt;

import org.eclipse.e4.ui.css.core.engine.CSSEngine;
import org.eclipse.e4.ui.css.swt.properties.AbstractCSSPropertySWTHandler;
import org.eclipse.e4.ui.workbench.renderers.swt.SashLayout;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.w3c.dom.css.CSSPrimitiveValue;
import org.w3c.dom.css.CSSValue;

/**
 * Applies {@code swt-sash-width}, the width of the sashes between the parts of
 * a part sash container, to the {@link SashLayout} of its composite.
 */
public class CSSPropertySashWidthSWTHandler extends AbstractCSSPropertySWTHandler {

	@Override
	protected void applyCSSProperty(Control control, String property, CSSValue value, String pseudo, CSSEngine engine)
			throws Exception {
		if (control instanceof Composite composite && composite.getLayout() instanceof SashLayout layout
				&& value instanceof CSSPrimitiveValue primitive
				&& primitive.getPrimitiveType() == CSSPrimitiveValue.CSS_PX) {
			layout.setSashWidth((int) primitive.getFloatValue(CSSPrimitiveValue.CSS_PX));
		}
	}

	@Override
	protected String retrieveCSSProperty(Control control, String property, String pseudo, CSSEngine engine)
			throws Exception {
		if (control instanceof Composite composite && composite.getLayout() instanceof SashLayout layout) {
			return layout.getSashWidth() + "px"; //$NON-NLS-1$
		}
		return null;
	}
}
