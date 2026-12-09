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
package org.eclipse.ui.internal.dialogs;

import static org.eclipse.swt.events.SelectionListener.widgetSelectedAdapter;

import java.util.Comparator;
import java.util.List;

import org.eclipse.e4.ui.internal.iconpacks.IconPack;
import org.eclipse.e4.ui.internal.iconpacks.IconPackManager;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.fieldassist.ControlDecoration;
import org.eclipse.jface.fieldassist.FieldDecorationRegistry;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.jface.layout.GridLayoutFactory;
import org.eclipse.jface.layout.PixelConverter;
import org.eclipse.jface.viewers.CheckboxTableViewer;
import org.eclipse.jface.viewers.ColumnLabelProvider;
import org.eclipse.jface.viewers.ColumnViewerToolTipSupport;
import org.eclipse.jface.viewers.ICheckStateProvider;
import org.eclipse.jface.viewers.IStructuredContentProvider;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Table;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.internal.WorkbenchMessages;
import org.eclipse.ui.internal.WorkbenchPlugin;
import org.osgi.service.prefs.BackingStoreException;

/**
 * Area to enable installed icon packs and to define their order of precedence.
 * Changes take effect after a restart.
 */
class IconPacksSelectionArea {

	private static final int VISIBLE_ROWS = 4;

	private IconPackManager iconPackManager;
	private List<IconPack> availableIconPacks;
	private List<IconPack> savedEnabledIconPacks;
	private PrecedenceSelection<IconPack> selection;

	private CheckboxTableViewer viewer;
	private ControlDecoration changeDecoration;
	private Button upButton;
	private Button downButton;

	/**
	 * Creates the area as rows spanning both columns of the given two-column
	 * composite, starting with an empty row. Nothing is created if no icon packs
	 * are installed.
	 *
	 * @param parent the composite with a two-column grid layout
	 * @return whether the area was created
	 */
	boolean createContents(Composite parent) {
		iconPackManager = PlatformUI.getWorkbench().getService(IconPackManager.class);
		if (iconPackManager == null) {
			return false;
		}
		availableIconPacks = iconPackManager.getIconPacks();
		if (availableIconPacks.isEmpty()) {
			return false;
		}
		createLabel(parent, ""); //$NON-NLS-1$

		Composite composite = new Composite(parent, SWT.NONE);
		GridLayoutFactory.fillDefaults().numColumns(2).applyTo(composite);
		GridDataFactory.fillDefaults().grab(true, false).span(2, 1).applyTo(composite);
		createLabel(composite, WorkbenchMessages.IconPacksPreference_label);

		viewer = CheckboxTableViewer.newCheckList(composite, SWT.BORDER | SWT.SINGLE | SWT.FULL_SELECTION);
		viewer.setContentProvider((IStructuredContentProvider) input -> selection.getItems().toArray());
		viewer.setCheckStateProvider(new ICheckStateProvider() {
			@Override
			public boolean isChecked(Object element) {
				return selection.isEnabled((IconPack) element);
			}

			@Override
			public boolean isGrayed(Object element) {
				return false;
			}
		});
		viewer.setLabelProvider(new ColumnLabelProvider() {
			@Override
			public String getText(Object element) {
				return ((IconPack) element).getName();
			}

			@Override
			public String getToolTipText(Object element) {
				IconPack iconPack = (IconPack) element;
				String providedBy = NLS.bind(WorkbenchMessages.IconPacksPreference_providedBy,
						iconPack.getContributorName());
				String description = iconPack.getDescription();
				return description == null || description.isBlank() ? providedBy : description + '\n' + providedBy;
			}
		});
		ColumnViewerToolTipSupport.enableFor(viewer);
		viewer.addSelectionChangedListener(e -> updateButtons());
		viewer.addCheckStateListener(e -> {
			selection.setEnabled((IconPack) e.getElement(), e.getChecked());
			update();
		});
		Table table = viewer.getTable();
		// the host may apply the dialog font only after the sizes below are computed
		Dialog.applyDialogFont(table);
		int height = table.getItemHeight() * VISIBLE_ROWS;
		// leave room for the decoration
		int indent = FieldDecorationRegistry.getDefault().getMaximumDecorationWidth();
		GridDataFactory.fillDefaults().grab(true, false).hint(SWT.DEFAULT, height).indent(indent, 0).applyTo(table);
		changeDecoration = new ControlDecoration(table, SWT.TOP | SWT.LEFT);
		changeDecoration.setDescriptionText(WorkbenchMessages.IconPacksPreference_restartMessage);
		changeDecoration.setImage(FieldDecorationRegistry.getDefault()
				.getFieldDecoration(FieldDecorationRegistry.DEC_WARNING).getImage());
		changeDecoration.hide();

		Composite buttons = new Composite(composite, SWT.NONE);
		GridLayoutFactory.fillDefaults().applyTo(buttons);
		GridDataFactory.fillDefaults().align(SWT.FILL, SWT.BEGINNING).applyTo(buttons);
		upButton = createButton(buttons, WorkbenchMessages.IconPacksPreference_upButton, -1);
		downButton = createButton(buttons, WorkbenchMessages.IconPacksPreference_downButton, 1);

		savedEnabledIconPacks = iconPackManager.getEnabledIconPacks();
		setSelection(savedEnabledIconPacks);
		return true;
	}

