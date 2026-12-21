/*******************************************************************************
 * Copyright (c) 2000, 2026 IBM Corporation and others.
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
package org.eclipse.ui.tests.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.eclipse.e4.ui.model.application.ui.advanced.MPerspective;
import org.eclipse.e4.ui.model.application.ui.advanced.MPerspectiveStack;
import org.eclipse.e4.ui.workbench.modeling.EModelService;
import org.eclipse.ui.IPerspectiveDescriptor;
import org.eclipse.ui.IPerspectiveRegistry;
import org.eclipse.ui.ISharedImages;
import org.eclipse.ui.IWorkbenchPage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.internal.WorkbenchImages;
import org.eclipse.ui.internal.WorkbenchWindow;
import org.eclipse.ui.tests.harness.util.ArrayUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

public class IPerspectiveRegistryTest {

	private IPerspectiveRegistry fReg;

	@BeforeEach
	public void setUp() {
		fReg = PlatformUI.getWorkbench().getPerspectiveRegistry();
	}

	@Test
	public void testFindPerspectiveWithId() {
		IPerspectiveDescriptor pers = (IPerspectiveDescriptor) ArrayUtil
				.pickRandom(fReg.getPerspectives());

		IPerspectiveDescriptor suspect = fReg.findPerspectiveWithId(pers
				.getId());
		assertNotNull(suspect);
		assertEquals(pers, suspect);

		suspect = fReg.findPerspectiveWithId(IConstants.FakeID);
		assertNull(suspect);
	}

	@Disabled
	@Test
	public void testFindPerspectiveWithLabel() {
		IPerspectiveDescriptor pers = (IPerspectiveDescriptor) ArrayUtil.pickRandom(fReg.getPerspectives());

		IPerspectiveDescriptor suspect = fReg.findPerspectiveWithLabel(pers.getLabel());
		assertNotNull(suspect);
		assertEquals(pers, suspect);

		suspect = fReg.findPerspectiveWithLabel(IConstants.FakeLabel);
		assertNull(suspect);
	}

	@Test
	public void testGetDefaultPerspective() {
		String id = fReg.getDefaultPerspective();
		assertNotNull(id);

		IPerspectiveDescriptor suspect = fReg.findPerspectiveWithId(id);
		assertNotNull(suspect);
	}

	@Test
	public void testSetDefaultPerspective() {
		IPerspectiveDescriptor pers = (IPerspectiveDescriptor) ArrayUtil
				.pickRandom(fReg.getPerspectives());
		fReg.setDefaultPerspective(pers.getId());

		assertEquals(pers.getId(), fReg.getDefaultPerspective());
	}

	@Test
	public void testGetPerspectives() throws Throwable {
		IPerspectiveDescriptor[] pers = fReg.getPerspectives();
		assertNotNull(pers);

		for (IPerspectiveDescriptor per : pers) {
			assertNotNull(per);
		}
	}

	/**
	 * Perspectives contributed directly into the model (not via the extension
	 * point) must still be registered so they are listed and can be opened by id.
	 */
	@Test
	public void testModelPerspective() {
		WorkbenchWindow window = (WorkbenchWindow) PlatformUI.getWorkbench().getActiveWorkbenchWindow();
		EModelService modelService = window.getService(EModelService.class);

		List<MPerspectiveStack> stacks = modelService.findElements(window.getModel(), null, MPerspectiveStack.class);
		assertFalse(stacks.isEmpty(), "expected a perspective stack in the active window");
		MPerspectiveStack stack = stacks.get(0);

		String id = "org.eclipse.ui.tests.modelContributedPerspective";
		String label = "Model Contributed Perspective";
		MPerspective perspective = modelService.createModelElement(MPerspective.class);
		perspective.setElementId(id);
		perspective.setLabel(label);
		perspective.setToBeRendered(false);
		stack.getChildren().add(perspective);

		try {
			// It must appear in the list backing the "Open Perspective" dialog.
			assertTrue(Arrays.stream(fReg.getPerspectives()).anyMatch(d -> id.equals(d.getId())),
					"the model-contributed perspective should be listed in the registry");

			// It must be resolvable by id so that opening it actually works.
			IPerspectiveDescriptor descriptor = fReg.findPerspectiveWithId(id);
			assertNotNull(descriptor, "model-contributed perspective must be resolvable by id");
			assertEquals(id, descriptor.getId());
			assertEquals(label, descriptor.getLabel());
		} finally {
			stack.getChildren().remove(perspective);
			IPerspectiveDescriptor descriptor = fReg.findPerspectiveWithId(id);
			if (descriptor != null) {
				fReg.deletePerspective(descriptor);
			}
		}
	}

	/**
	 * A perspective whose contributing bundle is gone must fall back to the default
	 * icon instead of loading the one its model element names.
	 */
	@Test
	public void testModelPerspectiveWithUninstalledIconBundle() {
		WorkbenchWindow window = (WorkbenchWindow) PlatformUI.getWorkbench().getActiveWorkbenchWindow();
		EModelService modelService = window.getService(EModelService.class);

		List<MPerspectiveStack> stacks = modelService.findElements(window.getModel(), null, MPerspectiveStack.class);
		assertFalse(stacks.isEmpty(), "expected a perspective stack in the active window");
		MPerspectiveStack stack = stacks.get(0);

		String id = "org.eclipse.ui.tests.perspectiveWithUninstalledIconBundle";
		MPerspective perspective = modelService.createModelElement(MPerspective.class);
		perspective.setElementId(id);
		perspective.setLabel("Perspective With Uninstalled Icon Bundle");
		perspective.setIconURI("platform:/plugin/org.eclipse.ui.tests.uninstalled/icons/missing.svg");
		perspective.setToBeRendered(false);
		stack.getChildren().add(perspective);

		try {
			fReg.getPerspectives(); // registers perspectives added to the model
			IPerspectiveDescriptor descriptor = fReg.findPerspectiveWithId(id);
			assertNotNull(descriptor, "model-contributed perspective must be resolvable by id");
			assertEquals(WorkbenchImages.getImageDescriptor(ISharedImages.IMG_ETOOL_DEF_PERSPECTIVE), descriptor.getImageDescriptor(),
					"the default perspective icon must be used for an uninstalled bundle");
		} finally {
			stack.getChildren().remove(perspective);
			IPerspectiveDescriptor descriptor = fReg.findPerspectiveWithId(id);
			if (descriptor != null) {
				fReg.deletePerspective(descriptor);
			}
		}
	}

	@Test
	@Disabled
	public void XXXtestDeleteClonedPerspective() {
		IWorkbenchPage page = PlatformUI.getWorkbench()
				.getActiveWorkbenchWindow().getActivePage();
		String perspId = page.getPerspective().getId() + ".1";
		IPerspectiveDescriptor desc = fReg.clonePerspective(perspId, perspId, page.getPerspective());
		page.setPerspective(desc);

		assertNotNull(fReg.findPerspectiveWithId(perspId));

		page.closePerspective(desc, false, false);
		fReg.deletePerspective(desc);

		assertNull(fReg.findPerspectiveWithId(perspId));
	}
}
