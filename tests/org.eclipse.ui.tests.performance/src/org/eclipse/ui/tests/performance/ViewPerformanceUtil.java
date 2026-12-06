/*******************************************************************************
 * Copyright (c) 2004, 2026 IBM Corporation and others.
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

package org.eclipse.ui.tests.performance;

import java.util.Collection;
import java.util.Set;
import java.util.TreeSet;

import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.views.IViewCategory;
import org.eclipse.ui.views.IViewDescriptor;

/**
 * @since 3.1
 */
public final class ViewPerformanceUtil {

	public static final String PROJECT_EXPLORER = "org.eclipse.ui.navigator.ProjectExplorer";

	private static final String BASIC_CATEGORY = "org.eclipse.ui";

	private static final String VIEWS_PATTERN = "org.eclipse.ui.views";

	private ViewPerformanceUtil() {
	}

	public static Collection<String> getAllTestableViewIds() {
		Set<String> result = new TreeSet<>();
		// match by category id; in e4, getCategoryPath() contains the category label
		for (IViewCategory category : PlatformUI.getWorkbench().getViewRegistry().getCategories()) {
			// only test basic views
			if (!BASIC_CATEGORY.equals(category.getId())) {
				continue;
			}
			for (IViewDescriptor descriptor : category.getViews()) {
				String id = descriptor.getId();
				if (id.contains(VIEWS_PATTERN) || id.equals(PROJECT_EXPLORER)) {
					result.add(id);
				}
			}
		}
		return result;
	}
}
