/*******************************************************************************
 * Copyright (c) 2003, 2026 IBM Corporation and others.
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
 *     Helmut J. Haigermoser -  Bug 359838 - The "Workspace Unavailable" error
 *     Lars Vogel <Lars.Vogel@gmail.com> - Bug 422954
 *     Christian Georgi (SAP) - Bug 423882 - Warn user if workspace is newer than IDE
 *     Andrey Loskutov <loskutov@gmx.de> - Bug 427393, 455162
 *     Patrik Suzzi <psuzzi@gmail.com> - Bug 514355
 *******************************************************************************/
package org.eclipse.ui.internal.ide.application;

import static org.eclipse.jface.util.Util.isValid;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.Callable;

import org.eclipse.core.runtime.IConfigurationElement;
import org.eclipse.core.runtime.IExecutableExtension;
import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.IProduct;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.OperationCanceledException;
import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.preferences.ConfigurationScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;
import org.eclipse.core.runtime.preferences.UserScope;
import org.eclipse.equinox.app.IApplication;
import org.eclipse.equinox.app.IApplicationContext;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.MessageDialogWithToggle;
import org.eclipse.jface.preference.IPersistentPreferenceStore;
import org.eclipse.jface.preference.ScopedPreferenceStore;
import org.eclipse.jface.window.Window;
import org.eclipse.osgi.service.datalocation.Location;
import org.eclipse.osgi.util.NLS;
import org.eclipse.swt.SWT;
import org.eclipse.swt.SWTError;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.layout.FillLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Link;
import org.eclipse.swt.widgets.Listener;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.ide.IWorkspaceLauncher;
import org.eclipse.ui.internal.Workbench;
import org.eclipse.ui.internal.WorkbenchPlugin;
import org.eclipse.ui.internal.WorkspaceLock;
import org.eclipse.ui.internal.ide.ChooseWorkspaceData;
import org.eclipse.ui.internal.ide.ChooseWorkspaceDialog;
import org.eclipse.ui.internal.ide.IDEInternalPreferences;
import org.eclipse.ui.internal.ide.IDEWorkbenchMessages;
import org.eclipse.ui.internal.ide.IDEWorkbenchPlugin;
import org.eclipse.ui.internal.ide.WorkspaceLauncherRegistry;
import org.osgi.framework.Bundle;
import org.osgi.framework.Version;

/**
 * The "main program" for the Eclipse IDE.
 *
 * @since 3.0
 */
public class IDEApplication implements IApplication, IExecutableExtension {

	/**
	 * The name of the folder containing metadata information for the workspace.
	 */
	public static final String METADATA_FOLDER = ".metadata"; //$NON-NLS-1$

	private static final String VERSION_FILENAME = "version.ini"; //$NON-NLS-1$

	private static final String DISPLAY_VAR = "DISPLAY"; //$NON-NLS-1$

	private static final String HOST_NAME_VAR = "HOSTNAME"; //$NON-NLS-1$


	private static final String USER_NAME = "user.name"; //$NON-NLS-1$

	private boolean isDark;
	private Listener darkThemeShowListener;

	// Use the branding plug-in of the platform feature since this is most likely
	// to change on an update of the IDE.
	private static final String WORKSPACE_CHECK_REFERENCE_BUNDLE_NAME = "org.eclipse.platform"; //$NON-NLS-1$
	private static final Version WORKSPACE_CHECK_REFERENCE_BUNDLE_VERSION;
	static {
		Bundle bundle = Platform.getBundle(WORKSPACE_CHECK_REFERENCE_BUNDLE_NAME);
		WORKSPACE_CHECK_REFERENCE_BUNDLE_VERSION = bundle != null ? bundle.getVersion() : null/*not installed*/;
	}

	private static final String WORKSPACE_CHECK_REFERENCE_BUNDLE_NAME_LEGACY = "org.eclipse.core.runtime"; //$NON-NLS-1$
	private static final String WORKSPACE_CHECK_LEGACY_VERSION_INCREMENTED = "2"; //$NON-NLS-1$   legacy version=1

	/**
	 * Return value when the user wants to retry loading the current workspace
	 */
	private static final int RETRY_LOAD = 0;

	/**
	 * Return value when the user wants to cancel launch since workspace already
	 * occupied
	 */
	private static final int CANCEL_LAUNCH = 2;
	private static final int CANCEL_LAUNCH_DEFAULT = -1;

	/**
	 * A special return code that will be recognized by the PDE launcher and used to
	 * show an error dialog if the workspace is locked.
	 */
	private static final Integer EXIT_WORKSPACE_LOCKED = Integer.valueOf(15);

	/**
	 * The ID of the application plug-in
	 */
	public static final String PLUGIN_ID = "org.eclipse.ui.ide.application"; //$NON-NLS-1$

