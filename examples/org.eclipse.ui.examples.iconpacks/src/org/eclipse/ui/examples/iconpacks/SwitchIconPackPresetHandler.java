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
package org.eclipse.ui.examples.iconpacks;

import java.util.Map;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.commands.ExecutionException;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.IElementUpdater;
import org.eclipse.ui.menus.UIElement;
import org.osgi.service.prefs.BackingStoreException;

/**
 * Applies a preset of example icon packs and restarts the workbench, as icon
 * packs take effect at startup. Without a preset parameter, it switches to the
 * preset following the current one.
 */
public class SwitchIconPackPresetHandler extends AbstractHandler implements IElementUpdater {

	static final String PRESET_PARAMETER = "org.eclipse.ui.examples.iconpacks.preset"; //$NON-NLS-1$

	@Override
	public Object execute(ExecutionEvent event) throws ExecutionException {
		IconPackPreset current = IconPackPreset.getCurrent();
		String presetId = event.getParameter(PRESET_PARAMETER);
		IconPackPreset preset;
		if (presetId == null) {
			preset = current == null ? IconPackPreset.values()[0] : current.next();
		} else {
			preset = IconPackPreset.fromId(presetId);
			if (preset == null) {
				throw new ExecutionException("Unknown icon pack preset: " + presetId); //$NON-NLS-1$
			}
		}
		if (preset == current) {
			return null;
		}
		try {
			preset.store();
		} catch (BackingStoreException e) {
			throw new ExecutionException("Cannot store the enabled icon packs", e); //$NON-NLS-1$
		}
		PlatformUI.getWorkbench().restart();
		return null;
	}

	@Override
	public void updateElement(UIElement element, @SuppressWarnings("rawtypes") Map parameters) {
		Object presetId = parameters.get(PRESET_PARAMETER);
		if (presetId != null) {
			element.setChecked(IconPackPreset.fromId(presetId.toString()) == IconPackPreset.getCurrent());
		}
	}
}
