/*******************************************************************************
 * Copyright (c) 2004, 2017 IBM Corporation and others.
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
 *******************************************************************************/
package org.eclipse.ui.tests.decorators;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.Collection;

import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.ui.internal.WorkbenchPlugin;
import org.eclipse.ui.internal.decorators.DecoratorDefinition;
import org.eclipse.ui.internal.decorators.DecoratorManager;
import org.eclipse.ui.tests.harness.util.UITestUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/**
 * @version 	1.0
 */
public class ExceptionDecoratorTestCase extends DecoratorEnablementTestCase {
	private final Collection<DecoratorDefinition> problemDecorators = new ArrayList<>();

	private DecoratorDefinition light;

	@Override
	protected String getTestDecoratorId() {
		return "org.eclipse.ui.tests.decorators.lightweightdecorator";
	}

	@BeforeEach
	public void setUpAdditionalDecorators() throws Exception {
		//reset the static fields so that the decorators will fail
		HeavyNullImageDecorator.fail = true;
		HeavyNullTextDecorator.fail = true;
		NullImageDecorator.fail = true;
		DecoratorDefinition[] definitions = WorkbenchPlugin.getDefault()
				.getDecoratorManager().getAllDecoratorDefinitions();
		for (DecoratorDefinition definition2 : definitions) {
			String id = definition2.getId();
			if (id.equals("org.eclipse.ui.tests.heavyNullImageDecorator")
					|| id.equals("org.eclipse.ui.tests.heavyNullTextDecorator")) {
				definition2.setEnabled(true);
				problemDecorators.add(definition2);
			}

			//Do not cache the light one - the disabling issues
			//still need to be worked out.
			if (id.equals("org.eclipse.ui.tests.lightNullImageDecorator")) {
				definition2.setEnabled(true);
				light = definition2;
			}
		}
	}

	@AfterEach
	public void tearDown() throws Exception {
		try {
			// Failing decorators are only disabled once decoration has run
			UITestUtil.processEventsUntil(
					() -> Job.getJobManager().find(DecoratorManager.FAMILY_DECORATE).length == 0
							&& problemDecorators.stream().noneMatch(DecoratorDefinition::isEnabled),
					10_000);

			for (DecoratorDefinition next : problemDecorators) {
				assertFalse(next.isEnabled(), "Enabled " + next.getName());
			}
		} finally {
			HeavyNullImageDecorator.fail = false;
			HeavyNullTextDecorator.fail = false;
			NullImageDecorator.fail = false;
			for (DecoratorDefinition next : problemDecorators) {
				next.setEnabled(false);
			}
			if (light != null) {
				light.setEnabled(false);
			}
		}
	}
}