	/**
	 * Creates a new IDE application.
	 */
	public IDEApplication() {
		// There is nothing to do for IDEApplication
	}

	@Override
	public Object start(IApplicationContext appContext) throws Exception {
		// Suspend the job manager to prevent background jobs from running. This
		// is done to reduce resource contention during startup.
		// The job manager will be resumed by the
		// IDEWorkbenchAdvisor.postStartup method.
		Job.getJobManager().suspend();

		Display display = createDisplay();

		initializeDefaultTheme(display);

		// processor must be created before we start event loop
		DelayedEventsProcessor processor = new DelayedEventsProcessor(display);

		try {

			// look and see if there's a splash shell we can parent off of
			Shell shell = WorkbenchPlugin.getSplashShell(display);
			if (shell != null) {
				// Set the taskbar title and icon for the splash shell. The title
				// is taken from the configured product; if no product is set, the
				// launcher's default title is kept.
				IProduct product = Platform.getProduct();
				if (product != null && product.getName() != null) {
					shell.setText(product.getName());
				}
				shell.setImages(Window.getDefaultImages());
			}

			Object instanceLocationCheck = checkInstanceLocation(shell, appContext.getArguments());
			if (instanceLocationCheck != null) {
				WorkbenchPlugin.unsetSplashShell(display);
				return instanceLocationCheck;
			}

			// Reset early dark theme styling before the workbench starts;
			// the ThemeEngine will apply the correct theme from here on.
			resetEarlyDarkTheme(display);

			// create the workbench with this advisor and run it until it exits
			// N.B. createWorkbench remembers the advisor, and also registers
			// the workbench globally so that all UI plug-ins can find it using
			// PlatformUI.getWorkbench() or AbstractUIPlugin.getWorkbench()
			int returnCode = PlatformUI.createAndRunWorkbench(display,
					new IDEWorkbenchAdvisor(processor));

			// the workbench doesn't support relaunch yet (bug 61809) so
			// for now restart is used, and exit data properties are checked
			// here to substitute in the relaunch return code if needed
			if (returnCode != PlatformUI.RETURN_RESTART) {
				return EXIT_OK;
			}

			// if the exit code property has been set to the relaunch code, then
			// return that code now, otherwise this is a normal restart
			return EXIT_RELAUNCH.equals(Integer.getInteger(Workbench.PROP_EXIT_CODE)) ? EXIT_RELAUNCH
					: EXIT_RESTART;
		} finally {
			if (display != null) {
				display.dispose();
			}
			Location instanceLoc = Platform.getInstanceLocation();
			if (instanceLoc != null) {
				instanceLoc.release();
			}
		}
	}

	/**
	 * Creates the display used by the application.
	 *
	 * @return the display used by the application
	 */
	protected Display createDisplay() {
		return PlatformUI.createDisplay();
	}

	@Override
	public void setInitializationData(IConfigurationElement config,
			String propertyName, Object data) {
		// There is nothing to do for IDEApplication
	}

	/**
	 * Returns <code>null</code> if a valid workspace has been selected or locked
	 * successfully, and an exit code otherwise. Prompts for and sets the workspace
	 * path if required.
	 *
	 * @param applicationArguments the command line arguments
	 * @return <code>null</code> if a valid instance location has been set and an
	 *         exit code otherwise
	 */
	@SuppressWarnings("rawtypes")
	protected Object checkInstanceLocation(Shell shell, Map applicationArguments) {
		// -data @none was specified but an ide requires workspace
		Location instanceLoc = Platform.getInstanceLocation();
		if (instanceLoc == null) {
			MessageDialog
					.openError(
							shell,
							IDEWorkbenchMessages.IDEApplication_workspaceMandatoryTitle,
							IDEWorkbenchMessages.IDEApplication_workspaceMandatoryMessage);
			return EXIT_OK;
		}

		boolean force = false;

		// -data "/valid/path", workspace already set
		if (instanceLoc.isSet()) {
			// make sure the meta data version is compatible (or the user has
			// chosen to overwrite it).
			ReturnCode result = checkValidWorkspace(shell, instanceLoc.getURL());
			if (result == ReturnCode.EXIT) {
				return EXIT_OK;
			}
			if (result == ReturnCode.VALID) {
				return lockExistingWorkspace(shell, instanceLoc, applicationArguments);
			}
			if (result == ReturnCode.INVALID) {
				// prompt the user for a different location
				force = true;
			}
		}

		// -data @noDefault or -data not specified => prompt and set
		// -data is specified but invalid according to checkValidWorkspace(): re-launch
		ChooseWorkspaceData launchData = new ChooseWorkspaceData(instanceLoc.getDefault());

		if (isValid(shell)) {
			// bug 455162, bug 427393: hide the splash if the workspace
			// prompt dialog should be opened
			if (shell.getVisible() && launchData.getShowDialog()) {
				shell.setVisible(false);
			}
		}

		return promptAndSetWorkspace(shell, instanceLoc, launchData, force);
	}

