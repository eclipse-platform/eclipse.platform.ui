/*******************************************************************************
 * Copyright (c) 2020 Rolf Theunissen and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Rolf Theunissen - initial API and implementation
 ******************************************************************************/

package org.eclipse.e4.ui.workbench.renderers.swt;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import org.eclipse.core.expressions.EvaluationResult;
import org.eclipse.core.expressions.Expression;
import org.eclipse.core.expressions.IEvaluationContext;
import org.eclipse.e4.ui.model.application.MApplication;
import org.eclipse.e4.ui.model.application.ui.MCoreExpression;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.e4.ui.model.application.ui.basic.MPartStack;
import org.eclipse.e4.ui.model.application.ui.basic.MTrimmedWindow;
import org.eclipse.e4.ui.model.application.ui.menu.MDirectMenuItem;
import org.eclipse.e4.ui.model.application.ui.menu.MMenu;
import org.eclipse.e4.ui.model.application.ui.menu.MMenuContribution;
import org.eclipse.e4.ui.model.application.ui.menu.MMenuItem;
import org.eclipse.e4.ui.model.application.ui.menu.MPopupMenu;
import org.eclipse.e4.ui.tests.rules.WorkbenchContextExtension;
import org.eclipse.e4.ui.workbench.IPresentationEngine;
import org.eclipse.e4.ui.workbench.modeling.EModelService;
import org.eclipse.e4.ui.workbench.modeling.EPartService;
import org.eclipse.jface.action.Action;
import org.eclipse.jface.action.ContributionItem;
import org.eclipse.jface.action.MenuManager;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Menu;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

public class MenuManagerRendererTest {

	@RegisterExtension
	public WorkbenchContextExtension contextRule = new WorkbenchContextExtension();

	@Inject
	private EModelService ems;

	@Inject
	private MApplication application;

	private MMenu menu;
	private MTrimmedWindow window;

	@BeforeEach
	public void setUp() throws Exception {
		window = ems.createModelElement(MTrimmedWindow.class);
		application.getChildren().add(window);

		menu = ems.createModelElement(MMenu.class);
		window.setMainMenu(menu);
	}

	@Test
	public void testMMenuItem_Visible() {
		MMenuItem menuItem1 = ems.createModelElement(MDirectMenuItem.class);
		menu.getChildren().add(menuItem1);

		MMenuItem menyItem2 = ems.createModelElement(MDirectMenuItem.class);
		menyItem2.setVisible(false);
		menu.getChildren().add(menyItem2);

		contextRule.createAndRunWorkbench(window);
		MenuManager mm = getMenuManager();

		assertEquals(2, mm.getSize());
		assertTrue(mm.getItems()[0].isVisible());
		assertFalse(mm.getItems()[1].isVisible());

		menuItem1.setVisible(false);

		assertEquals(2, mm.getSize());
		assertFalse(mm.getItems()[0].isVisible());
		assertFalse(mm.getItems()[1].isVisible());

		menuItem1.setVisible(true);

		assertEquals(2, mm.getSize());
		assertTrue(mm.getItems()[0].isVisible());
		assertFalse(mm.getItems()[1].isVisible());
	}

	@Test
	public void testMMenuItem_ToBeRendered() {
		MMenuItem menuItem1 = ems.createModelElement(MDirectMenuItem.class);
		menu.getChildren().add(menuItem1);

		MMenuItem menyItem2 = ems.createModelElement(MDirectMenuItem.class);
		menyItem2.setToBeRendered(false);
		menu.getChildren().add(menyItem2);

		contextRule.createAndRunWorkbench(window);
		MenuManager mm = getMenuManager();

		assertEquals(1, mm.getSize());
		assertTrue(mm.getItems()[0].isVisible());

		menuItem1.setToBeRendered(false);

		assertEquals(0, mm.getSize());

		menuItem1.setToBeRendered(true);

		assertEquals(1, mm.getSize());
		assertTrue(mm.getItems()[0].isVisible());
	}

