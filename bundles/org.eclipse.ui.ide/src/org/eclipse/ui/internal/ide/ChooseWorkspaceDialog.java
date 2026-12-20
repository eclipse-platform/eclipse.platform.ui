/*******************************************************************************
 * Copyright (c) 2004, 2026 IBM Corporation and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     IBM Corporation - initial API and implementation
 *     Jan-Ove Weichel <janove.weichel@vogella.com> - Bugs 411578, 486842, 487673
 *     Lars Vogel <Lars.Vogel@vogella.com> - Bug 492918
 *******************************************************************************/
package org.eclipse.ui.internal.ide;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.eclipse.core.runtime.IProduct;
import org.eclipse.core.runtime.Platform;
import org.eclipse.jface.dialogs.Dialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.IDialogSettings;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.TitleAreaDialog;
import org.eclipse.jface.resource.JFaceColors;
import org.eclipse.jface.resource.JFaceResources;
import org.eclipse.jface.util.Geometry;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.util.NLS;
import org.eclipse.osgi.util.TextProcessor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.custom.ScrolledComposite;
import org.eclipse.swt.events.ControlEvent;
import org.eclipse.swt.events.ControlListener;
import org.eclipse.swt.events.SelectionAdapter;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.BorderData;
import org.eclipse.swt.layout.BorderLayout;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.layout.RowData;
import org.eclipse.swt.layout.RowLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.DirectoryDialog;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.Monitor;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IDE;
import org.osgi.framework.FrameworkUtil;

/**
 * A dialog that prompts for a directory to use as a workspace.
 */
public class ChooseWorkspaceDialog extends TitleAreaDialog {

	private static final String TILDE = "~"; //$NON-NLS-1$

	private static final String EMPTY = ""; //$NON-NLS-1$

	private static final String OPEN_FOLDER_EMOJI = new String(
			new byte[] { (byte) 0xF0, (byte) 0x9F, (byte) 0x93, (byte) 0x82 }, StandardCharsets.UTF_8);

	private static final String DIALOG_SETTINGS_SECTION = "ChooseWorkspaceDialogSettings"; //$NON-NLS-1$

	private static final int INITIAL_VISIBLE_WORKSPACE_COUNT = 5;

	private final ChooseWorkspaceData launchData;

	private Combo pathCombo;

	private boolean suppressAskAgain = false;

	private boolean centerOnMonitor = false;

	private int visibleWorkspaceCount = INITIAL_VISIBLE_WORKSPACE_COUNT;

	private int recentWorkspacesAreaHeight = SWT.DEFAULT;

	private Map<String, Link> recentWorkspacesLinks;

	private Composite recentWorkspacesForm;

	private Button defaultButton;

	/**
	 * Create a modal dialog on the argument shell, using and updating the
	 * argument data object.
	 * @param parentShell the parent shell for this dialog
	 * @param launchData the launch data from past launches
	 *
	 * @param suppressAskAgain
	 *            true means the dialog will not have a "don't ask again" button
	 * @param centerOnMonitor indicates whether the dialog should be centered on
	 * the monitor or according to it's parent if there is one
	 */
	public ChooseWorkspaceDialog(Shell parentShell,
			ChooseWorkspaceData launchData, boolean suppressAskAgain, boolean centerOnMonitor) {
		super(parentShell);
		this.launchData = launchData;
		this.suppressAskAgain = suppressAskAgain;
		this.centerOnMonitor = centerOnMonitor;
	}

	/**
	 * Show the dialog to the user (if needed). When this method finishes,
	 * #getSelection will return the workspace that should be used (whether it
	 * was just selected by the user or some previous default has been used.
	 * The parameter can be used to override the users preference.  For example,
	 * this is important in cases where the default selection is already in use
	 * and the user is forced to choose a different one.
	 *
	 * @param force
	 *            true if the dialog should be opened regardless of the value of
	 *            the show dialog checkbox
	 */
	public void prompt(boolean force) {
		if (force || launchData.getShowDialog()) {
			open();

			// Bug 70576: Dialog gets dismissed via ESC and via the window's
			// close box. Make sure the launch doesn't continue with the default
			// workspace.
			if (getReturnCode() == CANCEL) {
				launchData.workspaceSelected(null);
			}

			return;
		}

		String[] recent = launchData.getRecentWorkspaces();

		// If the selection dialog was not used then the workspace to use is either the
		// most recent selection or the initialDefault (if there is no history).
		String workspace = null;
		if (recent != null && recent.length > 0) {
			workspace = recent[0];
		}
		if (workspace == null || workspace.isEmpty()) {
			workspace = launchData.getInitialDefault();
		}
		launchData.workspaceSelected(TextProcessor.deprocess(workspace));
	}

	/**
	 * Creates and returns the contents of the upper part of this dialog (above
	 * the button bar).
	 * <p>
	 * The <code>Dialog</code> implementation of this framework method creates
	 * and returns a new <code>Composite</code> with no margins and spacing.
	 * </p>
	 *
	 * @param parent the parent composite to contain the dialog area
	 * @return the dialog area control
	 */
	@Override
	protected Control createDialogArea(Composite parent) {
		String productName = getWindowTitle();

		Composite composite = (Composite) super.createDialogArea(parent);
		setTitle(IDEWorkbenchMessages.ChooseWorkspaceDialog_dialogTitle);
		setMessage(NLS.bind(IDEWorkbenchMessages.ChooseWorkspaceDialog_dialogMessage, productName));

		// bug 59934: load title image for sizing, but set it non-visible so the
		//            white background is displayed
		if (getTitleImageLabel() != null) {
			getTitleImageLabel().setVisible(false);
		}

		createWorkspaceBrowseRow(composite);
		if (!suppressAskAgain) {
			createShowDialogButton(composite);
		}

		// Always expose the section when importing is available; otherwise only
		// show existing entries.
		if (isWorkspaceImportEnabled() || !getRecentWorkspaces().isEmpty()) {
			createRecentWorkspacesComposite(composite);
		}

		Dialog.applyDialogFont(composite);
		return composite;
	}

