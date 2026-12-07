/*******************************************************************************
 * Copyright (c) 2026 vogella GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.ui.tests.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.eclipse.e4.core.contexts.ContextInjectionFactory;
import org.eclipse.e4.core.contexts.IEclipseContext;
import org.eclipse.e4.ui.model.application.MApplication;
import org.eclipse.e4.ui.model.application.descriptor.basic.MPartDescriptor;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.basic.MPartStack;
import org.eclipse.e4.ui.model.application.ui.basic.MWindow;
import org.eclipse.e4.ui.workbench.modeling.EModelService;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.internal.registry.ViewRegistry;
import org.junit.jupiter.api.Test;

/**
 * Tests that persisted view parts get the current icon of their view
 * contribution.
 */
public class ViewRegistryIconTest {

	private static final String VIEW_ID = "org.eclipse.ui.tests.api.MockViewPart";

	private static final String STALE_ICON = "platform:/plugin/org.eclipse.ui.tests/icons/stale.png";

	private static final String CUSTOM_ICON = "platform:/plugin/org.eclipse.ui.tests/icons/custom.png";

	@Test
	public void testPersistedPartsGetChangedDescriptorIcon() {
		IEclipseContext workbenchContext = PlatformUI.getWorkbench().getService(IEclipseContext.class);
		EModelService modelService = workbenchContext.get(EModelService.class);

		MApplication application = modelService.createModelElement(MApplication.class);
		MPartDescriptor descriptor = modelService.createModelElement(MPartDescriptor.class);
		descriptor.setElementId(VIEW_ID);
		descriptor.setIconURI(STALE_ICON);
		application.getDescriptors().add(descriptor);

		MWindow window = modelService.createModelElement(MWindow.class);
		application.getChildren().add(window);
		MPart shared = createPart(modelService, VIEW_ID, STALE_ICON);
		MPart secondary = createPart(modelService, VIEW_ID + ":1", STALE_ICON);
		window.getSharedElements().add(shared);
		window.getSharedElements().add(secondary);
		MPart customized = createPart(modelService, VIEW_ID, CUSTOM_ICON);
		MPart otherView = createPart(modelService, VIEW_ID + "2", STALE_ICON);
		MPartStack stack = modelService.createModelElement(MPartStack.class);
		stack.getChildren().add(customized);
		stack.getChildren().add(otherView);
		window.getChildren().add(stack);

		IEclipseContext context = workbenchContext.createChild();
		context.set(MApplication.class, application);
		try {
			ContextInjectionFactory.make(ViewRegistry.class, context);
		} finally {
			context.dispose();
		}

		String icon = descriptor.getIconURI();
		assertNotEquals(STALE_ICON, icon);
		assertEquals(icon, shared.getIconURI());
		assertEquals(icon, secondary.getIconURI());
		assertEquals(CUSTOM_ICON, customized.getIconURI());
		assertEquals(STALE_ICON, otherView.getIconURI());
	}

	private static MPart createPart(EModelService modelService, String id, String iconURI) {
		MPart part = modelService.createModelElement(MPart.class);
		part.setElementId(id);
		part.setIconURI(iconURI);
		return part;
	}
}