	/**
	 * Locks the already-set workspace, updates its metadata version and writes lock
	 * file.
	 *
	 * @param shell                the shell to use for any dialogs
	 * @param instanceLoc          the instance location of the workspace
	 * @param applicationArguments the command line arguments
	 * @return <code>null</code> if the workspace was locked successfully, or an
	 *         exit code if locking failed and the application should terminate
	 */
	@SuppressWarnings("rawtypes")
	protected Object lockExistingWorkspace(Shell shell, Location instanceLoc, Map applicationArguments) {
		// at this point its valid, so try to lock it and update the
		// metadata version information if successful
		try {
			if (lockWorkspace(instanceLoc, instanceLoc.getURL())) {
				return null;
			}

			// we failed to lock the workspace.
			// Two possibilities:
			// 1. directory is already in use
			// 2. directory could not be created
			File workspaceDirectory = new File(instanceLoc.getURL().getFile());
			boolean workspaceDirectoryExists = workspaceDirectory.exists();

			// In dev (PDE) launch mode let the launcher report the locked workspace.
			if (workspaceDirectoryExists && isDevLaunchMode(applicationArguments)) {
				return EXIT_WORKSPACE_LOCKED;
			}

			// If the directory exists and carries lock info, show it; otherwise
			// report that the workspace location could not be set.
			String lockInfo = workspaceDirectoryExists
					? WorkspaceLock.getWorkspaceLockDetails(instanceLoc.getURL())
					: null;
			hideSplash(shell);
			if (lockInfo != null) {
				WorkspaceLock.showWorkspaceLockedDialog(shell, workspaceDirectory.getAbsolutePath(), lockInfo);
			} else {
				MessageDialog.openError(shell,
						IDEWorkbenchMessages.IDEApplication_workspaceCannotBeSetTitle,
						IDEWorkbenchMessages.IDEApplication_workspaceCannotBeSetMessage);
			}
		} catch (IOException e) {
			hideSplash(shell);
			IDEWorkbenchPlugin.log("Could not obtain lock for workspace location", e); //$NON-NLS-1$
			MessageDialog.openError(
					shell,
					IDEWorkbenchMessages.InternalError,
					e.getMessage());
		}
		return EXIT_OK;
	}

	/**
	 * Locks the workspace, updates its metadata version and writes lock info file.
	 * <p>
	 * This is used both for a workspace given on the command line (the instance
	 * location is already set) and for a workspace selected by the user (the
	 * instance location is not yet set). In the latter case the location is set
	 * and locked in one step.
	 * </p>
	 * <p>
	 * Overriding implementations must leave an unset instance location unset if
	 * locking fails, so that the user can retry or choose another workspace.
	 * </p>
	 *
	 * @param instanceLoc  the instance location of the workspace
	 * @param workspaceUrl the workspace URL to set if the instance location is not
	 *                     set yet; ignored if it is already set
	 * @return <code>true</code> if the workspace was locked successfully, or
	 *         <code>false</code> if locking failed
	 * @throws IOException           if an error occurs while locking the workspace
	 * @throws IllegalStateException if the instance location cannot be set
	 */
	protected boolean lockWorkspace(Location instanceLoc, URL workspaceUrl) throws IOException {
		boolean locked = instanceLoc.isSet() ? instanceLoc.lock() : instanceLoc.set(workspaceUrl, true);
		if (locked) {
			writeWorkspaceMetadata(instanceLoc);
		}
		return locked;
	}

	/**
	 * Writes the workspace metadata, including the version and lock information.
	 *
	 * @param instanceLoc the instance location of the workspace
	 */
	protected void writeWorkspaceMetadata(Location instanceLoc) {
		writeWorkspaceVersion(instanceLoc);
		writeWsLockInfo(instanceLoc.getURL());
	}