	@Test
	@Disabled("Bug 560200")
	public void testMMenu_ToBeRendered() {
		MMenu submenu1 = ems.createModelElement(MMenu.class);
		menu.getChildren().add(submenu1);

		MMenuItem menuItem1 = ems.createModelElement(MDirectMenuItem.class);
		submenu1.getChildren().add(menuItem1);

		MMenu submenu2 = ems.createModelElement(MMenu.class);
		submenu2.setToBeRendered(false);
		menu.getChildren().add(submenu2);

		MMenuItem menyItem2 = ems.createModelElement(MDirectMenuItem.class);
		submenu2.getChildren().add(menyItem2);

		contextRule.createAndRunWorkbench(window);
		MenuManager mm = getMenuManager();

		assertEquals(1, mm.getSize());
		assertTrue(mm.getItems()[0].isVisible());

		submenu1.setToBeRendered(false);

		assertEquals(0, mm.getSize());

		submenu1.setToBeRendered(true);

		assertEquals(1, mm.getSize());
		assertTrue(mm.getItems()[0].isVisible());
	}

	@Test
	public void testMenuBarRebuildsDoNotGrowWithContributions() {
		contextRule.createAndRunWorkbench(window);

		assertEquals(renderMenuBarWithContributions(1), renderMenuBarWithContributions(20));
	}

	private int renderMenuBarWithContributions(int count) {
		String menuId = "test.menubar." + count;
		MTrimmedWindow window2 = ems.createModelElement(MTrimmedWindow.class);
		MMenu menuBar = ems.createModelElement(MMenu.class);
		menuBar.setElementId(menuId);
		window2.setMainMenu(menuBar);
		for (int i = 0; i < count; i++) {
			MMenuContribution contribution = ems.createModelElement(MMenuContribution.class);
			contribution.setParentId(menuId);
			MMenuItem item = ems.createModelElement(MDirectMenuItem.class);
			item.setElementId(menuId + ".item" + i);
			item.setLabel("item" + i);
			contribution.getChildren().add(item);
			application.getMenuContributions().add(contribution);
		}
		int[] rebuilds = new int[1];
		MenuManager manager = new MenuManager("", menuId) {
			@Override
			public void update(boolean force) {
				if (force || isDirty()) {
					rebuilds[0]++;
				}
				super.update(force);
			}
		};
		getMenuManagerRenderer().linkModelToManager(menuBar, manager);
		application.getChildren().add(window2);

		assertEquals(count, manager.getSize());
		assertTrue(rebuilds[0] > 0);
		return rebuilds[0];
	}

	@Test
	public void testClosedMenuIsFilledWhenShown() {
		MMenu fileMenu = ems.createModelElement(MMenu.class);
		fileMenu.setLabel("File");
		menu.getChildren().add(fileMenu);
		fileMenu.getChildren().add(createItem("item1"));

		contextRule.createAndRunWorkbench(window);
		Menu swtMenu = getMenuManagerRenderer().getManager(fileMenu).getMenu();
		assertEquals(0, swtMenu.getItemCount());

		swtMenu.notifyListeners(SWT.Show, new Event());
		assertEquals(1, swtMenu.getItemCount());
		swtMenu.notifyListeners(SWT.Hide, new Event());

		fileMenu.getChildren().add(createItem("item2"));
		assertEquals(1, swtMenu.getItemCount());

		swtMenu.notifyListeners(SWT.Show, new Event());
		assertEquals(2, swtMenu.getItemCount());
	}

