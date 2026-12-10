/**
 * Copyright (c) 2025 DB InfraGO AG and others
 *
 * This program and the accompanying materials are made available under the
 * terms of the Eclipse Public License v2.0 which is available at
 * https://www.eclipse.org/legal/epl-2.0.
 *
 * SPDX-License-Identifier: EPL-2.0
 * 
 */
package org.eclipse.set.feature.table.pt1.ssls;

import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.eclipse.set.core.services.enumtranslation.EnumTranslationService;
import org.eclipse.set.core.services.graph.TopologicalGraphService;
import org.eclipse.set.feature.table.PlanPro2TableTransformationService;
import org.eclipse.set.feature.table.pt1.AbstractPlanPro2TableTransformationService;
import org.eclipse.set.feature.table.pt1.messages.Messages;
import org.eclipse.set.model.tablemodel.ColumnDescriptor;
import org.eclipse.set.model.tablemodel.Table;
import org.eclipse.set.model.tablemodel.extensions.ColumnDescriptorExtensions;
import org.eclipse.set.ppmodel.extensions.container.MultiContainer_AttributeGroup;
import org.eclipse.set.ppmodel.extensions.utils.TableNameInfo;
import org.eclipse.set.utils.table.ColumnDescriptorModelBuilder;
import org.eclipse.set.utils.table.TableInfo.Pt1TableCategory;
import org.eclipse.set.utils.table.TableModelTransformator;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;
import org.osgi.service.event.EventAdmin;

/**
 * Service for creating the ssls table model. org.eclipse.set.feature.table
 * 
 * @author truong
 */
@Component(service = {
		PlanPro2TableTransformationService.class }, immediate = true, property = {
				"table.category=supplement-estw", "table.shortcut=ssls",
				"table.devMode=true" })
public class SslsTransformationService
		extends AbstractPlanPro2TableTransformationService {

	@Reference
	Messages messages;

	@Reference
	EventAdmin eventAdmin;

	@Reference
	EnumTranslationService enumTranslationService;

	@Reference
	TopologicalGraphService topGraphService;

	private ColumnDescriptorModelBuilder columnBuilder;

	@Override
	protected String getTableHeading() {
		return messages.SslsTableView_Heading;
	}

	@Override
	protected String getShortcut() {
		return messages.ToolboxTableNameSslsShort;
	}

	@Override
	protected List<String> getTopologicalColumnPosition() {
		return Collections.emptyList();
	}

	@Override
	public TableNameInfo getTableNameInfo() {
		return new TableNameInfo(messages.ToolboxTableNameSslsLong,
				messages.ToolboxTableNameSslsPlanningNumber,
				messages.ToolboxTableNameSslsShort,
				messages.ToolboxTableNameSslsRil);
	}

	@Override
	public TableModelTransformator<MultiContainer_AttributeGroup> createTransformator() {
		return new SslsTransformator(cols, enumTranslationService, eventAdmin,
				topGraphService);
	}

	@Override
	protected String getRemarkColumnPosition() {
		// Ssls does not have a remark column
		return null;
	}

	// @Override
	// public ColumnDescriptor fillHeaderDescriptions(
	// final ColumnDescriptorModelBuilder builder) {
	// final ColumnDescriptor fillHeaderDescriptions =
	// super.fillHeaderDescriptions(
	// builder);
	// return fillHeaderDescriptions;
	// }

	@Override
	public Table transform(final MultiContainer_AttributeGroup model) {
		final Table table = super.transform(model);
		final ColumnDescriptor root = ColumnDescriptorExtensions
				.getRoot(table.getColumndescriptors().getFirst());
		ColumnDescriptorExtensions.addMissingHeadingUnits(root);
		return table;
	}

	@Override
	protected Map<Class<?>, String> getFootnotesColumnReferences() {
		return Collections.emptyMap();
	}

	@Override
	protected Pt1TableCategory getTableCategory() {
		return Pt1TableCategory.ESTW_SUPPLEMENT;
	}
}