	/**
	 * Repeatedly prompts the user for a workspace location until one is set, the
	 * user cancels, or a restart is required.
	 *
	 * @return <code>null</code> if a workspace was set successfully, or an exit
	 *         code otherwise
	 */
	private Object promptAndSetWorkspace(Shell shell, Location instanceLoc, ChooseWorkspaceData launchData,
			boolean force) {
		int returnValue = -1;
		URL workspaceUrl = null;
		while (true) {
			if (returnValue != RETRY_LOAD) {
				try {
					workspaceUrl = promptForWorkspace(shell, launchData, force);
				} catch (OperationCanceledException e) {
					// Chosen workspace location was not compatible, select default one
					launchData = new ChooseWorkspaceData(instanceLoc.getDefault());

					// Bug 551260: ignore 'use default location' setting on retries. If the user has
					// no opportunity to set another location it would only fail again and again and
					// again.
					force = true;
					continue;
				}
			}
			if (workspaceUrl == null) {
				return EXIT_OK;
			}

			// if there is an error with the first selection, then force the
			// dialog to open to give the user a chance to correct
			force = true;

			try {
				if (instanceLoc.isSet()) {
					// restart with new location
					Object workbenchExitCode = Workbench.setRestartArguments(workspaceUrl.getFile());
					// "null" workbenchExitCode indicates an error: application is running in
					// development mode and doesn't support restart.
					if (workbenchExitCode == null) {
						// No error to show, it was shown in Workbench.setRestartArguments() already.
						// Just exit.
						return EXIT_OK;
					}
					return workbenchExitCode;
				}

				// the operation will fail if the url is not a valid
				// instance data area, so other checking is unneeded
				if (lockWorkspace(instanceLoc, workspaceUrl)) {
					launchData.writePersistedData();
					return null;
				}
			} catch (IOException | IllegalStateException e) {
				MessageDialog
						.openError(
								shell,
								IDEWorkbenchMessages.IDEApplication_workspaceCannotBeSetTitle,
								IDEWorkbenchMessages.IDEApplication_workspaceCannotBeSetMessage);
			}

			// by this point it has been determined that the workspace is
			// already in use -- force the user to choose again
			returnValue = openWorkspaceInUseDialog(workspaceUrl);

			if (returnValue == CANCEL_LAUNCH || returnValue == CANCEL_LAUNCH_DEFAULT) {
				return EXIT_OK;
			}

			// Remember the locked workspace as recent workspace
			launchData.writePersistedData();
		}
	}

	/**
	 * Opens the "workspace in use" dialog and returns the index of the button the
	 * user selected.
	 *
	 * @param workspaceUrl the URL of the workspace that is in use
	 */
	protected int openWorkspaceInUseDialog(URL workspaceUrl) {
		String lockInfo = WorkspaceLock.getWorkspaceLockDetails(workspaceUrl);

		MessageDialog dialog = new MessageDialog(null, IDEWorkbenchMessages.IDEApplication_workspaceInUseTitle,
				null, NLS.bind(IDEWorkbenchMessages.IDEApplication_workspaceInUseMessage, workspaceUrl.getFile()),
				MessageDialog.ERROR, 2, IDEWorkbenchMessages.IDEApplication_workspaceInUse_Retry,
				IDEWorkbenchMessages.IDEApplication_workspaceInUse_Choose,
				IDEWorkbenchMessages.IDEApplication_workspaceInUse_Cancel) {
			@Override
			protected Control createCustomArea(Composite parent) {
				if (lockInfo == null || lockInfo.isBlank()) {
					return null;
				}

				Composite container = new Composite(parent, SWT.NONE);
				container.setLayout(new FillLayout());

				Label multiLineText = new Label(container, SWT.NONE);
				multiLineText.setText(NLS.bind(IDEWorkbenchMessages.IDEApplication_Ws_Lock_Owner_Message, lockInfo));

				return container;
			}
		};
		return dialog.open();
	}

	/**
	 * Write lock owner details onto workspace lock file. Data includes user, host,
	 * display and current java process id.
	 */
	protected void writeWsLockInfo(URL workspaceUrl) {
		Properties props = new Properties();

		String user = System.getProperty(USER_NAME);
		if (user != null) {
			props.setProperty(WorkspaceLock.USER, user);
		}
		String host = getHostName();
		if (host != null) {
			props.setProperty(WorkspaceLock.HOST, host);
		}
		String display = getDisplay();
		if (display != null) {
			props.setProperty(WorkspaceLock.DISPLAY, display);
		}
		String pid = getProcessId();
		if (pid != null) {
			props.setProperty(WorkspaceLock.PROCESS_ID, pid);
		}

		if (props.isEmpty()) {
			return;
		}

		try (OutputStream output = Files.newOutputStream(createLockInfoFile(workspaceUrl))) {
			props.store(output, null);
		} catch (Exception e) {
			IDEWorkbenchPlugin.log("Could not write lock info file", e); //$NON-NLS-1$
		}
	}

	private String getDisplay() {
		String displayEnv = null;
		try {
			displayEnv = System.getenv(DISPLAY_VAR);
		} catch (Exception e) {
			IDEWorkbenchPlugin.log("Failed to read DISPLAY variable.", e); //$NON-NLS-1$
		}
		return displayEnv;
	}

	private String getProcessId() {
		Long pid = null;
		try {
			pid = ProcessHandle.current().pid();
		} catch (Exception e) {
			IDEWorkbenchPlugin.log("Failed to read Java process id.", e); //$NON-NLS-1$
		}
		return pid != null ? pid.toString() : null;
	}