	/**
	 * Returns whether the "Import previous workspaces" feature is enabled for
	 * this product.
	 * <p>
	 * Controlled by the <code>workspaceImportEnabled</code> product property
	 * (set in the product's <code>.product</code> file). Enabled by default
	 * when unset (including when there is no product, e.g. plain SDK/test
	 * launches) - set the property to <code>false</code> to explicitly turn
	 * the feature off for a given product.
	 * </p>
	 *
	 * @return <code>false</code> only if a product explicitly disables
	 *         workspace import, <code>true</code> otherwise
	 */
	private static boolean isWorkspaceImportEnabled() {
		// Testing convenience: allow overriding via a system property (e.g.
		// -Dworkspace.import.enabled=false in eclipse.ini) without rebuilding
		// the product's .product file for every toggle during local testing.
		String override = System.getProperty("workspace.import.enabled"); //$NON-NLS-1$
		if (override != null) {
			return Boolean.parseBoolean(override);
		}

		IProduct product = Platform.getProduct();
		if (product == null) {
			return true;
		}
		String value = product.getProperty("workspaceImportEnabled"); //$NON-NLS-1$
		if (value == null) {
			return true;
		}
		return Boolean.parseBoolean(value);
	}

	@Override
	protected void createButtonsForButtonBar(Composite parent) {
		if (isWorkspaceImportEnabled()) {
			// create "Import..." button first followed by Launch, Cancel
			Button importButton = createButton(parent, IDialogConstants.CLIENT_ID + 1,
					IDEWorkbenchMessages.ChooseWorkspaceDialog_importLabel, false);
			importButton.setToolTipText(IDEWorkbenchMessages.ChooseWorkspaceDialog_importTooltip);
			importButton.addListener(SWT.Selection, _ -> {
				showImportWorkspacesDialog();
			});
		}

		// create OK and Cancel buttons by default
		createButton(parent, IDialogConstants.OK_ID, IDEWorkbenchMessages.ChooseWorkspaceDialog_launchLabel, true);
		createButton(parent, IDialogConstants.CANCEL_ID, IDialogConstants.CANCEL_LABEL, false);
	}

	/**
	 * Returns the title that the dialog (or splash) should have.
	 *
	 * @return the window title
	 * @since 3.4
	 */
	public static String getWindowTitle() {
		String productName = null;
		IProduct product = Platform.getProduct();
		if (product != null) {
			productName = product.getName();
		}
		if (productName == null) {
			productName = IDEWorkbenchMessages.ChooseWorkspaceDialog_defaultProductName;
		}
		return productName;
	}

	@Override
	protected void configureShell(Shell shell) {
		super.configureShell(shell);
		shell.setText(NLS.bind(IDEWorkbenchMessages.ChooseWorkspaceDialog_dialogName, getWindowTitle()));
		shell.addTraverseListener(e -> {
			// Bug 462707: [WorkbenchLauncher] dialog not closed on ESC.
			// The dialog doesn't always have a parent, so
			// Shell#traverseEscape() doesn't always close it for free.
			if (e.detail == SWT.TRAVERSE_ESCAPE) {
				e.detail = SWT.TRAVERSE_NONE;
				cancelPressed();
			}
		});
	}

	/**
	 * Notifies that the ok button of this dialog has been pressed.
	 * <p>
	 * The <code>Dialog</code> implementation of this framework method sets
	 * this dialog's return code to <code>Window.OK</code>
	 * and closes the dialog. Subclasses may override.
	 * </p>
	 */
	@Override
	protected void okPressed() {
		workspaceSelected(getWorkspaceLocation());
	}

	/**
	 * Set the selected workspace to the given String and close the dialog
	 */
	private void workspaceSelected(String workspace) {
		launchData.workspaceSelected(TextProcessor.deprocess(workspace));
		super.okPressed();
	}

	/**
	 * Removes the workspace from RecentWorkspaces
	 */
	private void removeWorkspaceFromLauncher(String workspace, Combo combo) {
		// Remove Workspace from Properties
		List<String> recentWorkpaces = new ArrayList<>(Arrays.asList(launchData.getRecentWorkspaces()));
		recentWorkpaces.remove(workspace);
		launchData.setRecentWorkspaces(recentWorkpaces.toArray(new String[0]));
		launchData.writePersistedData();

		// Remove Workspace link
		recentWorkspacesLinks.remove(workspace);

		// Refresh Recent Workspaces section
		refreshRecentWorkspacesComposite();

		// Remove Workspace from combobox
		combo.remove(workspace);
		if (combo.getText().equals(workspace) || combo.getText().isEmpty()) {
			combo.setText(TextProcessor
					.process((combo.getItemCount() > 0 ? combo.getItem(0) : launchData.getInitialDefault())));
		}
	}

