/**
 * Copyright (c) 2010, 2018 IBM Corporation and others.
 *
 *  This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License 2.0
 * which accompanies this distribution, and is available at
 * https://www.eclipse.org/legal/epl-2.0/
 * SPDX-License-Identifier: EPL-2.0
 *
 * Contributors:
 *      IBM Corporation - initial API and implementation
 *      vogella GmbH - ongoing maintenance
 */
package org.eclipse.e4.ui.model.application;

import org.eclipse.e4.ui.model.application.ui.MUILabel;

/**
 * <!-- begin-user-doc -->
 * A representation of the model object '<em><b>Preference Page Descriptor</b></em>'.
 * <!-- end-user-doc -->
 *
 * <!-- begin-model-doc -->
 * <p>
 * An MPreferencePageDescriptor describes a preference page that is contributed to the preferences
 * of the application. The page is created through injection from the contribution URI when it is needed.
 * The model does not prescribe the type of the page, as it is independent of the UI toolkit. The type
 * depends on the part of the application that shows the preferences, for example the Eclipse workbench
 * expects an org.eclipse.jface.preference.IPreferencePage.
 * </p>
 * @since 2.5
 * <!-- end-model-doc -->
 *
 * <p>
 * The following features are supported:
 * </p>
 * <ul>
 *   <li>{@link org.eclipse.e4.ui.model.application.MPreferencePageDescriptor#getCategory <em>Category</em>}</li>
 * </ul>
 *
 * @model
 * @generated
 */
public interface MPreferencePageDescriptor extends MContribution, MUILabel {
	/**
	 * Returns the value of the '<em><b>Category</b></em>' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * <!-- begin-model-doc -->
	 * <p>
	 * The id of the parent preference page this page is shown below, or a '/' separated path of ids.
	 * If it is not set, the page is shown on the top level.
	 * </p>
	 * @since 2.5
	 * <!-- end-model-doc -->
	 * @return the value of the '<em>Category</em>' attribute.
	 * @see #setCategory(String)
	 * @model
	 * @generated
	 */
	String getCategory();

	/**
	 * Sets the value of the '{@link org.eclipse.e4.ui.model.application.MPreferencePageDescriptor#getCategory <em>Category</em>}' attribute.
	 * <!-- begin-user-doc -->
	 * <!-- end-user-doc -->
	 * @param value the new value of the '<em>Category</em>' attribute.
	 * @see #getCategory()
	 * @since 2.5
	 * @generated
	 */
	void setCategory(String value);

} // MPreferencePageDescriptor
