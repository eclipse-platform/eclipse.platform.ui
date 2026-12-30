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
package org.eclipse.ui.tests.navigator.resources;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;

import org.eclipse.core.resources.IProject;
import org.eclipse.core.resources.IResource;
import org.eclipse.core.resources.ResourcesPlugin;
import org.eclipse.core.runtime.CoreException;
import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.ILogListener;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.ui.internal.navigator.resources.workbench.ResourceExtensionContentProvider;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class ResourceExtensionContentProviderTest {

	private final List<IStatus> logged = new CopyOnWriteArrayList<>();
	private final ILogListener logListener = (status, _) -> logged.add(status);
	private final ILog log = ILog.of(ResourceExtensionContentProvider.class);
	private final ResourceExtensionContentProvider provider = new ResourceExtensionContentProvider();
	private IProject project;

	@BeforeEach
	public void setUp() throws CoreException {
		project = ResourcesPlugin.getWorkspace().getRoot().getProject("ResourceExtensionContentProviderTest");
		project.create(null);
		project.open(null);
		log.addLogListener(logListener);
	}

	@AfterEach
	public void tearDown() throws CoreException {
		log.removeLogListener(logListener);
		project.delete(true, true, null);
	}

	@Test
	public void projectDeletedAfterAccessibilityCheckIsNotLogged() throws CoreException {
		project.delete(true, true, null);
		assertFalse(provider.hasChildren(staleAccessible(project::members)));
		assertEquals(List.of(), logged);
	}

	@Test
	public void projectClosedAfterAccessibilityCheckIsNotLogged() throws CoreException {
		project.close(null);
		assertFalse(provider.hasChildren(staleAccessible(project::members)));
		assertEquals(List.of(), logged);
	}

	@Test
	public void otherFailuresAreLogged() {
		CoreException failure = new CoreException(Status.error("failure"));
		assertFalse(provider.hasChildren(staleAccessible(() -> {
			throw failure;
		})));
		assertEquals(1, logged.size());
		assertEquals(failure, logged.get(0).getException());
	}

	/** Returns a project that still reports to be accessible when its members are read. */
	private IProject staleAccessible(Callable<IResource[]> members) {
		return (IProject) Proxy.newProxyInstance(IProject.class.getClassLoader(), new Class<?>[] { IProject.class },
				(_, method, args) -> {
					if (method.getName().equals("isAccessible")) {
						return true;
					}
					if (method.getName().equals("members")) {
						return members.call();
					}
					try {
						return method.invoke(project, args);
					} catch (InvocationTargetException e) {
						throw e.getCause();
					}
				});
	}
}