	private String getHostName() {
		String hostName = null;

		// Try fast approach first. Some OS(Like Linux) has HOSTNAME environment
		// variable set.
		try {
			hostName = System.getenv(HOST_NAME_VAR);
			if (hostName != null && !hostName.isEmpty()) {
				return hostName;
			}
		} catch (Exception e) {
			// Ignore here because we will try another method in the next step.
		}

		try {
			hostName = InetAddress.getLocalHost().getHostName();
		} catch (Exception e) {
			IDEWorkbenchPlugin.log("Failed to read host name.", e); //$NON-NLS-1$
		}
		return hostName;
	}

	/**
	 * Creates the .lock_info file if it does not exist.
	 *
	 * @param workspaceUrl
	 * @return .lock_info file.
	 */
	private static Path createLockInfoFile(URL workspaceUrl) throws Exception {
		Path lockInfoFile = WorkspaceLock.getLockInfoFile(workspaceUrl);
		if (!Files.exists(lockInfoFile)) {
			Files.createFile(lockInfoFile);
		}
		return lockInfoFile;
	}

	@SuppressWarnings("rawtypes")
	private static boolean isDevLaunchMode(Map args) {
		// see org.eclipse.pde.internal.core.PluginPathFinder.isDevLaunchMode()
		if (Boolean.getBoolean("eclipse.pde.launch")) { //$NON-NLS-1$
			return true;
		}
		return args.containsKey("-pdelaunch"); //$NON-NLS-1$
	}

	/**
	 * Open a workspace selection dialog on the argument shell, populating the
	 * argument data with the user's selection. Perform first level validation
	 * on the selection by comparing the version information. This method does
	 * not examine the runtime state (e.g., is the workspace already locked?).
	 *
	 * @param force
	 *            setting to true makes the dialog open regardless of the
	 *            showDialog value
	 * @return An URL storing the selected workspace or null if the user has
	 *         canceled the launch operation.
	 */
	private URL promptForWorkspace(Shell shell, ChooseWorkspaceData launchData,
			boolean force) {
		URL url = null;

		do {
			showChooseWorkspaceDialog(shell, launchData, force);

			String instancePath = launchData.getSelection();
			if (instancePath == null) {
				return null;
			}

			// the dialog is not forced on the first iteration, but is on every
			// subsequent one -- if there was an error then the user needs to be
			// allowed to fix it
			force = true;

			// 70576: don't accept empty input
			if (instancePath.length() <= 0) {
				MessageDialog
				.openError(
						shell,
						IDEWorkbenchMessages.IDEApplication_workspaceEmptyTitle,
						IDEWorkbenchMessages.IDEApplication_workspaceEmptyMessage);
				continue;
			}

			// create the workspace if it does not already exist
			File workspace = new File(instancePath);
			if (!workspace.exists()) {
				workspace.mkdir();
			}

			try {
				// Don't use File.toURL() since it adds a leading slash that Platform does not
				// handle properly.  See bug 54081 for more details.
				String path = workspace.getAbsolutePath().replace(
						File.separatorChar, '/');
				url = new URL("file", null, path); //$NON-NLS-1$
			} catch (MalformedURLException e) {
				MessageDialog
						.openError(
								shell,
								IDEWorkbenchMessages.IDEApplication_workspaceInvalidTitle,
								IDEWorkbenchMessages.IDEApplication_workspaceInvalidMessage);
				continue;
			}
			ReturnCode result = checkValidWorkspace(shell, url);
			if (result == ReturnCode.INVALID) {
				throw new OperationCanceledException("Invalid workspace location: " + url); //$NON-NLS-1$
			}
			if (result == ReturnCode.EXIT) {
				return null;
			}
			return url;
		} while (true);
	}

	/**
	 * Show the choose workspace dialog to the user (if needed).
	 * @param shell      the parent shell for this dialog
	 * @param launchData the launch data from past launches
	 * @param force      true if the dialog should be opened regardless of the value
	 *                   of the show dialog checkbox
	 */
	protected void showChooseWorkspaceDialog(Shell shell, ChooseWorkspaceData launchData, boolean force) {
		promptForWorkspace(shell, launchData, force, WorkspaceLauncherRegistry::createConfiguredLauncher);
	}

	/**
	 * Prompts with the launcher from the given factory, or with the classic dialog
	 * if there is none or it fails.
	 */
	void promptForWorkspace(Shell shell, ChooseWorkspaceData launchData, boolean force,
			Callable<IWorkspaceLauncher> launcherFactory) {
		try {
			IWorkspaceLauncher launcher = launcherFactory.call();
			if (launcher != null) {
				if (!launcher.prompt(shell, launchData, force)) {
					launchData.workspaceSelected(null);
				}
				return;
			}
		} catch (Exception | LinkageError | SWTError e) {
			IDEWorkbenchPlugin.log("Failed to open the workspace launcher; using the default workspace selection dialog.", e); //$NON-NLS-1$
			launchData.workspaceSelected(null);
		}
		openClassicChooseWorkspaceDialog(shell, launchData, force);
	}