	@Test
	public void testClosedMenuWithNativeAcceleratorIsUpdated() {
		MMenu fileMenu = ems.createModelElement(MMenu.class);
		fileMenu.setLabel("File");
		menu.getChildren().add(fileMenu);
		fileMenu.getChildren().add(createItem("item1"));

		contextRule.createAndRunWorkbench(window);
		MenuManager fileManager = getMenuManagerRenderer().getManager(fileMenu);
		Action action = new Action("accelerated") {
		};
		action.setAccelerator(SWT.MOD1 | 'J');
		fileManager.add(action);

		fileMenu.getChildren().add(createItem("item2"));
		assertEquals(3, fileManager.getMenu().getItemCount());
	}

	@Test
	public void testClosedMenuWithAcceleratorInSubmenuIsUpdated() {
		MMenu fileMenu = ems.createModelElement(MMenu.class);
		fileMenu.setLabel("File");
		menu.getChildren().add(fileMenu);
		fileMenu.getChildren().add(createItem("item1"));
		MMenu subMenu = ems.createModelElement(MMenu.class);
		subMenu.setLabel("Sub");
		fileMenu.getChildren().add(subMenu);
		subMenu.getChildren().add(createItem("subItem"));

		contextRule.createAndRunWorkbench(window);
		Menu swtMenu = getMenuManagerRenderer().getManager(fileMenu).getMenu();
		swtMenu.notifyListeners(SWT.Show, new Event());
		swtMenu.notifyListeners(SWT.Hide, new Event());
		assertEquals(2, swtMenu.getItemCount());

		MenuManager subManager = getMenuManagerRenderer().getManager(subMenu);
		Action action = new Action("accelerated") {
		};
		action.setAccelerator(SWT.MOD1 | 'J');
		subManager.add(action);
		subManager.update(true);

		subMenu.setVisible(false);
		assertEquals(1, swtMenu.getItemCount());
	}

	@Test
	public void testClosedMenuShowsUnrenderedAndHiddenItemsWhenShown() {
		MMenu fileMenu = ems.createModelElement(MMenu.class);
		fileMenu.setLabel("File");
		menu.getChildren().add(fileMenu);
		MMenuItem item1 = createItem("item1");
		MMenuItem item2 = createItem("item2");
		MMenuItem item3 = createItem("item3");
		fileMenu.getChildren().addAll(List.of(item1, item2, item3));

		contextRule.createAndRunWorkbench(window);
		Menu swtMenu = getMenuManagerRenderer().getManager(fileMenu).getMenu();
		swtMenu.notifyListeners(SWT.Show, new Event());
		swtMenu.notifyListeners(SWT.Hide, new Event());
		assertEquals(3, swtMenu.getItemCount());

		item2.setToBeRendered(false);
		item3.setVisible(false);

		swtMenu.notifyListeners(SWT.Show, new Event());
		assertEquals(1, swtMenu.getItemCount());
		assertEquals("item1", swtMenu.getItem(0).getText());
	}

	private MMenuItem createItem(String label) {
		MMenuItem item = ems.createModelElement(MDirectMenuItem.class);
		item.setLabel(label);
		return item;
	}

	@Test
	public void testSubmenuWithUndecidedItemIsHiddenOnFirstOpening() {
		MPartStack stack = ems.createModelElement(MPartStack.class);
		window.getChildren().add(stack);
		MPart part = ems.createModelElement(MPart.class);
		part.setContributionURI("bundleclass://org.eclipse.e4.ui.tests/org.eclipse.e4.ui.tests.workbench.SampleView");
		stack.getChildren().add(part);
		MPopupMenu popup = ems.createModelElement(MPopupMenu.class);
		popup.setElementId("test.popup");
		part.getMenus().add(popup);
		MMenu subMenu = ems.createModelElement(MMenu.class);
		subMenu.setLabel("Sub");
		popup.getChildren().add(subMenu);
		UndecidedExpression expression = new UndecidedExpression();
		subMenu.getChildren().add(createItem("item", expression));

		contextRule.createAndRunWorkbench(window);
		Menu swtPopup = (Menu) application.getContext().get(IPresentationEngine.class).createGui(popup,
				part.getWidget(), part.getContext());
		// like a dynamic contribution, the plug-in of the tester loads when the submenu is filled
		getMenuManagerRenderer().getManager(subMenu).add(new ContributionItem() {
			@Override
			public void fill(Menu parent, int index) {
				expression.loaded = true;
			}

			@Override
			public boolean isVisible() {
				return !expression.loaded;
			}
		});

		swtPopup.notifyListeners(SWT.Show, new Event());

		assertTrue(expression.loaded);
		assertEquals(0, swtPopup.getItemCount());
	}

