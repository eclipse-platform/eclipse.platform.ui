/*******************************************************************************
 * Copyright (c) 2026 Contributors to the Eclipse Foundation.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 *******************************************************************************/
package org.eclipse.text.internal;

import java.util.function.Consumer;

/**
 * Connects text-store tracing to the bundle activator without requiring OSGi
 * when the text stores are used outside Eclipse.
 */
public final class TextStoreTracing {

	private static volatile Consumer<String> trace;

	private TextStoreTracing() {
	}

	public static boolean isEnabled() {
		return trace != null;
	}

	public static void trace(String message) {
		Consumer<String> logger = trace;
		if (logger != null) {
			logger.accept(message);
		}
	}

	static void setTrace(Consumer<String> logger) {
		trace = logger;
	}
}
