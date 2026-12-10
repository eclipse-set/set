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
package org.eclipse.set.feature.table.pt1.ssls;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.eclipse.e4.core.services.events.IEventBroker;
import org.eclipse.set.basis.IModelSession;
import org.eclipse.set.basis.constants.Events;
import org.eclipse.set.basis.files.ToolboxFileRole;
import org.eclipse.set.model.planpro.PlanPro.PlanPro_Schnittstelle;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.event.Event;
import org.osgi.service.event.EventConstants;
import org.osgi.service.event.EventHandler;

/**
 * 
 */
@Component(service = EventHandler.class, property = {
		EventConstants.EVENT_TOPIC + "=" + Events.MODEL_CHANGED,
		EventConstants.EVENT_TOPIC + "=" + Events.CLOSE_SESSION,
		EventConstants.EVENT_TOPIC + "=" + Events.COMPARE_MODEL_LOADED, })
public class SignalingSectionService implements EventHandler {

	public Map<ToolboxFileRole, List<SignalingSection>> signalingSectionsPerRole = new EnumMap<>(
			ToolboxFileRole.class);

	@Override
	public void handleEvent(final Event event) {
		if (event.getTopic().equals(Events.CLOSE_SESSION)) {
			final ToolboxFileRole role = (ToolboxFileRole) event
					.getProperty(IEventBroker.DATA);
			if (role == ToolboxFileRole.SESSION) {
				signalingSectionsPerRole.clear();
			} else {
				signalingSectionsPerRole.remove(role);
			}
		}

		final IModelSession modelsession = (IModelSession) event
				.getProperty(IEventBroker.DATA);
		final PlanPro_Schnittstelle planProSchnittstelle = modelsession
				.getPlanProSchnittstelle();

	}

}