	void openClassicChooseWorkspaceDialog(Shell shell, ChooseWorkspaceData launchData, boolean force) {
		new ChooseWorkspaceDialog(shell, launchData, false, true) {
			@Override
			protected Shell getParentShell() {
				// Bug 429308: Make workspace selection dialog visible
				// in the task manager of the OS
				return null;
			}

			@Override
			protected Control createContents(Composite parent) {
				Control contents = super.createContents(parent);
				if (isDark) {
					applyDarkStyles(getShell());
				}
				return contents;
			}
		}.prompt(force);
	}

	/**
	 * Result of the {@link IDEApplication#checkValidWorkspace(Shell, URL)}
	 * operation
	 */
	public enum ReturnCode {
		/** valid workspace */
		VALID,
		/** invalid workspace */
		INVALID,
		/** exit application */
		EXIT
	}

	/**
	 * Return true if the argument directory is ok to use as a workspace and false
	 * otherwise. A version check will be performed, and a confirmation box may be
	 * displayed on the argument shell if an older version is detected.
	 *
	 * @return {@link ReturnCode#VALID} if the argument URL is ok to use as a
	 *         workspace, {@link ReturnCode#INVALID} otherwise or
	 *         {@link ReturnCode#EXIT} to exit application.
	 */
	protected ReturnCode checkValidWorkspace(Shell shell, URL url) {
		// a null url is not a valid workspace
		if (url == null) {
			return ReturnCode.INVALID;
		}

		if (WORKSPACE_CHECK_REFERENCE_BUNDLE_VERSION == null) {
			// no reference bundle installed, no check possible
			return ReturnCode.VALID;
		}

		int versionCompareResult = compareWorkspaceAndIdeVersions(url);

		// equality test is required since any version difference (newer
		// or older) may result in data being trampled
		if (versionCompareResult == 0) {
			return ReturnCode.VALID;
		}

		// At this point workspace has been detected to be from a version
		// other than the current ide version -- find out if the user wants
		// to use it anyhow.
		int severity;
		String title;
		String message;
		if (versionCompareResult < 0) {
			// Workspace < IDE. Update must be possible without issues,
			// so only inform user about it.
			severity = MessageDialog.INFORMATION;
			title = IDEWorkbenchMessages.IDEApplication_versionTitle_olderWorkspace;
			message = NLS.bind(IDEWorkbenchMessages.IDEApplication_versionMessage_olderWorkspace, url.getFile());
		} else {
			// Workspace > IDE. It must have been opened with a newer IDE version.
			// Downgrade might be problematic, so warn user about it.
			severity = MessageDialog.WARNING;
			title = IDEWorkbenchMessages.IDEApplication_versionTitle_newerWorkspace;
			message = NLS.bind(IDEWorkbenchMessages.IDEApplication_versionMessage_newerWorkspace, url.getFile());
		}

		IPersistentPreferenceStore prefStore = new ScopedPreferenceStore(ConfigurationScope.INSTANCE, IDEWorkbenchPlugin.IDE_WORKBENCH);
		boolean keepOnWarning = prefStore.getBoolean(IDEInternalPreferences.WARN_ABOUT_WORKSPACE_INCOMPATIBILITY);
		if (keepOnWarning) {
			LinkedHashMap<String, Integer> buttonLabelToId = new LinkedHashMap<>();
			buttonLabelToId.put(IDEWorkbenchMessages.IDEApplication_version_continue, IDialogConstants.YES_ID);
			buttonLabelToId.put(IDEWorkbenchMessages.IDEApplication_version_switch, IDialogConstants.RETRY_ID);
			buttonLabelToId.put(IDEWorkbenchMessages.IDEApplication_version_exit, IDialogConstants.CLOSE_ID);
			MessageDialogWithToggle dialog = new MessageDialogWithToggle(shell, title, null, message, severity,
					buttonLabelToId, 0, IDEWorkbenchMessages.IDEApplication_version_doNotWarnAgain, false) {
				@Override
				protected Shell getParentShell() {
					// Bug 429308: Make workspace selection dialog visible
					// in the task manager of the OS
					return null;
				}

				@Override
				protected Control createContents(Composite parent) {
					Control contents = super.createContents(parent);
					if (isDark) {
						applyDarkStyles(getShell());
					}
					return contents;
				}
			};
			// hide splash if any
			hideSplash(shell);

			int returnCode = dialog.open();
			if (returnCode == IDialogConstants.RETRY_ID || returnCode == SWT.DEFAULT) {
				return ReturnCode.INVALID;
			}
			if (returnCode == IDialogConstants.CLOSE_ID) {
				return ReturnCode.EXIT;
			}
			keepOnWarning = !dialog.getToggleState();
			try {
				prefStore.setValue(IDEInternalPreferences.WARN_ABOUT_WORKSPACE_INCOMPATIBILITY, keepOnWarning);
				prefStore.save();
			} catch (IOException e) {
				IDEWorkbenchPlugin.log("Error writing to configuration preferences", //$NON-NLS-1$
					new Status(IStatus.ERROR, IDEWorkbenchPlugin.IDE_WORKBENCH, e.getMessage(), e));
			}
		}
		return ReturnCode.VALID;
	}

