/*******************************************************************************
 * Copyright (c) 2005, 2012 IBM Corporation and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Anton Leherbauer - initial API and implementation
 *******************************************************************************/

package org.eclipse.text.tests;



import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.osgi.framework.FrameworkUtil;

import org.eclipse.core.runtime.Assert;
import org.eclipse.core.runtime.FileLocator;

import org.eclipse.jface.text.CopyOnWriteTextStore;
import org.eclipse.jface.text.GapTextStore;
import org.eclipse.jface.text.ITextStore;

/**
 * Test suite for the CopyOnWriteTextStore.
 *
 * @since 3.2
 */
public class CopyOnWriteTextStoreTest {

	private static class COWTextStore extends CopyOnWriteTextStore {
		COWTextStore() {
			super(new GapTextStore());
		}
		ITextStore getStore() {
			return fTextStore;
		}
		String get() {
			return get(0, getLength());
		}
	}

	private static final String INITIAL_CONTENT= "xxxxx";

	private COWTextStore fText;

	@BeforeEach
	public void setUp() {

		fText= new COWTextStore();
		fText.set(INITIAL_CONTENT);
	}

	@AfterEach
	public void tearDown () {
		fText= null;
	}

	@Test
	public void testInitialContent() {

		assertEquals(INITIAL_CONTENT, fText.get());
		// check that underlying text store is not modifiable
		boolean failed= false;
		try {
			fText.getStore().replace(0,0,null);
		} catch (UnsupportedOperationException uoe) {
			failed= true;
		}
		assertTrue(failed);

	}

	@Test
	public void testFirstModification() {

		checkReplace(1, 1, "y");
		assertEquals(GapTextStore.class, fText.getStore().getClass());

	}

	@Test
	public void testSet() {

		fText.replace(1, 1, "y");
		fText.set(INITIAL_CONTENT);
		assertEquals(INITIAL_CONTENT, fText.get());
		// check that underlying text store is not modifiable
		boolean failed= false;
		try {
			fText.getStore().replace(0,0,null);
		} catch (UnsupportedOperationException uoe) {
			failed= true;
		}
		assertTrue(failed);
	}

	@Test
	public void testInsert1() {

		for (int i= 1; i < 5; i++) {
			checkReplace(2 * i - 1, 0, "y");
		}

	}

	@Test
	public void testInsert2() {

		for (int i= 1; i < 5; i++) {
			checkReplace(2 * (i - 1), 0, "y");
		}

	}

	@Test
	public void testDelete1() {

		for (int i= 1; i < 5; i++) {
			checkReplace(0, 1, "");
		}

	}

	@Test
	public void testDelete2() {

		for (int i= 1; i < 5; i++) {
			checkReplace(fText.getLength()-1, 1, "");
		}

	}

	@Test
	public void testAppend() {

		for (int i= 1; i < 5; i++) {
			checkReplace(fText.getLength(), 0, "y");
		}

	}

	private void checkReplace(int offset, int length, String text) {

		StringBuilder buf= new StringBuilder(fText.get());
		buf.replace(offset, offset + length, text);
		fText.replace(offset, length, text);
		assertEquals(buf.toString(), fText.get());

	}


	@Test
	public void testWithoutOSGi() throws Exception {
		List<URL> classpath= new ArrayList<>();
		addClassLocation(classpath, CopyOnWriteTextStore.class);
		addClassLocation(classpath, Assert.class);
		try (URLClassLoader loader= new URLClassLoader(classpath.toArray(URL[]::new), ClassLoader.getPlatformClassLoader())) {
			assertThrows(ClassNotFoundException.class, () -> loader.loadClass("org.osgi.framework.BundleActivator"));
			Class<?> textStore= loader.loadClass(ITextStore.class.getName());
			Object gap= loader.loadClass(GapTextStore.class.getName()).getConstructor().newInstance();
			Object copy= loader.loadClass(CopyOnWriteTextStore.class.getName()).getConstructor(textStore).newInstance(gap);
			textStore.getMethod("set", String.class).invoke(copy, "abc");
			textStore.getMethod("replace", int.class, int.class, String.class).invoke(copy, 1, 1, "B");
			assertEquals("aBc", textStore.getMethod("get", int.class, int.class).invoke(copy, 0, 3));
			textStore.getMethod("set", String.class).invoke(copy, "xyz");
			assertEquals("xyz", textStore.getMethod("get", int.class, int.class).invoke(copy, 0, 3));
		}
	}

	private static void addClassLocation(List<URL> classpath, Class<?> type) throws Exception {
		var bundle= FrameworkUtil.getBundle(type);
		if (bundle == null) {
			classpath.add(type.getProtectionDomain().getCodeSource().getLocation());
			return;
		}
		File location= FileLocator.getBundleFileLocation(bundle).orElseThrow();
		if (location.isDirectory()) {
			for (String output : List.of("bin", "target/classes")) {
				File classes= new File(location, output);
				if (classes.isDirectory()) {
					classpath.add(classes.toURI().toURL());
				}
			}
		}
		classpath.add(location.toURI().toURL());
	}
}
