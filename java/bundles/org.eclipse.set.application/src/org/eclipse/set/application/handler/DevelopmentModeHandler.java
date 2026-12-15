/**
 * Copyright (c) 2026 DB InfraGO AG and others
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 * 
 */
package org.eclipse.set.application.handler;

import java.util.List;

import org.eclipse.e4.core.di.annotations.Execute;
import org.eclipse.e4.core.services.events.IEventBroker;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.set.basis.constants.Events;
import org.eclipse.set.core.services.part.ToolboxPartService;
import org.eclipse.set.utils.ToolboxConfiguration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Toggles the development mode while toolbox is running
 */
public final class DevelopmentModeHandler {

	private static final Logger logger = LoggerFactory
			.getLogger(DevelopmentModeHandler.class);

	@Execute
	private static void execute(final IEventBroker broker,
			final ToolboxPartService partService) {
		final List<MPart> openTables = partService.getOpenParts();
		partService.clean();
		final boolean wasEnabled = ToolboxConfiguration.isDevelopmentMode();
		ToolboxConfiguration.setDevelopmentMode(!wasEnabled);
		logger.info("Development mode: {}", Boolean.valueOf(!wasEnabled)); //$NON-NLS-1$
		broker.send(Events.DEVELOPMENT_MODE_CHANGED, null);
		for (final MPart table : openTables) {
			if (partService
					.getRegisteredDescription(table.getElementId()) != null) {
				partService.showPart(table.getElementId());
			}
		}
	}
}