	/**
	 * Get the workspace location from the widget.
	 * @return String
	 */
	protected String getWorkspaceLocation() {
		return getCombo().getText();
	}

	@Override
	protected void cancelPressed() {
		launchData.workspaceSelected(null);
		super.cancelPressed();
	}

	/**
	 * Creates the Recent Workspaces section in the launcher dialog. Displays
	 * previously used workspaces and provides options to select, remove, and import
	 * workspaces.
	 */
	private void createRecentWorkspacesComposite(final Composite composite) {
		recentWorkspacesForm = new Composite(composite, SWT.NONE);
		recentWorkspacesForm.setBackground(composite.getBackground());
		recentWorkspacesForm.setLayout(new GridLayout());
		recentWorkspacesForm.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, false));

		Composite header = new Composite(recentWorkspacesForm, SWT.NONE);
		header.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, false));
		GridLayout headerLayout = new GridLayout(2, false);
		headerLayout.marginWidth = 0;
		headerLayout.marginHeight = 0;
		header.setLayout(headerLayout);
		header.setBackground(composite.getBackground());

		Label toggle = new Label(header, SWT.NONE);
		toggle.setBackground(composite.getBackground());
		toggle.setCursor(composite.getDisplay().getSystemCursor(SWT.CURSOR_HAND));

		Label label = new Label(header, SWT.NONE);
		label.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_recentWorkspaces);
		label.setBackground(composite.getBackground());
		label.setFont(JFaceResources.getFontRegistry().getBold(JFaceResources.DIALOG_FONT));
		label.setCursor(composite.getDisplay().getSystemCursor(SWT.CURSOR_HAND));

		// Scrollable area: dialog height is locked to whatever the first batch of
		// entries needs; once content exceeds that, a vertical scrollbar appears
		// instead of growing the dialog further.
		ScrolledComposite scrolledPanel = new ScrolledComposite(recentWorkspacesForm, SWT.V_SCROLL);
		scrolledPanel.setBackground(composite.getBackground());
		scrolledPanel.setExpandHorizontal(true);
		scrolledPanel.setExpandVertical(true);
		scrolledPanel.setShowFocusedControl(true);
		GridData scrolledData = new GridData(SWT.FILL, SWT.FILL, true, false);
		if (recentWorkspacesAreaHeight != SWT.DEFAULT) {
			scrolledData.heightHint = recentWorkspacesAreaHeight;
		}
		scrolledPanel.setLayoutData(scrolledData);

		Composite panel = new Composite(scrolledPanel, SWT.NONE);
		panel.setBackground(composite.getBackground());

		RowLayout layout = new RowLayout(SWT.VERTICAL);
		layout.marginLeft = 14;
		layout.spacing = 6;
		panel.setLayout(layout);

		scrolledPanel.setContent(panel);

		boolean expanded = launchData.isShowRecentWorkspaces();
		scrolledPanel.setVisible(expanded);
		scrolledData.exclude = !expanded;
		toggle.setText(expanded ? "\u25BE" : "\u25B8"); //$NON-NLS-1$ //$NON-NLS-2$

		Listener toggleListener = _ -> {
			boolean newState = !scrolledPanel.getVisible();
			scrolledPanel.setVisible(newState);
			((GridData) scrolledPanel.getLayoutData()).exclude = !newState;
			toggle.setText(newState ? "\u25BE" : "\u25B8"); //$NON-NLS-1$ //$NON-NLS-2$
			launchData.setShowRecentWorkspaces(newState);
			recentWorkspacesForm.requestLayout();

			Point size = getInitialSize();
			Shell shell = getShell();
			shell.setBounds(getConstrainedShellBounds(
					new Rectangle(shell.getLocation().x, shell.getLocation().y, size.x, size.y)));
		};

		toggle.addListener(SWT.MouseDown, toggleListener);
		label.addListener(SWT.MouseDown, toggleListener);

		List<String> recentWorkspaces = filterDuplicatedPaths(launchData.getRecentWorkspaces());

		// Check if recent workspaces list is empty
		if (recentWorkspaces.isEmpty()) {
			Label emptyLabel = new Label(panel, SWT.WRAP);
			emptyLabel.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_noRecentWorkspaceFound);
		} else {
			Label moreLabel = new Label(panel, SWT.WRAP);
			moreLabel.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_addMoreRecentWorkspaces);
		}

		recentWorkspacesLinks = new HashMap<>(recentWorkspaces.size());
		Map<String, String> uniqueWorkspaceNames = createUniqueWorkspaceNameMap();

		List<Entry<String, String>> sortedList = uniqueWorkspaceNames.entrySet().stream().sorted((e1, e2) -> Integer
				.compare(recentWorkspaces.indexOf(e1.getValue()), recentWorkspaces.indexOf(e2.getValue())))
				.collect(Collectors.toList());

		int shownCount = Math.min(visibleWorkspaceCount, sortedList.size());
		for (Entry<String, String> uniqueWorkspaceEntry : sortedList.subList(0, shownCount)) {
			final String recentWorkspace = uniqueWorkspaceEntry.getValue();

			Link link = new Link(panel, SWT.WRAP);
			link.setForeground(JFaceColors.getHyperlinkText(composite.getDisplay()));
			link.setLayoutData(new RowData(SWT.DEFAULT, SWT.DEFAULT));
			link.setText("<a>" + uniqueWorkspaceEntry.getKey() + "</a>"); //$NON-NLS-1$ //$NON-NLS-2$
			link.setToolTipText(recentWorkspace);
			link.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent e) {
					workspaceSelected(recentWorkspace);
				}
			});

			recentWorkspacesLinks.put(recentWorkspace, link);

			Menu menu = new Menu(link);
			MenuItem forgetItem = new MenuItem(menu, SWT.PUSH);
			forgetItem.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_removeWorkspaceSelection);
			forgetItem.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent e) {
					removeWorkspaceFromLauncher(recentWorkspace, getCombo());
				}
			});
			link.setMenu(menu);
		}

		if (shownCount < sortedList.size()) {
			Link showMore = new Link(panel, SWT.WRAP);
			showMore.setLayoutData(new RowData(SWT.DEFAULT, SWT.DEFAULT));
			showMore.setText("<a>" + IDEWorkbenchMessages.ChooseWorkspaceDialog_showMoreLink + "</a>"); //$NON-NLS-1$ //$NON-NLS-2$

			// Italicize while keeping the dialog font's family/size
			FontData[] fontData = JFaceResources.getDialogFont().getFontData();
			for (FontData fd : fontData) {
				fd.setStyle(fd.getStyle() | SWT.ITALIC);
			}
			Font showMoreFont = new Font(panel.getDisplay(), fontData);
			showMore.setFont(showMoreFont);
			showMore.addDisposeListener(_ -> showMoreFont.dispose());

			showMore.addSelectionListener(new SelectionAdapter() {
				@Override
				public void widgetSelected(SelectionEvent e) {
					visibleWorkspaceCount = Math.min(visibleWorkspaceCount + 5, sortedList.size());
					refreshRecentWorkspacesComposite();
				}
			});
		}

		Dialog.applyDialogFont(recentWorkspacesForm);

		// Lock in the scroll area's height once we cross the initial batch size
		// (i.e. once the "Show more" link itself is also present), so the frozen
		// height includes 5 entries + the link, not 5 bare entries.
		Point contentSize = panel.computeSize(SWT.DEFAULT, SWT.DEFAULT);
		if (recentWorkspacesAreaHeight == SWT.DEFAULT
				&& sortedList.size() > INITIAL_VISIBLE_WORKSPACE_COUNT) {
			recentWorkspacesAreaHeight = contentSize.y;
			scrolledData.heightHint = recentWorkspacesAreaHeight;
		}
		scrolledPanel.setMinSize(contentSize);
	}

	/**
	 * Opens a dialog to import workspaces from a previous Eclipse installation.
	 */
	private void showImportWorkspacesDialog() {
		DirectoryDialog dialog = new DirectoryDialog(getShell());
		dialog.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_importPreviousInstallationWindowTitle);
		dialog.setMessage(IDEWorkbenchMessages.ChooseWorkspaceDialog_importPreviousInstallationWindowMessage);

		String selectedDir = dialog.open();
		if (selectedDir == null) {
			return;
		}

		// Detect workspaces
		List<String> detected = importWorkspaces(selectedDir);
		if (detected.isEmpty()) {
			MessageDialog.openWarning(getShell(), IDEWorkbenchMessages.ChooseWorkspaceDialog_noWorkspacesFoundTitle,
					IDEWorkbenchMessages.ChooseWorkspaceDialog_noWorkspacesFoundMessage);
			return;
		}

		// Remove already imported workspaces
		List<String> existing = filterDuplicatedPaths(launchData.getRecentWorkspaces());
		List<String> filtered = filterNewWorkspaces(existing, detected);
		
		// All workspaces already imported
		if (filtered.isEmpty()) {
			MessageDialog.openInformation(getShell(), IDEWorkbenchMessages.ChooseWorkspaceDialog_noNewWorkspacesTitle,
					IDEWorkbenchMessages.ChooseWorkspaceDialog_noNewWorkspacesMessage);
			return;
		}

		// Open selection dialog
		WorkspaceImportDialog selectionDialog = new WorkspaceImportDialog(getShell(), filtered, selectedDir,
				existing);

		if (selectionDialog.open() != Window.OK) {
			return;
		}

		List<String> selected = selectionDialog.getSelected();
		if (selected == null || selected.isEmpty()) {
			MessageDialog.openInformation(getShell(), IDEWorkbenchMessages.ChooseWorkspaceDialog_nothingSelectedTitle,
					IDEWorkbenchMessages.ChooseWorkspaceDialog_nothingSelectedMessage);
			return;
		}

		// Merge
		mergeSelectedWorkspaces(selected);
	}

	/**
	 * Merges selected workspaces with existing recent workspaces, removes
	 * duplicates, persists the updated list, and refreshes the recent workspaces
	 * UI.
	 *
	 * @param selected the workspaces selected for import
	 */
	private void mergeSelectedWorkspaces(List<String> selected) {
		if (selected == null || selected.isEmpty()) {
			return;
		}

		String[] merged = mergeRecentWorkspaces(launchData.getRecentWorkspaces(), selected);
		List<String> result = filterDuplicatedPaths(merged);

		// Persist
		launchData.setRecentWorkspaces(merged);
		launchData.writePersistedData();

		if (pathCombo != null && !pathCombo.isDisposed()) {
			String currentWorkspace = pathCombo.getText();
			pathCombo.setItems(result.toArray(new String[0]));
			pathCombo.setText(currentWorkspace);
		}

		MessageDialog.openInformation(getShell(), IDEWorkbenchMessages.ChooseWorkspaceDialog_importedWorkspacesTitle,
				NLS.bind(IDEWorkbenchMessages.ChooseWorkspaceDialog_importedWorkspacesMessage, selected.size()));

		refreshRecentWorkspacesComposite();
	}

	/**
	 * Appends the {@code selected} workspaces to the {@code existing} recent
	 * workspaces and removes duplicates. Existing entries are kept as they are,
	 * because they may be temporarily unavailable (for example on a disconnected
	 * drive); only the incoming entries must be existing directories. The result
	 * keeps at least the length of {@code existing}, padded with {@code null}, so
	 * that {@link ChooseWorkspaceData#writePersistedData()} still has free slots.
	 *
	 * @param existing the current recent workspaces, may be {@code null}
	 * @param selected the workspaces to add
	 * @return the merged array, padded with {@code null} at the end
	 */
	public static String[] mergeRecentWorkspaces(String[] existing, List<String> selected) {
		List<String> merged = new ArrayList<>();
		if (existing != null) {
			for (String ws : existing) {
				if (ws != null && !ws.isEmpty()) {
					merged.add(ws);
				}
			}
		}
		for (String ws : selected) {
			if (ws != null && new File(ws).isDirectory()) {
				merged.add(ws);
			}
		}

		List<String> result = filterDuplicatedPaths(merged.toArray(new String[0]));
		String[] padded = new String[Math.max(existing != null ? existing.length : 0, result.size())];
		for (int i = 0; i < result.size(); i++) {
			padded[i] = result.get(i);
		}
		return padded;
	}

	private static List<String> importWorkspaces(File directory) {
		List<String> result = importWorkspacesFromEclipseInstallation(directory.getAbsolutePath());
		return result != null ? result : Collections.emptyList();
	}

	public static List<String> importWorkspaces(String path) {
		return importWorkspaces(new File(path));
	}

	/**
	 * Imports recent workspaces from a previous Eclipse installation by reading the
	 * Eclipse preference file.
	 *
	 * @param eclipseInstallPath the Eclipse installation directory
	 * @return the list of detected workspace paths
	 */
	public static List<String> importWorkspacesFromEclipseInstallation(String eclipseInstallPath) {
		List<String> workspaces = new ArrayList<>();

		File recentWorkspacesFile = new File(new File(new File(eclipseInstallPath, "configuration"), ".settings"), //$NON-NLS-1$ //$NON-NLS-2$
				"org.eclipse.ui.ide.prefs"); //$NON-NLS-1$

		if (!recentWorkspacesFile.exists()) {
			// macOS application bundle: <install>/Contents/Eclipse/configuration
			File bundlePrefs = new File(eclipseInstallPath,
					"Contents/Eclipse/configuration/.settings/org.eclipse.ui.ide.prefs"); //$NON-NLS-1$
			if (bundlePrefs.exists()) {
				recentWorkspacesFile = bundlePrefs;
			}
		}

		if (!recentWorkspacesFile.exists()) {
			File alternativePrefs = new File(eclipseInstallPath,
					".metadata/.plugins/org.eclipse.core.runtime/.settings/org.eclipse.ui.ide.prefs"); //$NON-NLS-1$
			if (!alternativePrefs.exists()) {
				return workspaces;
			}
			recentWorkspacesFile = alternativePrefs;
		}

		try {
			Properties props = new Properties();
			try (FileInputStream fis = new FileInputStream(recentWorkspacesFile)) {
				props.load(fis);
			}

			String recentWorkspacesValue = props.getProperty(IDE.Preferences.RECENT_WORKSPACES);
			if (recentWorkspacesValue == null || recentWorkspacesValue.isEmpty()) {
				return workspaces;
			}

			int protocol = ChooseWorkspaceData.PERS_ENCODING_VERSION_CONFIG_PREFS_NO_COMMAS;
			String protocolValue = props.getProperty(IDE.Preferences.RECENT_WORKSPACES_PROTOCOL);
			if (protocolValue != null) {
				try {
					protocol = Integer.parseInt(protocolValue.trim());
				} catch (NumberFormatException e) {
					// Fall back to default
				}
			}

			String[] decodedPaths = ChooseWorkspaceData.decodeStoredWorkspacePaths(protocol, recentWorkspacesValue);
			for (String path : decodedPaths) {
				File workspace = new File(path);
				if (!path.isBlank() && workspace.isAbsolute() && workspace.isDirectory()) {
					workspaces.add(path);
				}
			}
		} catch (IOException | IllegalArgumentException e) {
			IDEWorkbenchPlugin.log("Failed to read recent workspaces from previous installation.", e); //$NON-NLS-1$
		}
		return workspaces;
	}

	/**
	 * Called after the recent workspaces section has been rebuilt, for example
	 * after an import or after selecting "Show more...". Subclasses can override
	 * this to reapply custom styling to the newly created controls. The default
	 * implementation does nothing.
	 */
	protected void recentWorkspacesRefreshed() {
		// nothing to do by default
	}

	/**
	 * Refreshes the recent workspaces UI after workspace import and updates the
	 * dialog layout and size.
	 */
	private void refreshRecentWorkspacesComposite() {
		if (recentWorkspacesForm == null || recentWorkspacesForm.isDisposed()) {
			return;
		}
		Composite parent = recentWorkspacesForm.getParent();
		if (parent == null || parent.isDisposed()) {
			return;
		}

		boolean wasLocked = recentWorkspacesAreaHeight != SWT.DEFAULT;

		Control[] siblings = parent.getChildren();
		int index = Arrays.asList(siblings).indexOf(recentWorkspacesForm);
		Control nextSibling = index + 1 < siblings.length ? siblings[index + 1] : null;
		recentWorkspacesForm.dispose();
		createRecentWorkspacesComposite(parent);
		if (nextSibling != null) {
			recentWorkspacesForm.moveAbove(nextSibling);
		}
		recentWorkspacesRefreshed();
		parent.layout(true, true);

		Shell shell = parent.getShell();
		if (shell != null && !shell.isDisposed()) {
			shell.layout(true, true);
			shell.redraw();
			shell.update();

			if (!wasLocked) {
				// The recent-workspaces area height is not fixed yet (empty list, up to
				// the initial batch of entries, or the refresh that fixes it), so the
				// shell has to follow the content. Only grow it, never shrink a dialog
				// the user enlarged. Once the height is fixed, later entries scroll
				// within the fixed area and the shell is not resized again.
				Point preferred = shell.computeSize(SWT.DEFAULT, SWT.DEFAULT, true);
				Point current = shell.getSize();
				if (preferred.x > current.x || preferred.y > current.y) {
					shell.setBounds(getConstrainedShellBounds(new Rectangle(shell.getLocation().x,
							shell.getLocation().y, Math.max(preferred.x, current.x),
							Math.max(preferred.y, current.y))));
				}
			}
		}
	}

	/**
	 * Creates a map with unique WorkspaceNames for the
	 * RecentWorkspacesComposite. The values are full absolute paths of recently
	 * used workspaces, the keys are unique segments somehow made from the
	 * values.
	 */
	private Map<String, String> createUniqueWorkspaceNameMap() {
		final String fileSeparator = File.separator;
		Map<String, String> uniqueWorkspaceNameMap = new HashMap<>();

		// Convert workspace paths to arrays of single path segments
		List<String> recentWorkspacesInput = getRecentWorkspaces();

		List<String[]> splittedWorkspaceNames = recentWorkspacesInput.stream()
				.filter(s -> s != null && !s.isEmpty()).map(s -> s.split(Pattern.quote(fileSeparator)))
				.collect(Collectors.toList());

		// bug 531611: prevent endless loops
		int maxSegmentsCount = 0;
		for (String[] strings : splittedWorkspaceNames) {
			maxSegmentsCount = Math.max(maxSegmentsCount, strings.length);
		}

		// create and collect unique workspace keys produced from arrays,
		// try to generate unique keys starting with the last segment of the
		// workspace path, increasing number of segments if no unique names
		// could be generated,
		// loop until all array values are removed from array list
		for (int i = 1; !splittedWorkspaceNames.isEmpty() && i <= maxSegmentsCount; i++) {
			final int c = i;

			// Function which flattens arrays to (hopefully unique) keys
			Function<String[], String> stringArraytoName = s -> String.join(fileSeparator,
					s.length < c ? s : Arrays.copyOfRange(s, s.length - c, s.length));

			// list of found unique keys
			List<String> uniqueNames = splittedWorkspaceNames.stream().map(stringArraytoName)
					.collect(Collectors.groupingBy(s -> s, Collectors.counting())).entrySet().stream()
					.filter(e -> e.getValue() == 1).map(Entry::getKey).collect(Collectors.toList());

			// remove paths for which we have found unique keys
			splittedWorkspaceNames.removeIf(a -> {
				String joined = stringArraytoName.apply(a);
				if (uniqueNames.contains(joined)) {
					uniqueWorkspaceNameMap.put(joined, String.join(fileSeparator, a));
					return true;
				}
				return false;
			});
		}
		return uniqueWorkspaceNameMap;
	}

	/**
	 * The main area of the dialog is just a row with the current selection
	 * information and a drop-down of the most recently used workspaces.
	 */
	protected Control createWorkspaceBrowseRow(Composite parent) {
		Composite panel = createBrowseComposite(parent);

		pathCombo = createPathCombo(panel);
		createBrowseButton(panel, pathCombo);
		setInitialTextValues(pathCombo);
		Label label = new Label(parent, SWT.LEAD);
		GridData gd = new GridData(GridData.FILL_HORIZONTAL);
		gd.horizontalIndent = convertHorizontalDLUsToPixels(IDialogConstants.HORIZONTAL_MARGIN);
		label.setLayoutData(gd);
		pathCombo.addModifyListener(_ -> {
			String hint = getUnexpectedPathHint();
			label.setText(hint);
			boolean empty = hint.isEmpty();
			if (empty != gd.exclude) {
				label.setVisible(!empty);
				gd.exclude = empty;
				parent.layout();
			}
		});
		Listener[] listeners = pathCombo.getListeners(SWT.Modify);
		Event event = new Event();
		event.type = SWT.Modify;
		event.widget = pathCombo;
		for (Listener listener : listeners) {
			listener.handleEvent(event);
		}
		return panel;
	}

	protected String getUnexpectedPathHint() {
		String workspaceLocation = getWorkspaceLocation();
		if (!workspaceLocation.isBlank()) {
			File location = new File(workspaceLocation);
			Path path;
			try {
				path = location.getAbsoluteFile().toPath();
			} catch (InvalidPathException e) {
				return NLS.bind(IDEWorkbenchMessages.ChooseWorkspaceDialog_InvalidPathWarning, e.getReason());
			}
			String normalisedPath = path.normalize().toString();
			String normalisedPathWithSeperator = normalisedPath + File.separator;
			if (normalisedPathWithSeperator.contains(TILDE)) {
				return NLS.bind(IDEWorkbenchMessages.ChooseWorkspaceDialog_TildeNonExpandedWarning, normalisedPath);
			}
			if (!workspaceLocation.equalsIgnoreCase(normalisedPath)
					&& !workspaceLocation.equalsIgnoreCase(normalisedPathWithSeperator)) {
				return NLS.bind(IDEWorkbenchMessages.ChooseWorkspaceDialog_ResolvedAbsolutePath, normalisedPath);
			}
			if (!maybeWritable(path)) {
				return NLS.bind(IDEWorkbenchMessages.ChooseWorkspaceDialog_NotWriteablePathWarning, normalisedPath);
			}
		}
		return EMPTY;
	}

	/** the returned value may be wrong **/
	private boolean maybeWritable(Path path) {
		try {
			if (Files.exists(path)) {
				// both java.io.File.canWrite() and
				// java.nio.file.Files.isWritable(Path)
				// can not be trusted on windows. they may return wrong values.
				// for example JDK-8282720, JDK-8148211, JDK-8154915
				return Files.isWritable(path);
			}
			Path parent = path.getParent();
			if (parent == null) {
				return false;
			}
			return maybeWritable(parent);
		} catch (SecurityException se) {
			return false;
		}
	}

	protected Composite createBrowseComposite(Composite parent) {
		Composite panel = new Composite(parent, SWT.NONE);

		BorderLayout layout = new BorderLayout();
		layout.marginHeight = convertVerticalDLUsToPixels(IDialogConstants.VERTICAL_MARGIN);
		layout.marginWidth = convertHorizontalDLUsToPixels(IDialogConstants.HORIZONTAL_MARGIN);
		layout.spacing = convertVerticalDLUsToPixels(IDialogConstants.VERTICAL_SPACING);
		panel.setLayout(layout);
		panel.setLayoutData(new GridData(GridData.FILL_HORIZONTAL));
		panel.setFont(parent.getFont());
		return panel;
	}

	protected Combo createPathCombo(Composite panel) {
		Combo combo = new Combo(panel, SWT.BORDER | SWT.LEAD | SWT.DROP_DOWN);
		new DirectoryProposalContentAssist().apply(combo);
		combo.setTextDirection(SWT.AUTO_TEXT_DIRECTION);
		combo.setFocus();
		combo.setLayoutData(new BorderData(SWT.CENTER));
		combo.addModifyListener(_ -> {
			Button okButton = getButton(Window.OK);
			if(okButton != null && !okButton.isDisposed()) {
				boolean nonWhitespaceFound = false;
				String characters = getWorkspaceLocation();
				for (int i = 0; !nonWhitespaceFound
						&& i < characters.length(); i++) {
					if (!Character.isWhitespace(characters.charAt(i))) {
						nonWhitespaceFound = true;
					}
				}
				okButton.setEnabled(nonWhitespaceFound && isValidPath(characters));
			}
		});
		return combo;
	}

	/**
	 * @param characters
	 * @return
	 */
	private boolean isValidPath(String path) {
		try {
			Path.of(path);
			return true;
		} catch (InvalidPathException e) {
			return false;
		}
	}

	protected Button createBrowseButton(Composite panel, Combo combo) {
		Button browseButton = new Button(panel, SWT.PUSH);
		browseButton.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_browseLabel);
		browseButton.setToolTipText(IDEWorkbenchMessages.ChooseWorkspaceDialog_browseTooltip);
		setButtonLayoutData(browseButton);
		browseButton.setLayoutData(new BorderData(SWT.RIGHT));
		browseButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				DirectoryDialog dialog = new DirectoryDialog(getShell(), SWT.SHEET);
				dialog.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_directoryBrowserTitle);
				dialog.setMessage(IDEWorkbenchMessages.ChooseWorkspaceDialog_directoryBrowserMessage);
				dialog.setFilterPath(getInitialBrowsePath());
				String dir = dialog.open();
				if (dir != null) {
					combo.setText(TextProcessor.process(dir));
				}
			}
		});
		int smallButtonLimit = browseButton.getFont().getFontData()[0].getHeight() * 40;
		panel.getParent().addControlListener(new ControlListener() {

			@Override
			public void controlResized(ControlEvent e) {
				// browseButton
				Point size = panel.getParent().getSize();
				if (size.x < smallButtonLimit) {
					browseButton.setText(OPEN_FOLDER_EMOJI);
				} else {
					browseButton.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_browseLabel);
				}
			}

			@Override
			public void controlMoved(ControlEvent e) {

			}
		});
		return browseButton;
	}

	/**
	 * Return a string containing the path that is closest to the current
	 * selection in the text widget. This starts with the current value and
	 * works toward the root until there is a directory for which File.exists
	 * returns true. Return the current working dir if the text box does not
	 * contain a valid path.
	 *
	 * @return closest parent that exists or an empty string
	 */
	protected String getInitialBrowsePath() {
		File dir = new File(getWorkspaceLocation());
		while (dir != null && !dir.exists()) {
			dir = dir.getParentFile();
		}

		return dir != null ? dir.getAbsolutePath() : System
				.getProperty("user.dir"); //$NON-NLS-1$
	}

	/*
	 * see org.eclipse.jface.Window.getInitialLocation()
	 */
	@Override
	protected Point getInitialLocation(Point initialSize) {
		Composite parent = getShell().getParent();

		if (!centerOnMonitor || parent == null) {
			return super.getInitialLocation(initialSize);
		}

		Monitor monitor = parent.getMonitor();
		Rectangle monitorBounds = monitor.getClientArea();
		Point centerPoint = Geometry.centerPoint(monitorBounds);

		return new Point(centerPoint.x - (initialSize.x / 2), Math.max(
				monitorBounds.y, Math.min(centerPoint.y
						- (initialSize.y * 2 / 3), monitorBounds.y
						+ monitorBounds.height - initialSize.y)));
	}

	/**
	 * The show dialog button allows the user to choose to neven be nagged again.
	 */
	private void createShowDialogButton(Composite parent) {
		Composite panel = new Composite(parent, SWT.NONE);
		panel.setFont(parent.getFont());

		GridLayout layout = new GridLayout(1, false);
		layout.marginWidth = convertHorizontalDLUsToPixels(IDialogConstants.HORIZONTAL_MARGIN);
		panel.setLayout(layout);

		GridData data = new GridData(GridData.FILL_BOTH);
		data.verticalAlignment = GridData.END;
		panel.setLayoutData(data);

		defaultButton = new Button(panel, SWT.CHECK);
		defaultButton.setText(IDEWorkbenchMessages.ChooseWorkspaceDialog_useDefaultMessage);
		defaultButton.setSelection(!launchData.getShowDialog());
		defaultButton.addSelectionListener(new SelectionAdapter() {
			@Override
			public void widgetSelected(SelectionEvent e) {
				launchData.toggleShowDialog();
			}
		});
	}

	private void setInitialTextValues(Combo text) {
		for (String recentWorkspace : getRecentWorkspaces()) {
			if (recentWorkspace != null) {
				text.add(recentWorkspace);
			}
		}

		text.setText(TextProcessor.process((text.getItemCount() > 0 ? text
				.getItem(0) : launchData.getInitialDefault())));
	}

	@Override
	protected IDialogSettings getDialogBoundsSettings() {
		// If we were explicitly instructed to center on the monitor, then
		// do not provide any settings for retrieving a different location or, worse,
		// saving the centered location.
		if (centerOnMonitor) {
			return null;
		}

		IDialogSettings settings = PlatformUI
				.getDialogSettingsProvider(FrameworkUtil.getBundle(ChooseWorkspaceDialog.class)).getDialogSettings();
		IDialogSettings section = settings.getSection(DIALOG_SETTINGS_SECTION);
		if (section == null) {
			section = settings.addNewSection(DIALOG_SETTINGS_SECTION);
		}
		return section;
	}

	/**
	 * Get the "Workspace" path combo box or null if not initialized.
	 *
	 * @return Combo
	 */
	public Combo getCombo() {
		return pathCombo;
	}

	/**
	 * Get the "Recent Workspaces" form or null if not initialized.
	 *
	 * @return Composite
	 */
	public Composite getRecentWorkspacesForm() {
		return recentWorkspacesForm;
	}

	/**
	 * Get the "Use this as default..." check box or null if not initialized.
	 *
	 * @return Button
	 */
	public Button getDefaultButton() {
		return defaultButton;
	}

	@Override
	protected boolean isResizable() {
		return true;
	}

	private List<String> getRecentWorkspaces() {
		return filterDuplicatedPaths(launchData.getRecentWorkspaces());
	}

	/**
	 * Returns the {@code detected} workspaces that are not already in
	 * {@code existing}. Paths are compared like in
	 * {@link #filterDuplicatedPaths(String[])}, so {@code /work/ws/} is not
	 * offered when {@code /work/ws} is already known. Equivalent entries within
	 * {@code detected} are reported once.
	 *
	 * @param existing the already known workspaces, may be {@code null}
	 * @param detected the workspaces found in another installation
	 * @return the workspaces that would be new, in the order of {@code detected}
	 */
	public static List<String> filterNewWorkspaces(List<String> existing, List<String> detected) {
		List<String> known = existing == null ? Collections.emptyList()
				: filterDuplicatedPaths(existing.toArray(new String[0]));
		List<String> combined = new ArrayList<>(known);
		combined.addAll(detected);
		List<String> unique = filterDuplicatedPaths(combined.toArray(new String[0]));
		return new ArrayList<>(unique.subList(known.size(), unique.size()));
	}

	/**
	 * Filters out duplicates in the specified {@code paths}. Duplicated paths are
	 * paths that point to the same disk location, but have superfluous
	 * {@link File#separator} symbols.
	 *
	 * @param paths The set of paths to filter.
	 * @return The set of paths without duplicates.
	 */
	public static List<String> filterDuplicatedPaths(String[] paths) {
		if (paths == null || paths.length == 0) {
			return Collections.emptyList();
		}

		Set<String> normalizedPaths = new HashSet<>();
		List<String> recentWorkspaces = new ArrayList<>();
		for (String workspace : paths) {
			if (workspace != null && !workspace.isEmpty()) {
				String[] splitPath = workspace.split(Pattern.quote(File.separator));
				String normalizedPath = Arrays.stream(splitPath).filter(s -> !s.isEmpty()).collect(Collectors.joining(File.separator));
				if (workspace.startsWith(File.separator)) {
					normalizedPath = File.separator + normalizedPath;
				}
				if (normalizedPaths.add(normalizedPath)) {
					recentWorkspaces.add(workspace);
				}
			}
		}
		return Collections.unmodifiableList(recentWorkspaces);
	}
}
