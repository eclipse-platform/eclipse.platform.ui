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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.URL;
import java.util.List;
import java.util.Map;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.e4.ui.internal.iconpacks.IconPack.Appearance;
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
	private static final String LIGHT_PACK = "org.eclipse.e4.ui.iconpacks.tests.light";
	private static final String DARK_PACK = "org.eclipse.e4.ui.iconpacks.tests.dark";
	private static final String TEST_THEME = "org.eclipse.e4.ui.iconpacks.tests.theme";
	private static final String FILENAV_ICON = "icons/filenav_nav.svg";
	private static final String PINNED_ICON = "icons/pinned_ovr.svg";

	/** The fragment containing the test icons and icon packs. */
	private final Bundle bundle = Platform.getBundle("org.eclipse.e4.ui.iconpacks.tests");

	/** The host bundle, through which the classes of the fragment are loaded. */
	private final Bundle host = FrameworkUtil.getBundle(IconPacksTest.class);

	private final String originalThemeId = InstanceScope.INSTANCE.getNode(IconPackPreferences.THEME_QUALIFIER)
			.get(IconPackPreferences.THEME_ID, null);

	@AfterEach
	public void tearDown() throws Exception {
		InstanceScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).remove(IconPackPreferences.ENABLED_ICON_PACKS);
		DefaultScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).remove(IconPackPreferences.ENABLED_ICON_PACKS);
		ConfigurationScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).remove(IconPackPreferences.ENABLED_ICON_PACKS);
		IEclipsePreferences themeNode = InstanceScope.INSTANCE.getNode(IconPackPreferences.THEME_QUALIFIER);
		if (originalThemeId == null) {
			themeNode.remove(IconPackPreferences.THEME_ID);
		} else {
			themeNode.put(IconPackPreferences.THEME_ID, originalThemeId);
		}
		themeNode.remove(IconPackPreferences.THEME_IS_DARK_PREFIX + TEST_THEME);
		themeNode.remove(IconPackPreferences.THEME_IS_DARK_PREFIX + TEST_THEME + ".dark");
	}

	@Test
	public void testKeyOfPlatformPluginURL() throws Exception {
		URL url = URI.create("platform:/plugin/org.eclipse.ui/icons/full/etool16/copy_edit.svg").toURL();
		assertEquals(new IconKey("org.eclipse.ui", "icons/full/etool16/copy_edit.svg"),
				IconKey.fromURL(url, id -> null));
	}

	@Test
	public void testKeyOfPlatformURLWithPathVariables() throws Exception {
		URL url = URI.create("platform:/plugin/org.eclipse.ui/$nl$/icons/full/etool16/copy_edit.svg").toURL();
		assertEquals(new IconKey("org.eclipse.ui", "icons/full/etool16/copy_edit.svg"),
				IconKey.fromURL(url, id -> null));
		url = URI.create("platform:/fragment/org.example.fragment/$os$/$ws$/icons/a.svg").toURL();
		assertEquals(new IconKey("org.example.fragment", "icons/a.svg"), IconKey.fromURL(url, id -> null));
	}

	@Test
	public void testKeyOfBundleEntryURL() {
		URL url = bundle.getEntry(FILENAV_ICON);
		assertEquals("bundleentry", url.getProtocol());
		assertEquals(key(FILENAV_ICON), IconKey.fromURL(url, this::symbolicName));
	}

	@Test
	public void testKeyOfBundleResourceURL() {
		// resources of the fragment are found through the class loader of the host
		URL url = IconPacksTest.class.getResource("/" + FILENAV_ICON);
		assertEquals("bundleresource", url.getProtocol());
		assertEquals(new IconKey(host.getSymbolicName(), FILENAV_ICON), IconKey.fromURL(url, this::symbolicName));
	}

	@Test
	public void testNoKeyOfNonBundleURLs() throws Exception {
		assertNull(IconKey.fromURL(URI.create("file:/tmp/icon.svg").toURL(), this::symbolicName));
		assertNull(IconKey.fromURL(URI.create("platform:/resource/project/icon.svg").toURL(), this::symbolicName));
		assertNull(IconKey.fromURL(URI.create("bundleentry://99999.fwk1/icon.svg").toURL(), id -> null));
	}

	@Test
	public void testParseKey() {
		IconKey key = new IconKey("org.eclipse.ui", "icons/a.svg");
		assertEquals(key, IconKey.parse(" org.eclipse.ui/icons/a.svg "));
		assertEquals(key, IconKey.parse("/org.eclipse.ui//icons/a.svg"));
		assertEquals(key, IconKey.parse("org.eclipse.ui/$nl$/icons/a.svg"));
		assertEquals("org.eclipse.ui/icons/a.svg", key.toString());
		assertEquals(new IconKey("org.eclipse.ui", "icons/a"), IconKey.parse("org.eclipse.ui/icons/a"));
		assertNull(IconKey.parse("org.eclipse.ui"));
		assertNull(IconKey.parse("org.eclipse.ui/"));
	}

	@Test
	public void testInvalidKeyIsRejected() {
		assertThrows(IllegalArgumentException.class, () -> new IconKey("", "icons/a.svg"));
		assertThrows(IllegalArgumentException.class, () -> new IconKey("org.eclipse.ui/icons", "a.svg"));
		assertThrows(IllegalArgumentException.class, () -> new IconKey("org.eclipse.ui", ""));
		assertThrows(IllegalArgumentException.class, () -> new IconKey("org.eclipse.ui", "/icons/a.svg"));
	}

	@Test
	public void testKeyWithoutExtension() {
		assertEquals("icons/a", pathWithoutExtension("icons/a.svg"));
		assertEquals("icons/a", pathWithoutExtension("icons/a.GIF"));
		assertEquals("icons/a", pathWithoutExtension("icons/a.tiff"));
		assertEquals("icons/a", pathWithoutExtension("icons/a"));
		assertEquals("icons/a@2x", pathWithoutExtension("icons/a@2x.png"));
		assertEquals("icons/a.txt", pathWithoutExtension("icons/a.txt"));
		assertEquals("icons.v2/a", pathWithoutExtension("icons.v2/a.svg"));
		assertEquals("icons/.svg", pathWithoutExtension("icons/.svg"));
		assertEquals("a", pathWithoutExtension("a.svg"));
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
	public void testAppearanceIsRead() {
		assertEquals(Appearance.LIGHT, iconPack(LIGHT_PACK).getAppearance());
		assertEquals(Appearance.DARK, iconPack(DARK_PACK).getAppearance());
		assertNull(iconPack(FIRST_PACK).getAppearance());
	}

	@Test
	public void testIconPackWithInvalidAppearanceIsIgnored() {
		assertTrue(new IconPackRegistry(Platform.getExtensionRegistry(), preferences()).getIconPacks().stream()
				.noneMatch(iconPack -> iconPack.getId().endsWith(".invalidappearance")));
	}

	@Test
	public void testDarkVariantAppliesWithDarkTheme() {
		setTheme(TEST_THEME, true);
		assertReplacement("first", modifier(LIGHT_PACK, DARK_PACK).modifyURL(bundle.getEntry(FILENAV_ICON)));
	}

	@Test
	public void testLightVariantAppliesWithLightTheme() {
		setTheme(TEST_THEME, false);
		assertReplacement("second", modifier(DARK_PACK, LIGHT_PACK).modifyURL(bundle.getEntry(FILENAV_ICON)));
	}

	@Test
	public void testPackWithoutAppearanceAppliesWithEveryTheme() {
		setTheme(TEST_THEME, true);
		assertReplacement("second", modifier(SECOND_PACK).modifyURL(bundle.getEntry(FILENAV_ICON)));
		setTheme(TEST_THEME, false);
		assertReplacement("second", modifier(SECOND_PACK).modifyURL(bundle.getEntry(FILENAV_ICON)));
	}

	@Test
	public void testThemeAppearance() {
		setTheme(TEST_THEME, true);
		assertEquals(Appearance.DARK, preferences().getThemeAppearance());
		setTheme(TEST_THEME, false);
		assertEquals(Appearance.LIGHT, preferences().getThemeAppearance());
		// preferences without recorded appearance fall back to the theme id
		InstanceScope.INSTANCE.getNode(IconPackPreferences.THEME_QUALIFIER).put(IconPackPreferences.THEME_ID,
				TEST_THEME + ".dark");
		assertEquals(Appearance.DARK, preferences().getThemeAppearance());
	}

	@Test
	public void testInvalidReplacementsAreIgnored() {
		Map<IconKey, URL> replacements = iconPack(FIRST_PACK).loadReplacements();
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
	public void testManagerStoresEnabledIconPacks() throws Exception {
		manager().setEnabledIconPacks(List.of(iconPack(SECOND_PACK), iconPack(FIRST_PACK)));
		assertEquals(List.of(SECOND_PACK, FIRST_PACK), preferences().getEnabledIconPackIds());
	}

	@Test
	public void testManagerReturnsInstalledEnabledIconPacksInOrder() {
		enable(SECOND_PACK, "unknown.pack", FIRST_PACK);
		assertEquals(List.of(iconPack(SECOND_PACK), iconPack(FIRST_PACK)), manager().getEnabledIconPacks());
	}

	@Test
	public void testManagerReturnsInstalledDefaultIconPacks() {
		DefaultScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS,
				"unknown.pack," + FIRST_PACK);
		enable(SECOND_PACK);
		assertEquals(List.of(iconPack(FIRST_PACK)), manager().getDefaultEnabledIconPacks());
	}

	@Test
	public void testManagerIsRegisteredAsService() {
		assertNotNull(host.getBundleContext().getServiceReference(IconPackManager.class));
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
		assertEquals(List.of("a", "b"), preferences().getDefaultEnabledIconPackIds());
	}

	@Test
	public void testStoringNoIconPacksOverridesProductCustomization() throws Exception {
		DefaultScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS, "a,b");
		preferences().setEnabledIconPackIds(List.of());
		assertEquals(List.of(), preferences().getEnabledIconPackIds());
	}

	@Test
	public void testStoringProductCustomizationRemovesInstanceValue() throws Exception {
		DefaultScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS, "a,b");
		preferences().setEnabledIconPackIds(List.of("b", "a"));
		preferences().setEnabledIconPackIds(List.of("a", "b"));
		assertNull(InstanceScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).get(IconPackPreferences.ENABLED_ICON_PACKS, null));
	}

	@Test
	public void testStoringProductCustomizationKeepsInstanceValueOverConfiguration() throws Exception {
		DefaultScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS, "a,b");
		ConfigurationScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS, "a");
		preferences().setEnabledIconPackIds(List.of("a", "b"));
		assertEquals(List.of("a", "b"), preferences().getEnabledIconPackIds());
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

	private static void setTheme(String themeId, boolean dark) {
		IEclipsePreferences themeNode = InstanceScope.INSTANCE.getNode(IconPackPreferences.THEME_QUALIFIER);
		themeNode.put(IconPackPreferences.THEME_ID, themeId);
		themeNode.putBoolean(IconPackPreferences.THEME_IS_DARK_PREFIX + themeId, dark);
	}

	private static void enable(String... packIds) {
		InstanceScope.INSTANCE.getNode(IconPackPreferences.QUALIFIER).put(IconPackPreferences.ENABLED_ICON_PACKS,
				String.join(",", packIds));
	}

	private IconPack iconPack(String id) {
		return new IconPackRegistry(Platform.getExtensionRegistry(), preferences()).getIconPacks().stream()
				.filter(iconPack -> iconPack.getId().equals(id)).findFirst().orElseThrow();
	}

	private static IconPackManager manager() {
		return new IconPackManager(new IconPackRegistry(Platform.getExtensionRegistry(), preferences()), preferences());
	}

	private static IconPackPreferences preferences() {
		return new IconPackPreferences(Platform.getPreferencesService(), InstanceScope.INSTANCE);
	}

	private IconKey key(String path) {
		return new IconKey(bundle.getSymbolicName(), path);
	}

	private static String pathWithoutExtension(String path) {
		return new IconKey("org.eclipse.ui", path).withoutExtension().path();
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