	private static void createLabel(Composite parent, String text) {
		Label label = new Label(parent, SWT.NONE);
		label.setText(text);
		GridDataFactory.swtDefaults().span(2, 1).applyTo(label);
	}

	private Button createButton(Composite parent, String text, int offset) {
		Button button = new Button(parent, SWT.PUSH);
		button.setText(text);
		Dialog.applyDialogFont(button);
		int widthHint = new PixelConverter(button).convertHorizontalDLUsToPixels(IDialogConstants.BUTTON_WIDTH);
		int minWidth = button.computeSize(SWT.DEFAULT, SWT.DEFAULT, true).x;
		GridDataFactory.fillDefaults().hint(Math.max(widthHint, minWidth), SWT.DEFAULT).applyTo(button);
		button.addSelectionListener(widgetSelectedAdapter(e -> {
			selection.move(getSelectedIconPack(), offset);
			update();
		}));
		return button;
	}

	private void setSelection(List<IconPack> enabledIconPacks) {
		selection = new PrecedenceSelection<>(availableIconPacks, enabledIconPacks,
				Comparator.comparing(IconPack::getName, String.CASE_INSENSITIVE_ORDER));
		viewer.setInput(selection);
		update();
	}

	private void update() {
		viewer.refresh();
		updateButtons();
		if (isChanged()) {
			changeDecoration.show();
		} else {
			changeDecoration.hide();
		}
	}

	private void updateButtons() {
		IconPack selected = getSelectedIconPack();
		upButton.setEnabled(selection.canMove(selected, -1));
		downButton.setEnabled(selection.canMove(selected, 1));
	}

	private IconPack getSelectedIconPack() {
		return (IconPack) viewer.getStructuredSelection().getFirstElement();
	}

	private boolean isChanged() {
		return selection != null && !selection.getEnabled().equals(savedEnabledIconPacks);
	}

	/**
	 * Restores the icon packs enabled by default for the product.
	 */
	void performDefaults() {
		if (viewer != null) {
			setSelection(iconPackManager.getDefaultEnabledIconPacks());
		}
	}

	/**
	 * Stores the enabled icon packs.
	 *
	 * @return whether the enabled icon packs changed, so that a restart is required
	 */
	boolean performOk() {
		if (!isChanged()) {
			return false;
		}
		try {
			iconPackManager.setEnabledIconPacks(selection.getEnabled());
		} catch (BackingStoreException e) {
			WorkbenchPlugin.log("Failed to store the enabled icon packs", e); //$NON-NLS-1$
			return false;
		}
		savedEnabledIconPacks = selection.getEnabled();
		changeDecoration.hide();
		return true;
	}
}