	protected void hideSplash(Shell shell) {
		if (isValid(shell)) {
			shell.setVisible(false);
		}
	}

	/**
	 * Compares the version of the workspace with the specified URL, to the version
	 * of the running IDE.
	 *
	 * @param url The URL of the workspace.
	 *
	 * @return
	 *         <ul>
	 *         <li>A negative integer if the workspace has a version less than that
	 *         of the IDE.</li>
	 *         <li>A positive integer if the workspace has a version greater than that
	 *         of the IDE.</li>
	 *         <li>{@code 0} if the workspace has a version equal to the IDE, or if the
	 *         workspace has no version at all.</li>
	 *         </ul>
	 */
	protected int compareWorkspaceAndIdeVersions(URL url) {
		Version version = readWorkspaceVersion(url);
		// if the version could not be read, then there is not any existing
		// workspace data to trample, e.g., perhaps its a new directory that
		// is just starting to be used as a workspace
		if (version == null) {
			return 0;
		}

		final Version ide_version = toMajorMinorVersion(WORKSPACE_CHECK_REFERENCE_BUNDLE_VERSION);
		Version workspace_version = toMajorMinorVersion(version);
		return workspace_version.compareTo(ide_version);
	}

	/**
	 * @return Look at the argument URL for the workspace's version information.
	 *         Return that version if found and null otherwise.
	 */
	protected static Version readWorkspaceVersion(URL workspace) {
		File versionFile = getVersionFile(workspace, false);
		if (versionFile == null || !versionFile.exists()) {
			return null;
		}

		try {
			// Although the version file is not spec'ed to be a Java properties
			// file, it happens to follow the same format currently, so using
			// Properties to read it is convenient.
			Properties props = new Properties();
			try (FileInputStream is = new FileInputStream(versionFile)) {
				props.load(is);
			}

			String versionString = props.getProperty(WORKSPACE_CHECK_REFERENCE_BUNDLE_NAME);
			if (versionString != null) {
				return Version.parseVersion(versionString);
			}
			versionString= props.getProperty(WORKSPACE_CHECK_REFERENCE_BUNDLE_NAME_LEGACY);
			if (versionString != null) {
				return Version.parseVersion(versionString);
			}
			return null;
		} catch (IOException e) {
			IDEWorkbenchPlugin.log("Could not read version file " + versionFile, new Status( //$NON-NLS-1$
					IStatus.ERROR, IDEWorkbenchPlugin.IDE_WORKBENCH,
					IStatus.ERROR,
					e.getMessage() == null ? "" : e.getMessage(), //$NON-NLS-1$
					e));
			return null;
		} catch (IllegalArgumentException e) {
			IDEWorkbenchPlugin.log("Could not parse version in " + versionFile, new Status( //$NON-NLS-1$
					IStatus.ERROR, IDEWorkbenchPlugin.IDE_WORKBENCH,
					IStatus.ERROR,
					e.getMessage() == null ? "" : e.getMessage(), //$NON-NLS-1$
					e));
			return null;
		}
	}

	/**
	 * Write the version of the metadata into a known file overwriting any existing
	 * file contents. Writing the version file isn't really crucial, so the function
	 * is silent about failure
	 *
	 * @param instanceLoc the instance location of the workspace
	 */
	protected void writeWorkspaceVersion(Location instanceLoc) {
		if (WORKSPACE_CHECK_REFERENCE_BUNDLE_VERSION == null) {
			// no reference bundle installed, no check possible
			return;
		}

		if (instanceLoc.isReadOnly()) {
			return;
		}

		File versionFile = getVersionFile(instanceLoc.getURL(), true);
		if (versionFile == null) {
			return;
		}

		Properties props = new Properties();

		// write new property
		props.setProperty(WORKSPACE_CHECK_REFERENCE_BUNDLE_NAME, WORKSPACE_CHECK_REFERENCE_BUNDLE_VERSION.toString());

		// write legacy property with an incremented version,
		// so that pre-4.4 IDEs will also warn about the workspace
		props.setProperty(WORKSPACE_CHECK_REFERENCE_BUNDLE_NAME_LEGACY, WORKSPACE_CHECK_LEGACY_VERSION_INCREMENTED);

		try (OutputStream output = new FileOutputStream(versionFile)) {
			props.store(output, null);
		} catch (IOException e) {
			ILog.of(IDEApplication.class).error("Could not write version file", e); //$NON-NLS-1$
		}
	}