	@Test
	public void testNestedSubmenuWithUndecidedItemIsHiddenOnFirstOpening() {
		MPartStack stack = ems.createModelElement(MPartStack.class);
		window.getChildren().add(stack);
		MPart part = ems.createModelElement(MPart.class);
		part.setContributionURI("bundleclass://org.eclipse.e4.ui.tests/org.eclipse.e4.ui.tests.workbench.SampleView");
		stack.getChildren().add(part);
		MPopupMenu popup = ems.createModelElement(MPopupMenu.class);
		popup.setElementId("test.popup");
		part.getMenus().add(popup);
		MMenu outer = ems.createModelElement(MMenu.class);
		outer.setLabel("Outer");
		popup.getChildren().add(outer);
		MMenu inner = ems.createModelElement(MMenu.class);
		inner.setLabel("Inner");
		outer.getChildren().add(inner);
		UndecidedExpression expression = new UndecidedExpression();
		inner.getChildren().add(createItem("item", expression));

		contextRule.createAndRunWorkbench(window);
		Menu swtPopup = (Menu) application.getContext().get(IPresentationEngine.class).createGui(popup,
				part.getWidget(), part.getContext());
		getMenuManagerRenderer().getManager(inner).add(new ContributionItem() {
			@Override
			public void fill(Menu parent, int index) {
				expression.loaded = true;
			}

			@Override
			public boolean isVisible() {
				return !expression.loaded;
			}
		});

		swtPopup.notifyListeners(SWT.Show, new Event());

		assertTrue(expression.loaded);
		assertEquals(0, swtPopup.getItemCount());
	}

	@Test
	public void testSubmenuBelowVisibilityLevelsIsNotFilled() {
		MPartStack stack = ems.createModelElement(MPartStack.class);
		window.getChildren().add(stack);
		MPart part = ems.createModelElement(MPart.class);
		part.setContributionURI("bundleclass://org.eclipse.e4.ui.tests/org.eclipse.e4.ui.tests.workbench.SampleView");
		stack.getChildren().add(part);
		MPopupMenu popup = ems.createModelElement(MPopupMenu.class);
		popup.setElementId("test.popup");
		part.getMenus().add(popup);
		MMenu a = ems.createModelElement(MMenu.class);
		a.setLabel("A");
		popup.getChildren().add(a);
		MMenu b = ems.createModelElement(MMenu.class);
		b.setLabel("B");
		a.getChildren().add(b);
		MMenu c = ems.createModelElement(MMenu.class);
		c.setLabel("C");
		b.getChildren().add(c);
		UndecidedExpression expression = new UndecidedExpression();
		c.getChildren().add(createItem("item", expression));

		contextRule.createAndRunWorkbench(window);
		Menu swtPopup = (Menu) application.getContext().get(IPresentationEngine.class).createGui(popup,
				part.getWidget(), part.getContext());
		getMenuManagerRenderer().getManager(c).add(new ContributionItem() {
			@Override
			public void fill(Menu parent, int index) {
				expression.loaded = true;
			}
		});

		swtPopup.notifyListeners(SWT.Show, new Event());
		contextRule.spinEventLoop();

		// the visibility of its items is not evaluated for the shown menu
		assertFalse(expression.loaded);
	}

