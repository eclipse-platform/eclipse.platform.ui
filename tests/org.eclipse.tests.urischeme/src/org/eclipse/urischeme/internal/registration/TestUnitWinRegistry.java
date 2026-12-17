package org.eclipse.urischeme.internal.registration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.UUID;

import org.eclipse.core.runtime.Platform;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class TestUnitWinRegistry {

	private WinRegistry winRegistry;
	private String randomKeyMain;
	private String key;

	@BeforeEach
	public void setUp() {
		Assumptions.assumeTrue(Platform.OS_WIN32.equals(Platform.getOS()), "Requires Windows OS");

		winRegistry = new WinRegistry();
		randomKeyMain = UUID.randomUUID().toString();
		key = randomKeyMain + "\\" + UUID.randomUUID().toString();
	}

	@AfterEach
	public void tearDown() {
		if (winRegistry == null) {
			return;
		}
		// the tests delete the keys themselves, this only cleans up after a failure
		try {
			winRegistry.deleteKey(key);
		} catch (WinRegistryException e) {
			// already deleted
		}
		try {
			winRegistry.deleteKey(randomKeyMain);
		} catch (WinRegistryException e) {
			// already deleted
		}
	}

	@Test
	public void testWinRegistry() throws Exception {
		winRegistry.setValueForKey(key, "dummykey", "dummyval");

		String actualVal = winRegistry.getValueForKey(key, "dummykey");

		assertEquals("dummyval", actualVal);

		winRegistry.deleteKey(key);
		winRegistry.deleteKey(randomKeyMain);

		actualVal = winRegistry.getValueForKey(key, "dummykey");

		assertNull(actualVal);
	}

	@Test
	public void testDefaultValue() throws Exception {
		// RegistryWriter writes the key's default value with a null name
		winRegistry.setValueForKey(key, null, "URL:test");
		winRegistry.setValueForKey(key, "named", "other");

		assertEquals("URL:test", winRegistry.getValueForKey(key, null));
		assertEquals("other", winRegistry.getValueForKey(key, "named"));
	}

	@Test
	public void testEmptyValue() throws Exception {
		// RegistryWriter marks a scheme with an empty "URL Protocol" value
		winRegistry.setValueForKey(key, "URL Protocol", "");

		assertEquals("", winRegistry.getValueForKey(key, "URL Protocol"));
	}

	@Test
	public void testNonAsciiValue() throws Exception {
		String value = "\"C:\\Programme\\Éclipse ü 日本語\\eclipse.exe\" \"%1\"";
		winRegistry.setValueForKey(key, "Exécutable", value);

		assertEquals(value, winRegistry.getValueForKey(key, "Exécutable"));
	}

	@Test
	public void testLongValue() throws Exception {
		String value = "x".repeat(5000) + "END";
		winRegistry.setValueForKey(key, "long", value);

		assertEquals(value, winRegistry.getValueForKey(key, "long"));
	}

	@Test
	public void testOverwriteValue() throws Exception {
		winRegistry.setValueForKey(key, "dummykey", "first");
		winRegistry.setValueForKey(key, "dummykey", "second");

		assertEquals("second", winRegistry.getValueForKey(key, "dummykey"));
	}

	@Test
	public void testMissingValue() throws Exception {
		winRegistry.setValueForKey(key, "dummykey", "dummyval");

		assertNull(winRegistry.getValueForKey(key, "missing"));
		assertNull(winRegistry.getValueForKey(key, null));
		assertNull(winRegistry.getValueForKey(randomKeyMain + "\\missing", "dummykey"));
	}
}
