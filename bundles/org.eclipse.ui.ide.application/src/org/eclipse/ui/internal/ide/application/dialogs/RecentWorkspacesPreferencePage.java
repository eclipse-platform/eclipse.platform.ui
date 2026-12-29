/*******************************************************************************
 * Copyright (c) 2009, 2015 Eric Rizzo and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Eric Rizzo - initial API and implementation
 *     Helena Halperin (IBM) - bug 299031 [BiDi] Incorrect file path display
 *******************************************************************************/
package org.eclipse.ui.internal.ide.application.dialogs;

import java.util.ArrayList;
import java.util.Arrays;

import org.eclipse.core.runtime.Platform;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.preference.PreferencePage;
import org.eclipse.osgi.util.TextProcessor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.List;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.internal.IWorkbenchHelpContextIds;
import org.eclipse.ui.internal.ide.ChooseWorkspaceData;
import org.eclipse.ui.internal.ide.IDEWorkbenchMessages;
import org.eclipse.ui.internal.ide.WorkspaceLauncherRegistry;

/**
 * Preference page for editing the list of recent workspaces and whether or not
 * the user is prompted at startup.
 *
 * @since 3.5
 */
public class RecentWorkspacesPreferencePage extends PreferencePage
	implements IWorkbenchPreferencePage {

	private static final int MIN_WORKSPACS = 5;
	private static final int MAX_WORKSPACES = 99;
	private static final int MAX_WORKSPACES_DIGIT_COUNT = 2;

	private ChooseWorkspaceData workspacesData;

	private Button promptOption;
	private Combo launcherCombo;
	private final java.util.List<String> launcherIds = new ArrayList<>();
	private String initialLauncherId;
	private Spinner maxWorkspacesField;
	private List workspacesList;
	private Button removeButton;


	@Override
	public void init(IWorkbench workbench) {
		workspacesData = new ChooseWorkspaceData(Platform.getInstanceLocation().getURL());
	}

	@Override
	public Control createContents(Composite parent) {
		PlatformUI.getWorkbench().getHelpSystem().setHelp(parent,
				IWorkbenchHelpContextIds.WORKSPACES_PREFERENCE_PAGE);

		Composite container = new Composite(parent, SWT.NULL);
		final GridLayout gridLayout = new GridLayout();
		gridLayout.numColumns = 2;
		gridLayout.marginHeight = 0;
		gridLayout.marginWidth = 0;
		container.setLayout(gridLayout);

		createPromptOption(container);
		createLauncherField(container);
		createMaxWorkspacesField(container);
		createWorkspacesList(container);

		Dialog.applyDialogFont(container);

		return container;
	}


	protected void createPromptOption(Composite parent) {
		promptOption = new Button(parent, SWT.CHECK);
		promptOption.setText(IDEWorkbenchMessages.RecentWorkspacesPreferencePage_PromptAtStartup_label);
		promptOption.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

		promptOption.setSelection(workspacesData.getShowDialog());
		promptOption.addSelectionListener(new SelectionAdapter(){
				@Override
				public void widgetSelected(SelectionEvent event) {
					workspacesData.toggleShowDialog();
				}
			});
	}


	private void createLauncherField(Composite parent) {
		Label label = new Label(parent, SWT.NONE);
		label.setText(IDEWorkbenchMessages.RecentWorkspacesPreferencePage_WorkspaceLauncher_label);
		launcherCombo = new Combo(parent, SWT.DROP_DOWN | SWT.READ_ONLY);

		launcherIds.add(WorkspaceLauncherRegistry.CLASSIC_ID);
		launcherCombo.add(IDEWorkbenchMessages.RecentWorkspacesPreferencePage_WorkspaceLauncher_classic);
		for (WorkspaceLauncherRegistry.Launcher launcher : WorkspaceLauncherRegistry.getLaunchers()) {
			launcherIds.add(launcher.id());
			launcherCombo.add(launcher.label());
		}
		selectLauncher(WorkspaceLauncherRegistry.getConfiguredLauncherId());
		initialLauncherId = launcherIds.get(launcherCombo.getSelectionIndex());
		// the system property wins over the preference, so a choice here would have no effect
		launcherCombo.setEnabled(!WorkspaceLauncherRegistry.isOverriddenBySystemProperty());
	}

	private void selectLauncher(String id) {
		int index = launcherIds.indexOf(id);
		launcherCombo.select(Math.max(index, 0));
	}

	private String getDefaultLauncherId() {
		String productId = WorkspaceLauncherRegistry.resolveLauncherId(WorkspaceLauncherRegistry.getProductLauncherId());
		return launcherIds.contains(productId) ? productId : WorkspaceLauncherRegistry.CLASSIC_ID;
	}


	protected void createMaxWorkspacesField(Composite parent) {
		final Label maxWorkspacesLabel = new Label(parent, SWT.NONE);
		maxWorkspacesLabel.setText(IDEWorkbenchMessages.RecentWorkspacesPreferencePage_NumberOfWorkspaces_label);
		maxWorkspacesField = new Spinner(parent, SWT.BORDER);
		maxWorkspacesField.setTextLimit(MAX_WORKSPACES_DIGIT_COUNT);
		maxWorkspacesField.setMinimum(MIN_WORKSPACS);
		maxWorkspacesField.setMaximum(MAX_WORKSPACES);

		maxWorkspacesField.setSelection(workspacesData.getRecentWorkspaces().length);
	}


	protected void createWorkspacesList(Composite parent) {
		final Group recentWorkspacesGroup = new Group(parent, SWT.NONE);
		recentWorkspacesGroup.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true, 2, 1));
		recentWorkspacesGroup.setText(IDEWorkbenchMessages.RecentWorkspacesPreferencePage_RecentWorkspacesList_label);
		final GridLayout gridLayout_1 = new GridLayout();
		gridLayout_1.numColumns = 2;
		recentWorkspacesGroup.setLayout(gridLayout_1);

		workspacesList = new List(recentWorkspacesGroup, SWT.BORDER | SWT.MULTI);
		final GridData gd_workspacesList = new GridData(SWT.FILL, SWT.FILL, true, true);
		workspacesList.setLayoutData(gd_workspacesList);

		removeButton = new Button(recentWorkspacesGroup, SWT.NONE);
		final GridData gd_removeButton = new GridData(SWT.CENTER, SWT.TOP, false, false);
		removeButton.setLayoutData(gd_removeButton);
		removeButton.setText(IDEWorkbenchMessages.RecentWorkspacesPreferencePage_RemoveButton_label);
		removeButton.setEnabled(false);

		removeButton.addSelectionListener(new SelectionAdapter(){
				@Override
				public void widgetSelected(SelectionEvent event) {
					removeSelectedWorkspaces();
					updateRemoveButton();
				}
			});

		workspacesList.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent event) {
					updateRemoveButton();
				}
			});

		String[] recentWorkspaces = workspacesData.getRecentWorkspaces();
		for (String aWorkspace : recentWorkspaces) {
			if (aWorkspace != null) {
				workspacesList.add(TextProcessor.process(aWorkspace));
			}
		}
	}


	protected void removeSelectedWorkspaces() {
		// This would be a lot less code if we could use Jakarta CollectionUtils and/or ArrayUtils

		int[] selected = workspacesList.getSelectionIndices();
		java.util.List<String> workspaces = new ArrayList<>(Arrays.asList(workspacesList.getItems()));

		// Iterate bottom-up because removal changes indices in the list
		for (int i = selected.length-1; i >= 0; i--) {
			workspaces.remove(selected[i]);
		}

		String[] newItems = new String[workspaces.size()];
		workspaces.toArray(newItems);
		workspacesList.setItems(newItems);
	}


	@Override
	protected void performDefaults() {
		promptOption.setSelection(true);
		selectLauncher(getDefaultLauncherId());
		super.performDefaults();
	}


	@Override
	public boolean performOk() {
		int maxWorkspaces = maxWorkspacesField.getSelection();
		String[] workspaces = new String[maxWorkspaces];
		String[] tmpListItem = workspacesList.getItems();
		String[] listItems = new String[tmpListItem.length];

		for (int i = 0; i < tmpListItem.length; i++){
			listItems[i] = TextProcessor.deprocess(tmpListItem[i]);
		}

		if (maxWorkspaces < listItems.length) {
			// TODO: maybe alert the user that the list will be truncated?
			System.arraycopy(listItems, 0, workspaces, 0, maxWorkspaces);
		} else  {
			System.arraycopy(listItems, 0, workspaces, 0, listItems.length);
		}

		workspacesData.setRecentWorkspaces(workspaces);
		workspacesData.writePersistedData();

		String selected = launcherIds.get(launcherCombo.getSelectionIndex());
		// keep a choice made in another installation of the product unless the user changed it here
		if (launcherCombo.isEnabled() && !selected.equals(initialLauncherId)) {
			WorkspaceLauncherRegistry.setPreferenceLauncherId(selected.equals(getDefaultLauncherId()) ? null : selected);
			initialLauncherId = selected;
		}
		return true;
	}


	protected void updateRemoveButton() {
		removeButton.setEnabled(workspacesList.getSelectionCount() > 0);
	}

}