	@Test
	public void testSubmenuThatBecomesEmptyIsHidden() {
		MPartStack stack = ems.createModelElement(MPartStack.class);
		window.getChildren().add(stack);
		MPart part = ems.createModelElement(MPart.class);
		part.setContributionURI("bundleclass://org.eclipse.e4.ui.tests/org.eclipse.e4.ui.tests.workbench.SampleView");
		stack.getChildren().add(part);
		MPopupMenu popup = ems.createModelElement(MPopupMenu.class);
		popup.setElementId("test.popup");
		part.getMenus().add(popup);
		MMenu subMenu = ems.createModelElement(MMenu.class);
		subMenu.setLabel("Sub");
		popup.getChildren().add(subMenu);
		UndecidedExpression expression = new UndecidedExpression();
		expression.loadedResult = EvaluationResult.TRUE;
		subMenu.setVisibleWhen(createCoreExpression(expression));

		contextRule.createAndRunWorkbench(window);
		Menu swtPopup = (Menu) application.getContext().get(IPresentationEngine.class).createGui(popup,
				part.getWidget(), part.getContext());
		getMenuManagerRenderer().getManager(subMenu).add(new ContributionItem() {
			@Override
			public void fill(Menu parent, int index) {
				expression.loaded = true;
			}

			@Override
			public boolean isVisible() {
				return !expression.loaded;
			}
		});

		swtPopup.notifyListeners(SWT.Show, new Event());

		assertTrue(expression.loaded);
		assertEquals(0, swtPopup.getItemCount());
	}

	@Test
	public void testUndecidedDeepestEvaluatedSubmenuIsFilled() {
		MPartStack stack = ems.createModelElement(MPartStack.class);
		window.getChildren().add(stack);
		MPart part = ems.createModelElement(MPart.class);
		part.setContributionURI("bundleclass://org.eclipse.e4.ui.tests/org.eclipse.e4.ui.tests.workbench.SampleView");
		stack.getChildren().add(part);
		MPopupMenu popup = ems.createModelElement(MPopupMenu.class);
		popup.setElementId("test.popup");
		part.getMenus().add(popup);
		MMenu a = ems.createModelElement(MMenu.class);
		a.setLabel("A");
		popup.getChildren().add(a);
		MMenu b = ems.createModelElement(MMenu.class);
		b.setLabel("B");
		a.getChildren().add(b);
		MMenu c = ems.createModelElement(MMenu.class);
		c.setLabel("C");
		b.getChildren().add(c);
		UndecidedExpression expression = new UndecidedExpression();
		c.setVisibleWhen(createCoreExpression(expression));

		contextRule.createAndRunWorkbench(window);
		Menu swtPopup = (Menu) application.getContext().get(IPresentationEngine.class).createGui(popup,
				part.getWidget(), part.getContext());
		getMenuManagerRenderer().getManager(c).add(new ContributionItem() {
			@Override
			public void fill(Menu parent, int index) {
				expression.loaded = true;
			}
		});

		swtPopup.notifyListeners(SWT.Show, new Event());

		assertTrue(expression.loaded);
		assertEquals(0, swtPopup.getItemCount());
	}

