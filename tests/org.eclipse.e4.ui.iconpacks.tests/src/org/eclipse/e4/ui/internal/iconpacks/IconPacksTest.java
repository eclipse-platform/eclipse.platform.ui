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
package org.eclipse.e4.ui.internal.iconpacks;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.Map;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.osgi.framework.Bundle;
import org.osgi.framework.Constants;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.ServiceReference;

/**
 * Tests the icon pack runtime with the icon packs contributed by this test
 * fragment.
 */
public class IconPacksTest {

	private static final String FIRST_PACK = "org.eclipse.e4.ui.iconpacks.tests.first";
	private static final String SECOND_PACK = "org.eclipse.e4.ui.iconpacks.tests.second";
	private static final String FORMATS_PACK = "org.eclipse.e4.ui.iconpacks.tests.formats";
	private static final String FILENAV_ICON = "icons/filenav_nav.svg";
	private static final String PINNED_ICON = "icons/pinned_ovr.svg";

	/** The fragment containing the test icons and icon packs. */
	private final Bundle bundle = Platform.getBundle("org.eclipse.e4.ui.iconpacks.tests");

	/** The host bundle, through which the classes of the fragment are loaded. */
	private final Bundle host = FrameworkUtil.getBundle(IconPacksTest.class);

	@AfterEach
	public void tearDown() throws Exception {
		InstanceScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).remove(IconPackPreferences.ENABLED_ICON_PACKS);
		DefaultScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).remove(IconPackPreferences.ENABLED_ICON_PACKS);
	}

	@Test
	public void testKeyOfPlatformPluginURL() throws Exception {
		URL url = URI.create("platform:/plugin/org.eclipse.ui/icons/full/etool16/copy_edit.svg").toURL();
		assertEquals("org.eclipse.ui/icons/full/etool16/copy_edit.svg", IconKeys.fromURL(url, id -> null));
	}

	@Test
	public void testKeyOfPlatformURLWithPathVariables() throws Exception {
		URL url = URI.create("platform:/plugin/org.eclipse.ui/$nl$/icons/full/etool16/copy_edit.svg").toURL();
		assertEquals("org.eclipse.ui/icons/full/etool16/copy_edit.svg", IconKeys.fromURL(url, id -> null));
		url = URI.create("platform:/fragment/org.example.fragment/$os$/$ws$/icons/a.svg").toURL();
		assertEquals("org.example.fragment/icons/a.svg", IconKeys.fromURL(url, id -> null));
	}

	@Test
	public void testKeyOfBundleEntryURL() {
		URL url = bundle.getEntry(FILENAV_ICON);
		assertEquals("bundleentry", url.getProtocol());
		assertEquals(key(FILENAV_ICON), IconKeys.fromURL(url, this::symbolicName));
	}

	@Test
	public void testKeyOfBundleResourceURL() {
		// resources of the fragment are found through the class loader of the host
		URL url = IconPacksTest.class.getResource("/" + FILENAV_ICON);
		assertEquals("bundleresource", url.getProtocol());
		assertEquals(host.getSymbolicName() + "/" + FILENAV_ICON, IconKeys.fromURL(url, this::symbolicName));
	}

	@Test
	public void testNoKeyOfNonBundleURLs() throws Exception {
		assertNull(IconKeys.fromURL(URI.create("file:/tmp/icon.svg").toURL(), this::symbolicName));
		assertNull(IconKeys.fromURL(URI.create("platform:/resource/project/icon.svg").toURL(), this::symbolicName));
		assertNull(IconKeys.fromURL(URI.create("bundleentry://99999.fwk1/icon.svg").toURL(), id -> null));
	}

	@Test
	public void testNormalizeKey() {
		assertEquals("org.eclipse.ui/icons/a.svg", IconKeys.normalizeKey(" org.eclipse.ui/icons/a.svg "));
		assertEquals("org.eclipse.ui/icons/a.svg", IconKeys.normalizeKey("/org.eclipse.ui//icons/a.svg"));
		assertEquals("org.eclipse.ui/icons/a.svg", IconKeys.normalizeKey("org.eclipse.ui/$nl$/icons/a.svg"));
		assertEquals("org.eclipse.ui/icons/a", IconKeys.normalizeKey("org.eclipse.ui/icons/a"));
		assertNull(IconKeys.normalizeKey("org.eclipse.ui"));
		assertNull(IconKeys.normalizeKey("org.eclipse.ui/"));
	}

	@Test
	public void testStemOfKey() {
		assertEquals("org.eclipse.ui/icons/a", IconKeys.stem("org.eclipse.ui/icons/a.svg"));
		assertEquals("org.eclipse.ui/icons/a", IconKeys.stem("org.eclipse.ui/icons/a.GIF"));
		assertEquals("org.eclipse.ui/icons/a", IconKeys.stem("org.eclipse.ui/icons/a.tiff"));
		assertEquals("org.eclipse.ui/icons/a", IconKeys.stem("org.eclipse.ui/icons/a"));
		assertEquals("org.eclipse.ui/icons/a@2x", IconKeys.stem("org.eclipse.ui/icons/a@2x.png"));
		assertEquals("org.eclipse.ui/icons/a.txt", IconKeys.stem("org.eclipse.ui/icons/a.txt"));
		assertEquals("org.eclipse.ui/icons.v2/a", IconKeys.stem("org.eclipse.ui/icons.v2/a.svg"));
		assertEquals("org.eclipse.ui/icons/.svg", IconKeys.stem("org.eclipse.ui/icons/.svg"));
	}

	@Test
	public void testKeyWithExtensionWinsWithinPack() {
		IconPackImageURLModifier modifier = modifier(FORMATS_PACK);

		assertReplacement("first", modifier.modifyURL(bundle.getEntry(FILENAV_ICON)));
		assertReplacement("formats", modifier.modifyURL(bundle.getEntry(PINNED_ICON)));
	}

	@Test
	public void testFirstPackWinsRegardlessOfExtension() {
		// the formats pack maps the pinned icon without extension, the second pack with
		assertReplacement("formats", modifier(FORMATS_PACK, SECOND_PACK).modifyURL(bundle.getEntry(PINNED_ICON)));
		assertReplacement("second", modifier(SECOND_PACK, FORMATS_PACK).modifyURL(bundle.getEntry(PINNED_ICON)));
	}

	@Test
	public void testContributedIconPacksAreRead() {
		IconPack second = iconPack(SECOND_PACK);
		assertEquals("Test Icon Pack Second", second.getName());
		assertEquals("Second test icon pack", second.getDescription());
		assertEquals(bundle.getSymbolicName(), second.getContributorName());
		assertNull(iconPack(FIRST_PACK).getDescription());
	}

	@Test
	public void testFirstIconPackWins() {
		IconPackImageURLModifier modifier = modifier(FIRST_PACK, SECOND_PACK);

		assertReplacement("first", modifier.modifyURL(bundle.getEntry(FILENAV_ICON)));
		// the first pack's replacement does not exist
		assertReplacement("second", modifier.modifyURL(bundle.getEntry(PINNED_ICON)));
	}

	@Test
	public void testOrderDefinesPrecedence() {
		IconPackImageURLModifier modifier = modifier(SECOND_PACK, FIRST_PACK);

		assertReplacement("second", modifier.modifyURL(bundle.getEntry(FILENAV_ICON)));
		assertReplacement("second", modifier.modifyURL(bundle.getEntry(PINNED_ICON)));
	}

	@Test
	public void testInvalidReplacementsAreIgnored() {
		Map<String, URL> replacements = iconPack(FIRST_PACK).loadReplacements();
		assertFalse(replacements.containsKey(key("icons/empty.svg")));
		assertFalse(replacements.containsKey(key("icons/folder.svg")));
	}

	@Test
	public void testMalformedMappingFileIsIgnored() {
		IconPack malformed = new IconPack("malformed", "Malformed", null, bundle, "data/iconpacks/malformed.properties");
		assertTrue(malformed.loadReplacements().isEmpty());
	}

	@Test
	public void testUnknownEnabledIconPackIsIgnored() {
		IconPackImageURLModifier modifier = modifier("unknown.pack", FIRST_PACK);

		assertReplacement("first", modifier.modifyURL(bundle.getEntry(FILENAV_ICON)));
	}

	@Test
	public void testEnabledIconPacksAreParsed() {
		InstanceScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS,
				" a, b ,a,,");
		assertEquals(List.of("a", "b"), preferences().getEnabledIconPackIds());
	}

	@Test
	public void testEnabledIconPacksDefaultToProductCustomization() {
		DefaultScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS, "a,b");
		assertEquals(List.of("a", "b"), preferences().getEnabledIconPackIds());

		InstanceScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS, "c");
		assertEquals(List.of("c"), preferences().getEnabledIconPackIds());
	}

	@Test
	public void testModifierIsRegisteredAsService() throws Exception {
		ServiceReference<?>[] references = host.getBundleContext().getAllServiceReferences(null,
				"(component.name=" + IconPackImageURLModifier.class.getName() + ")");
		assertNotNull(references);
		assertEquals(1, references.length);
		assertArrayEquals(new String[] { "org.eclipse.jface.internal.provisional.resource.IImageURLModifier" },
				(String[]) references[0].getProperty(Constants.OBJECTCLASS));
		try {
			assertInstanceOf(IconPackImageURLModifier.class, host.getBundleContext().getService(references[0]));
		} finally {
			host.getBundleContext().ungetService(references[0]);
		}
	}

	@Test
	public void testModifierReplacesIconsOfEnabledPacks() {
		IconPackImageURLModifier modifier = newModifier();
		// enabled after construction, as the constructor must not read them
		enable(FIRST_PACK, SECOND_PACK);

		assertReplacement("first", modifier.modifyURL(bundle.getEntry(FILENAV_ICON)));
		assertReplacement("second", modifier.modifyURL(bundle.getEntry(PINNED_ICON)));
		assertNull(modifier.modifyURL(IconPacksTest.class.getResource("/" + FILENAV_ICON)));
	}

	@Test
	public void testModifierWithoutEnabledPacksKeepsIcons() {
		assertNull(newModifier().modifyURL(bundle.getEntry(FILENAV_ICON)));
	}

	private IconPackImageURLModifier modifier(String... enabledPackIds) {
		enable(enabledPackIds);
		return newModifier();
	}

	private IconPackImageURLModifier newModifier() {
		return new IconPackImageURLModifier(host.getBundleContext(),
				new IconPackRegistry(Platform.getExtensionRegistry(), preferences()));
	}

	private static void enable(String... packIds) {
		InstanceScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS,
				String.join(",", packIds));
	}

	private IconPack iconPack(String id) {
		return new IconPackRegistry(Platform.getExtensionRegistry(), preferences()).getIconPacks().stream()
				.filter(iconPack -> iconPack.getId().equals(id)).findFirst().orElseThrow();
	}

	private static IconPackPreferences preferences() {
		return new IconPackPreferences(Platform.getPreferencesService(), InstanceScope.INSTANCE);
	}

	private String key(String path) {
		return bundle.getSymbolicName() + "/" + path;
	}

	private String symbolicName(long bundleId) {
		Bundle resolved = host.getBundleContext().getBundle(bundleId);
		return resolved == null ? null : resolved.getSymbolicName();
	}

	private static void assertReplacement(String pack, URL replacement) {
		assertNotNull(replacement);
		assertTrue(replacement.getPath().endsWith("/data/iconpacks/" + pack + "/replacement.svg"),
				replacement::toString);
	}
}
