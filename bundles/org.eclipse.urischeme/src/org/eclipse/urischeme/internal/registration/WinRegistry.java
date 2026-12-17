/*******************************************************************************
 * Copyright (c) 2018, 2026 SAP SE and others.
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v10.html
 *
 * Contributors:
 *     SAP SE - initial version
 *     SAP SE - replace reflection API with JNA
 *     Aleksandar Kurtakov - replace JNA with the Foreign Function & Memory API
 *******************************************************************************/
package org.eclipse.urischeme.internal.registration;

import static java.lang.foreign.ValueLayout.ADDRESS;
import static java.lang.foreign.ValueLayout.JAVA_INT;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;
import java.nio.charset.StandardCharsets;

/**
 * Wraps Windows Registry to read and write values. Can only be used for Keys
 * below HKEY_CURRENT_USER.
 */
public class WinRegistry implements IWinRegistry {

	// HKEY_CURRENT_USER is ((HKEY)(ULONG_PTR)((LONG)0x80000001)), so it is sign-extended
	private static final MemorySegment HKEY_CURRENT_USER = MemorySegment.ofAddress(0xFFFF_FFFF_8000_0001L);

	private static final int ERROR_SUCCESS = 0;
	private static final int ERROR_FILE_NOT_FOUND = 2;
	private static final int ERROR_PATH_NOT_FOUND = 3;
	private static final int ERROR_MORE_DATA = 234;

	private static final int REG_OPTION_NON_VOLATILE = 0;
	private static final int KEY_SET_VALUE = 0x0002;
	private static final int REG_SZ = 1;

	// RegGetValueW flags: accept REG_SZ and REG_EXPAND_SZ, returning the latter unexpanded
	private static final int RRF_RT_REG_SZ = 0x00000002;
	private static final int RRF_RT_REG_EXPAND_SZ = 0x00000004;
	private static final int RRF_NOEXPAND = 0x10000000;

	@Override
	public void setValueForKey(String key, String attribute, String value) throws WinRegistryException {
		try (Arena arena = Arena.ofConfined()) {
			MemorySegment phkResult = arena.allocate(ADDRESS);
			int status = (int) Advapi32.RegCreateKeyExW.invokeExact(HKEY_CURRENT_USER, wide(arena, key), 0,
					MemorySegment.NULL, REG_OPTION_NON_VOLATILE, KEY_SET_VALUE, MemorySegment.NULL, phkResult,
					MemorySegment.NULL);
			if (status != ERROR_SUCCESS) {
				throw new WinRegistryException("Unable to create registry key. Key=" + key //$NON-NLS-1$
						+ ", error=" + status); //$NON-NLS-1$
			}
			MemorySegment hKey = phkResult.get(ADDRESS, 0);
			try {
				// the size in bytes includes the terminating null character
				MemorySegment data = wide(arena, value);
				status = (int) Advapi32.RegSetValueExW.invokeExact(hKey, wide(arena, attribute), 0, REG_SZ, data,
						(int) data.byteSize());
			} finally {
				closeKey(hKey);
			}
			if (status != ERROR_SUCCESS) {
				throw new WinRegistryException("Unable to set registry value. Key=" + key //$NON-NLS-1$
						+ ", name=" + attribute //$NON-NLS-1$
						+ ", value=" + value //$NON-NLS-1$
						+ ", error=" + status); //$NON-NLS-1$
			}
		} catch (WinRegistryException | RuntimeException | Error e) {
			throw e;
		} catch (Throwable e) {
			throw new WinRegistryException("Unable to set registry value. Key=" + key, e); //$NON-NLS-1$
		}
	}