	@Test
	public void testSharedSubmenuWithUndecidedContributionIsFilled() {
		MPartStack stack = ems.createModelElement(MPartStack.class);
		window.getChildren().add(stack);
		MPart part = ems.createModelElement(MPart.class);
		part.setContributionURI("bundleclass://org.eclipse.e4.ui.tests/org.eclipse.e4.ui.tests.workbench.SampleView");
		stack.getChildren().add(part);
		MPopupMenu popup = ems.createModelElement(MPopupMenu.class);
		popup.setElementId("test.popup");
		part.getMenus().add(popup);
		UndecidedExpression expression = new UndecidedExpression();
		UndecidedExpression decided = new UndecidedExpression();
		decided.loaded = true;
		for (Expression visibleWhen : List.of(decided, expression)) {
			MMenuContribution contribution = ems.createModelElement(MMenuContribution.class);
			contribution.setParentId("test.popup");
			contribution.setVisibleWhen(createCoreExpression(visibleWhen));
			MMenu shared = ems.createModelElement(MMenu.class);
			shared.setElementId("test.shared");
			shared.setLabel("Shared");
			contribution.getChildren().add(shared);
			application.getMenuContributions().add(contribution);
		}

		contextRule.createAndRunWorkbench(window);
		Menu swtPopup = (Menu) application.getContext().get(IPresentationEngine.class).createGui(popup,
				part.getWidget(), part.getContext());
		getMenuManagerRenderer().getManager((MMenu) popup.getChildren().get(0)).add(new ContributionItem() {
			@Override
			public void fill(Menu parent, int index) {
				expression.loaded = true;
			}
		});

		swtPopup.notifyListeners(SWT.Show, new Event());

		assertTrue(expression.loaded);
		assertEquals(0, swtPopup.getItemCount());
	}

	@Test
	public void testSubmenuWithDecidedItemIsNotFilled() {
		MPartStack stack = ems.createModelElement(MPartStack.class);
		window.getChildren().add(stack);
		MPart part = ems.createModelElement(MPart.class);
		part.setContributionURI("bundleclass://org.eclipse.e4.ui.tests/org.eclipse.e4.ui.tests.workbench.SampleView");
		stack.getChildren().add(part);
		MPopupMenu popup = ems.createModelElement(MPopupMenu.class);
		popup.setElementId("test.popup");
		part.getMenus().add(popup);
		MMenu subMenu = ems.createModelElement(MMenu.class);
		subMenu.setLabel("Sub");
		popup.getChildren().add(subMenu);
		subMenu.getChildren().add(createItem("item", new RecordingExpression()));

		contextRule.createAndRunWorkbench(window);
		Menu swtPopup = (Menu) application.getContext().get(IPresentationEngine.class).createGui(popup,
				part.getWidget(), part.getContext());
		swtPopup.notifyListeners(SWT.Show, new Event());
		contextRule.spinEventLoop();

		assertEquals(0, getMenuManagerRenderer().getManager(subMenu).getMenu().getItemCount());
	}

	@Test
	public void testSubmenusOfClosedMenuAreEvaluatedWithoutPluginActivation() {
		MMenu fileMenu = ems.createModelElement(MMenu.class);
		fileMenu.setLabel("File");
		menu.getChildren().add(fileMenu);
		RecordingExpression fileItemExpression = new RecordingExpression();
		fileMenu.getChildren().add(createItem("item", fileItemExpression));
		MMenu subMenu = ems.createModelElement(MMenu.class);
		subMenu.setLabel("Sub");
		fileMenu.getChildren().add(subMenu);
		RecordingExpression subItemExpression = new RecordingExpression();
		subMenu.getChildren().add(createItem("subItem", subItemExpression));

		contextRule.createAndRunWorkbench(window);
		fileItemExpression.activations.clear();
		subItemExpression.activations.clear();
		MenuManagerRendererFilter.updateElementVisibility(fileMenu, getMenuManagerRenderer(),
				getMenuManagerRenderer().getManager(fileMenu), window.getContext(), 1, false, false);

		assertEquals(List.of(Boolean.TRUE), fileItemExpression.activations);
		assertEquals(List.of(Boolean.FALSE), subItemExpression.activations);
	}

	@Test
	public void testSubmenuOfShownMenuHidesItemOfUnloadedTester() {
		MMenu fileMenu = ems.createModelElement(MMenu.class);
		fileMenu.setLabel("File");
		menu.getChildren().add(fileMenu);
		MMenu subMenu = ems.createModelElement(MMenu.class);
		subMenu.setLabel("Sub");
		fileMenu.getChildren().add(subMenu);
		MMenuItem subItem = createItem("subItem", new UnloadedTesterExpression());
		subMenu.getChildren().add(subItem);

		contextRule.createAndRunWorkbench(window);
		MenuManagerRendererFilter.updateElementVisibility(fileMenu, getMenuManagerRenderer(),
				getMenuManagerRenderer().getManager(fileMenu), window.getContext(), 1, true);

		assertFalse(subItem.isVisible());
	}