	/**
	 * The version file is stored in the metadata area of the workspace. This
	 * method returns an URL to the file or null if the directory or file does
	 * not exist (and the create parameter is false).
	 *
	 * @param create
	 *            If the directory and file does not exist this parameter
	 *            controls whether it will be created.
	 * @return An url to the file or null if the version file does not exist or
	 *         could not be created.
	 */
	protected static File getVersionFile(URL workspaceUrl, boolean create) {
		if (workspaceUrl == null) {
			return null;
		}

		try {
			// make sure the directory exists
			File metaDir = new File(workspaceUrl.getPath(), METADATA_FOLDER);
			if (!metaDir.exists() && (!create || !metaDir.mkdir())) {
				return null;
			}

			// make sure the file exists
			File versionFile = new File(metaDir, VERSION_FILENAME);
			if (!versionFile.exists()
					&& (!create || !versionFile.createNewFile())) {
				return null;
			}

			return versionFile;
		} catch (IOException e) {
			// cannot log because instance area has not been set
			return null;
		}
	}

	/**
	 * @return the major and minor parts of the given version
	 */
	protected static Version toMajorMinorVersion(Version version) {
		return new Version(version.getMajor(), version.getMinor(), 0);
	}

	protected void initializeDefaultTheme(Display display) {
		IEclipsePreferences themeNode = UserScope.INSTANCE.getNode("org.eclipse.e4.ui.css.swt.theme"); //$NON-NLS-1$
		String productOrAppId = getProductOrApplicationId();
		IEclipsePreferences scopedNode = productOrAppId != null ? (IEclipsePreferences) themeNode.node(productOrAppId)
				: themeNode;
		String defaultThemeId = scopedNode.get("themeid", null); //$NON-NLS-1$
		// preferences written before themes declared their appearance only carry the id
		isDark = defaultThemeId != null
				&& scopedNode.getBoolean("themeIsDark." + defaultThemeId, defaultThemeId.contains("dark")); //$NON-NLS-1$ //$NON-NLS-2$
		if (isDark) {
			display.setDarkThemePreferred(true);
			darkThemeShowListener = event -> {
				if (event.widget instanceof Shell shell) {
					applyDarkStyles(shell);
					// Re-apply after the current event to cover popup shells (e.g. content
					// proposal) whose content is populated after the SWT.Show event fires.
					display.asyncExec(() -> {
						if (!shell.isDisposed()) {
							applyDarkStyles(shell);
						}
					});
				}
			};
			display.addFilter(SWT.Show, darkThemeShowListener);
		}
	}

	/**
	 * Removes the early dark theme styling applied for the workspace selection
	 * dialog. Must be called before the workbench starts so the ThemeEngine can
	 * manage the theme without interference.
	 */
	protected void resetEarlyDarkTheme(Display display) {
		if (darkThemeShowListener != null) {
			display.removeFilter(SWT.Show, darkThemeShowListener);
			darkThemeShowListener = null;
		}
		if (isDark) {
			display.setDarkThemePreferred(false);
		}
	}

	/**
	 * Returns the product ID if a product is configured, otherwise falls back to
	 * the application ID from the system property. Returns {@code null} if neither
	 * is available.
	 */
	private static String getProductOrApplicationId() {
		IProduct product = Platform.getProduct();
		if (product != null) {
			return product.getId();
		}
		return System.getProperty("eclipse.application"); //$NON-NLS-1$
	}

	private void applyDarkStyles(Shell shell) {
		Color bg = new Color(72, 72, 76); // #48484c
		Color fg = new Color(238, 238, 238); // #eeeeee
		Color linkColor = new Color(111, 197, 238); // #6FC5EE
		shell.setBackground(bg);
		shell.setForeground(fg);
		applyStylesRecursive(shell, bg, fg, linkColor);
	}

	private void applyStylesRecursive(Control control, Color bg, Color fg, Color linkColor) {
		if (control instanceof Button button) {
			// On Windows, check buttons need an explicit background; otherwise they
			// appear white because the parent background is not inherited.
			if (Platform.OS_WIN32.equals(Platform.getOS()) && (button.getStyle() & SWT.CHECK) != 0) {
				button.setBackground(bg);
			}
			// Leave other buttons unstyled so the native dark appearance is used
			return;
		}
		control.setBackground(bg);
		if (control instanceof Link link) {
			link.setLinkForeground(linkColor);
		} else {
			control.setForeground(fg);

		}

		if (control instanceof Composite composite) {
			for (Control child : composite.getChildren()) {
				applyStylesRecursive(child, bg, fg, linkColor);
			}
		}
	}

	@Override
	public void stop() {
		final IWorkbench workbench = PlatformUI.getWorkbench();
		if (workbench == null) {
			return;
		}
		final Display display = workbench.getDisplay();
		display.syncExec(() -> {
			if (!display.isDisposed()) {
				workbench.close();
			}
		});
	}
}