	@Override
	public String getValueForKey(String key, String attribute) throws WinRegistryException {
		try (Arena arena = Arena.ofConfined()) {
			MemorySegment subKey = wide(arena, key);
			MemorySegment valueName = wide(arena, attribute);
			int flags = RRF_RT_REG_SZ | RRF_RT_REG_EXPAND_SZ | RRF_NOEXPAND;
			MemorySegment pcbData = arena.allocate(JAVA_INT);
			MemorySegment data = MemorySegment.NULL;
			while (true) {
				int status = (int) Advapi32.RegGetValueW.invokeExact(HKEY_CURRENT_USER, subKey, valueName, flags,
						MemorySegment.NULL, data, pcbData);
				if (status == ERROR_FILE_NOT_FOUND || status == ERROR_PATH_NOT_FOUND) {
					return null;
				}
				if (status == ERROR_SUCCESS && !MemorySegment.NULL.equals(data)) {
					// RegGetValueW null-terminates the string it returns
					return data.getString(0, StandardCharsets.UTF_16LE);
				}
				if (status != ERROR_SUCCESS && status != ERROR_MORE_DATA) {
					throw new WinRegistryException("Unable to read registry value. Key=" + key //$NON-NLS-1$
							+ ", name=" + attribute //$NON-NLS-1$
							+ ", error=" + status); //$NON-NLS-1$
				}
				// first call, or the value grew in between: allocate the size the registry
				// reported, zero-filled and never smaller than one terminating null character
				long size = Math.max(Integer.toUnsignedLong(pcbData.get(JAVA_INT, 0)), 2);
				data = arena.allocate(size, 2);
			}
		} catch (WinRegistryException | RuntimeException | Error e) {
			throw e;
		} catch (Throwable e) {
			throw new WinRegistryException("Unable to read registry value. Key=" + key, e); //$NON-NLS-1$
		}
	}

	@Override
	public void deleteKey(String key) throws WinRegistryException {
		int status;
		try (Arena arena = Arena.ofConfined()) {
			status = (int) Advapi32.RegDeleteKeyW.invokeExact(HKEY_CURRENT_USER, wide(arena, key));
		} catch (RuntimeException | Error e) {
			throw e;
		} catch (Throwable e) {
			throw new WinRegistryException("Unable to delete registry key. Key=" + key, e); //$NON-NLS-1$
		}
		if (status != ERROR_SUCCESS) {
			throw new WinRegistryException("Unable to delete registry key. Key=" + key //$NON-NLS-1$
					+ ", error=" + status); //$NON-NLS-1$
		}
	}

	private static int closeKey(MemorySegment hKey) throws Throwable {
		return (int) Advapi32.RegCloseKey.invokeExact(hKey);
	}

	/**
	 * Returns a null-terminated UTF-16 copy of the given string, or
	 * {@code NULL} for {@code null}, which names a key's default value.
	 */
	private static MemorySegment wide(Arena arena, String s) {
		return s == null ? MemorySegment.NULL : arena.allocateFrom(s, StandardCharsets.UTF_16LE);
	}

	/**
	 * The registry functions of advapi32.dll. They return their error code, so
	 * no {@code GetLastError} capture is needed. Loaded on first use, which only
	 * happens on Windows.
	 */
	private static final class Advapi32 {
		private static final SymbolLookup LIBRARY = SymbolLookup.libraryLookup("Advapi32", Arena.global()); //$NON-NLS-1$

		static final MethodHandle RegCreateKeyExW = downcall("RegCreateKeyExW", //$NON-NLS-1$
				FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS,
						ADDRESS, ADDRESS));
		static final MethodHandle RegSetValueExW = downcall("RegSetValueExW", //$NON-NLS-1$
				FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT));
		static final MethodHandle RegGetValueW = downcall("RegGetValueW", //$NON-NLS-1$
				FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, ADDRESS, JAVA_INT, ADDRESS, ADDRESS, ADDRESS));
		static final MethodHandle RegDeleteKeyW = downcall("RegDeleteKeyW", //$NON-NLS-1$
				FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS));
		static final MethodHandle RegCloseKey = downcall("RegCloseKey", //$NON-NLS-1$
				FunctionDescriptor.of(JAVA_INT, ADDRESS));

		private static MethodHandle downcall(String name, FunctionDescriptor descriptor) {
			return Linker.nativeLinker().downcallHandle(LIBRARY.findOrThrow(name), descriptor);
		}
	}
}