	@Test
	public void testViewMenuIsEvaluatedWithPluginActivationOnlyWhenShown() {
		MPartStack stack = ems.createModelElement(MPartStack.class);
		window.getChildren().add(stack);
		MPart part = ems.createModelElement(MPart.class);
		part.setContributionURI("bundleclass://org.eclipse.e4.ui.tests/org.eclipse.e4.ui.tests.workbench.SampleView");
		stack.getChildren().add(part);
		MMenu viewMenu = ems.createModelElement(MMenu.class);
		viewMenu.setElementId("test.viewmenu");
		viewMenu.getTags().add(StackRenderer.TAG_VIEW_MENU);
		part.getMenus().add(viewMenu);
		RecordingExpression expression = new RecordingExpression();
		MMenuContribution contribution = ems.createModelElement(MMenuContribution.class);
		contribution.setParentId("test.viewmenu");
		contribution.getChildren().add(createItem("item", null));
		contribution.setVisibleWhen(createCoreExpression(expression));
		application.getMenuContributions().add(contribution);

		contextRule.createAndRunWorkbench(window);
		window.getContext().get(EPartService.class).activate(part);
		contextRule.spinEventLoop();
		assertFalse(expression.activations.isEmpty());
		assertFalse(expression.activations.contains(Boolean.TRUE));

		expression.activations.clear();
		Menu swtMenu = getMenuManagerRenderer().getManager(viewMenu).getMenu();
		swtMenu.notifyListeners(SWT.Show, new Event());
		assertTrue(expression.activations.contains(Boolean.TRUE));
	}

	/** Answers NOT_LOADED until its plug-in is loaded and false afterwards. */
	private static class UndecidedExpression extends Expression {
		boolean loaded;
		EvaluationResult loadedResult = EvaluationResult.FALSE;

		@Override
		public EvaluationResult evaluate(IEvaluationContext context) {
			return loaded ? loadedResult : EvaluationResult.NOT_LOADED;
		}
	}

	private static class RecordingExpression extends Expression {
		final List<Boolean> activations = new ArrayList<>();

		@Override
		public EvaluationResult evaluate(IEvaluationContext context) {
			activations.add(Boolean.valueOf(context.getAllowPluginActivation()));
			return EvaluationResult.TRUE;
		}
	}

	/** Like a property tester whose plug-in is not loaded yet and that answers false once loaded. */
	private static class UnloadedTesterExpression extends Expression {
		@Override
		public EvaluationResult evaluate(IEvaluationContext context) {
			return context.getAllowPluginActivation() ? EvaluationResult.FALSE : EvaluationResult.NOT_LOADED;
		}
	}

	private MMenuItem createItem(String label, Expression visibleWhen) {
		MMenuItem item = ems.createModelElement(MDirectMenuItem.class);
		item.setLabel(label);
		if (visibleWhen != null) {
			item.setVisibleWhen(createCoreExpression(visibleWhen));
		}
		return item;
	}

	private MCoreExpression createCoreExpression(Expression expression) {
		MCoreExpression coreExpression = ems.createModelElement(MCoreExpression.class);
		coreExpression.setCoreExpression(expression);
		return coreExpression;
	}

	private MenuManagerRenderer getMenuManagerRenderer() {
		Object renderer = menu.getRenderer();
		assertEquals(MenuManagerRenderer.class, renderer.getClass());
		return (MenuManagerRenderer) renderer;
	}

	private MenuManager getMenuManager() {
		return (getMenuManagerRenderer()).getManager(menu);
	}
}
