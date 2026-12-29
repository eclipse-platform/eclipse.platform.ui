/*******************************************************************************
 * Copyright (c) 2026 Lars Vogel and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *******************************************************************************/
package org.eclipse.ui.tests.keys;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.eclipse.core.commands.CommandManager;
import org.eclipse.core.commands.contexts.ContextManager;
import org.eclipse.e4.core.contexts.ContextInjectionFactory;
import org.eclipse.e4.core.contexts.EclipseContextFactory;
import org.eclipse.e4.core.contexts.IEclipseContext;
import org.eclipse.e4.core.di.annotations.Execute;
import org.eclipse.e4.ui.model.application.MApplication;
import org.eclipse.e4.ui.model.application.MApplicationFactory;
import org.eclipse.e4.ui.model.application.commands.MBindingContext;
import org.eclipse.e4.ui.model.application.commands.MBindingTable;
import org.eclipse.e4.ui.model.application.commands.MCommand;
import org.eclipse.e4.ui.model.application.commands.MCommandsFactory;
import org.eclipse.e4.ui.model.application.commands.MKeyBinding;
import org.eclipse.e4.ui.workbench.modeling.IModelProcessorContribution;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.internal.BindingToModelProcessor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.ServiceReference;

/**
 * Tests which key bindings {@link BindingToModelProcessor} removes from an
 * application model.
 */
public class BindingToModelProcessorTest {

	private static final String APPLICATION_URI = "platform:/plugin/my.rcp.application";

	private MApplication application;
	private MCommand command;
	private MBindingTable table;
	private IEclipseContext context;

	@BeforeEach
	public void createModel() {
		application = MApplicationFactory.INSTANCE.createApplication();
		application.setContributorURI(APPLICATION_URI);

		command = MCommandsFactory.INSTANCE.createCommand();
		command.setElementId("my.rcp.application.exit");
		application.getCommands().add(command);

		MBindingContext bindingContext = MCommandsFactory.INSTANCE.createBindingContext();
		bindingContext.setElementId("org.eclipse.ui.contexts.dialogAndWindow");
		application.getRootContext().add(bindingContext);

		table = MCommandsFactory.INSTANCE.createBindingTable();
		table.setBindingContext(bindingContext);
		application.getBindingTables().add(table);

		IEclipseContext workbenchContext = PlatformUI.getWorkbench().getService(IEclipseContext.class);
		context = EclipseContextFactory.create();
		context.set(MApplication.class, application);
		context.set(CommandManager.class, workbenchContext.get(CommandManager.class));
		context.set(ContextManager.class, workbenchContext.get(ContextManager.class));
	}

	@AfterEach
	public void disposeContext() {
		context.dispose();
	}

	@Test
	public void testKeepsBindingDeclaredByApplication() throws Exception {
		MKeyBinding binding = addBinding(APPLICATION_URI);

		runProcessor();

		assertTrue(table.getBindings().contains(binding));
	}

	@Test
	public void testRemovesBindingMissingInRegistry() throws Exception {
		MKeyBinding binding = addBinding(null);

		runProcessor();

		assertFalse(table.getBindings().contains(binding));
	}

	private MKeyBinding addBinding(String contributorURI) {
		MKeyBinding binding = MCommandsFactory.INSTANCE.createKeyBinding();
		binding.setCommand(command);
		binding.setKeySequence("M1+Q");
		binding.setContributorURI(contributorURI);
		table.getBindings().add(binding);
		return binding;
	}

	private void runProcessor() throws Exception {
		BundleContext bundleContext = FrameworkUtil.getBundle(getClass()).getBundleContext();
		for (ServiceReference<IModelProcessorContribution> reference : bundleContext
				.getServiceReferences(IModelProcessorContribution.class, null)) {
			IModelProcessorContribution processor = bundleContext.getService(reference);
			try {
				if (processor instanceof BindingToModelProcessor) {
					ContextInjectionFactory.invoke(processor, Execute.class, context);
					return;
				}
			} finally {
				bundleContext.ungetService(reference);
			}
		}
		throw new IllegalStateException("BindingToModelProcessor is not registered");
	}
}
