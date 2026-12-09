/*******************************************************************************
 * Copyright (c) 2023 Vector Informatik GmbH and others.
 *
 * This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 *
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *     Vector Informatik GmbH - initial API and implementation
 *******************************************************************************/
package org.eclipse.ui.internal.findandreplace;

import java.util.function.Consumer;

import org.eclipse.jface.text.IFindReplaceTarget;

import org.eclipse.ui.internal.findandreplace.status.IFindReplaceStatus;

/**
 * Implements a generalized logic operator for in-file Find/Replace-Operations.
 * Requires a target that inherits from {@link IFindReplaceTarget} to operate.
 * Allows enabling or disabling different {@link SearchOptions} which will be
 * applied to subsequent operations.
 */
public interface IFindReplaceLogic {

	/**
	 * Sets the string to be used for searching in find and replace operations. If
	 * {@link SearchOptions#INCREMENTAL} is available and active, it is searched
	 * for starting from the incremental base location, which can be reset using
	 * {@link #resetIncrementalBaseLocation()}, and an empty find string restores
	 * the selection to that location.
	 *
	 * @param findString the find string to use, must not be null
	 * @return the status of the incremental search, which is unsuccessful if the
	 *         find string was not found or is no valid regular expression
	 */
	public IFindReplaceStatus setFindStringAndSearchIncrementally(String findString);

	/**
	 * Sets the string to be used as a replacement in replace operations.
	 *
	 * @param replaceString the replace string to use, must not be null
	 */
	public void setReplaceString(String replaceString);

	/**
	 * Activate a search option
	 *
	 * @param searchOption option
	 */
	public void activate(SearchOptions searchOption);

	/**
	 * Deactivate a search option
	 *
	 * @param searchOption option
	 */
	public void deactivate(SearchOptions searchOption);

	/**
	 * Toggles a search option
	 *
	 * @param searchOption option
	 */
	public void toggle(SearchOptions searchOption);

	/**
	 * Registers a listener that is notified whenever the given search option is
	 * activated or deactivated. The listener is called with {@code true} when the
	 * option becomes active and {@code false} when it becomes inactive.
	 *
	 * <p>
	 * Listeners are only notified when the state actually changes — repeated calls
	 * to {@link #activate} or {@link #deactivate} for an already-active/inactive
	 * option do not trigger a notification.
	 * </p>
	 *
	 * @param option   the search option to observe
	 * @param listener the listener to register
	 */
	public void addSearchOptionActivationChangedListener(SearchOptions option, Consumer<Boolean> listener);

	/**
	 * Registers a listener that is notified whenever the availability of the given
	 * search option changes. The listener is called with {@code true} when the
	 * option becomes available and {@code false} when it becomes unavailable.
	 *
	 * <p>
	 * Availability is determined by {@link #isAvailable(SearchOptions)} and depends
	 * on the state of the target and the compatibility of active options (e.g.
	 * {@link SearchOptions#WHOLE_WORD} is unavailable when
	 * {@link SearchOptions#REGEX} is active or the search string is not a single
	 * word). Listeners are only notified when availability actually changes.
	 * </p>
	 *
	 * @param option   the search option to observe
	 * @param listener the listener to register
	 */
	public void addSearchOptionAvailabilityChangedListener(SearchOptions option, Consumer<Boolean> listener);

	/**
	 * @param searchOption option
	 * @return whether the option is active
	 */
	public boolean isActive(SearchOptions searchOption);

	/**
	 * Returns whether the given search options is currently available. This
	 * includes validation of whether the target supports a specific option (such as
	 * {@link SearchOptions#REGEX}) and the compatibility of search options (such as
	 * {@link SearchOptions#INCREMENTAL} not being available when
	 * {@link SearchOptions#REGEX} is active).
	 *
	 * @param searchOption the search option to check for availability
	 *
	 * @return whether the search option is currently available
	 */
	public boolean isAvailable(SearchOptions searchOption);

	/**
	 * Returns whether the given search options is currently available and active.
	 * Combines {@link #isActive(SearchOptions)} and
	 * {@link #isAvailable(SearchOptions)}.
	 *
	 * @param searchOption the search option to check
	 * @return whether the search option is currently available and active
	 */
	public boolean isAvailableAndActive(SearchOptions searchOption);

	/**
	 * Replaces all occurrences of the current find string with the replace string.
	 *
	 * @return the status of the operation, e.g., the number of replacements
	 */
	public IFindReplaceStatus performReplaceAll();

	/**
	 * Selects all occurrences of the current find string.
	 *
	 * @return the status of the operation, e.g., the number of selected
	 *         occurrences
	 */
	public IFindReplaceStatus performSelectAll();

	/**
	 * Locates the current find string in the target, starting from the current
	 * selection, and selects it. Afterwards, the incremental base location is
	 * reset (see {@link #resetIncrementalBaseLocation()}). If the find string is
	 * empty, no search is performed and, if {@link SearchOptions#INCREMENTAL} is
	 * available and active, the selection is restored to the incremental base
	 * location.
	 *
	 * @return the status of the search, which is unsuccessful if the find string
	 *         was not found or is no valid regular expression
	 */
	public IFindReplaceStatus performSearch();

	/**
	 * Searches for the current find string starting at the given offset and using
	 * the specified search directives. If a string has been found it is selected
	 * and its start offset is returned.
	 *
	 * @param offset     the offset at which searching starts
	 * @return the position of the specified string, or -1 if the string has not
	 *         been found
	 */
	public int findAndSelect(int offset);

	/**
	 * Replaces the current selection if it is an occurrence of the find string, or
	 * otherwise searches for the next occurrence and replaces it.
	 *
	 * @return a successful status if a replacement has been performed, which is
	 *         the status of the search for the occurrence if one was necessary,
	 *         or otherwise an unsuccessful status explaining why no replacement
	 *         has been performed
	 */
	public IFindReplaceStatus performSelectAndReplace();

	/**
	 * Updates the target on which to perform Find/Replace-operations on.
	 *
	 * @param newTarget     the new target for the FindReplaceLogic
	 * @param canEditTarget whether the target is editable - and thus eligible for
	 *                      replacing. Used, for example, for targets containing
	 *                      read-only-files, where the target is an editable
	 *                      component but the file should not be edited.
	 */
	public void updateTarget(IFindReplaceTarget newTarget, boolean canEditTarget);

	/**
	 * dispose of the FindReplaceLogic, ends the Find/Replace-Session in the
	 * FindReplaceTarget.
	 */
	public void dispose();

	/*
	 * @return the Target that FindReplaceLogic operates on
	 */
	public IFindReplaceTarget getTarget();

	/**
	 * Initializes the anchor used as the starting point for incremental searching.
	 * Subsequent incremental searches will start from the first letter of the
	 * currently selected range in the FindReplaceTarget.
	 *
	 * <p>
	 * The "current selection" refers to the range of text that is currently
	 * highlighted or selected within the FindReplaceTarget. This selection can be
	 * either a single position (if no range is selected) or a range of text.
	 *
	 * <p>
	 * When handling range selections:
	 * <ul>
	 * <li>Forward search operations will use the beginning of the selection as the
	 * starting point.</li>
	 * <li>Backward search operations will use the end of the selection as the
	 * starting point.</li>
	 * </ul>
	 */
	void resetIncrementalBaseLocation();

}