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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.stream.Collectors;

import org.eclipse.set.basis.constants.ContainerType;
import org.eclipse.set.core.services.enumtranslation.EnumTranslationService;
import org.eclipse.set.core.services.graph.TopologicalGraphService;
import org.eclipse.set.feature.table.pt1.AbstractPlanPro2TableModelTransformator;
import org.eclipse.set.model.planpro.Signale.Signal;
import org.eclipse.set.model.tablemodel.ColumnDescriptor;
import org.eclipse.set.model.tablemodel.Table;
import org.eclipse.set.model.tablemodel.TableRow;
import org.eclipse.set.model.tablemodel.extensions.TableExtensions;
import org.eclipse.set.ppmodel.extensions.FstrZugRangierExtensions;
import org.eclipse.set.ppmodel.extensions.MultiContainer_AttributeGroupExtensions;
import org.eclipse.set.ppmodel.extensions.container.MultiContainer_AttributeGroup;
import org.eclipse.set.utils.table.RowFactory;
import org.eclipse.set.utils.table.TMFactory;
import org.osgi.service.event.EventAdmin;

import com.google.common.collect.Streams;

/**
 * 
 */
public class SslsTransformator extends AbstractPlanPro2TableModelTransformator {

	private List<SignalingSection> signalingSections;
	private final TopologicalGraphService topgraphService;

	/**
	 * @param cols
	 *            the table columns descriptor
	 * @param enumTranslationService
	 *            the {@link EnumTranslationService}
	 * @param eventAdmin
	 *            the {@link EventAdmin}
	 * @param topgraphService
	 *            the {@link TopologicalGraphService}
	 */
	public SslsTransformator(final Set<ColumnDescriptor> cols,
			final EnumTranslationService enumTranslationService,
			final EventAdmin eventAdmin,
			final TopologicalGraphService topgraphService) {
		super(cols, enumTranslationService, eventAdmin);
		this.topgraphService = topgraphService;
	}

	@Override
	public Table transformTableContent(
			final MultiContainer_AttributeGroup container,
			final TMFactory factory) {
		// Transform Ssls table only by SINGLE or FINAL container
		if (MultiContainer_AttributeGroupExtensions
				.getContainerType(container) == ContainerType.INITIAL) {
			return factory.getTable();
		}
		final Set<Signal> startSignals = getFstrZugStartSignal(container);
		signalingSections = new ArrayList<>();
		for (final Signal start : startSignals) {
			if (Thread.currentThread().isInterrupted()) {
				return null;
			}
			determineSignalingSections(start);
		}
		final Optional<Integer> maxRelevantSignalOfSection = signalingSections
				.stream()
				.flatMap(section -> {
					section.determinVorSignal();
					return section.getSignalingRouteSections()
							.stream()
							.map(routeSection -> {
								routeSection
										.determineRelevantSignalsOfSection();
								return Integer.valueOf(routeSection
										.getSectionRelevantSignals()
										.size()
										+ section.getVorSignalOfSection()
												.size());
							});
				})
				.max(Integer::compare);
		if (maxRelevantSignalOfSection.isPresent()) {
			SslsColumns.addNewSignalingInfoBlock(factory.getTable(),
					maxRelevantSignalOfSection.get().intValue());
			cols.clear();
			cols.addAll(TableExtensions.getColumns(factory.getTable()));
		}
		signalingSections.forEach(section -> transform(factory, section));
		return factory.getTable();
	}

	private static Set<Signal> getFstrZugStartSignal(
			final MultiContainer_AttributeGroup container) {
		return Streams.stream(container.getFstrZugRangier())
				.filter(FstrZugRangierExtensions::isZ)
				.map(FstrZugRangierExtensions::getStartSignal)
				.collect(Collectors.toSet());
	}

	private void determineSignalingSections(final Signal startSignal) {
		// When the signal is already in another signaling section, then break
		final boolean isSignalBetween = signalingSections.stream()
				.anyMatch(section -> section.getSignalBetween()
						.contains(startSignal));
		if (isSignalBetween) {
			return;
		}

		final SignalingSection newSection = new SignalingSection(startSignal,
				topgraphService);
		// Remove the already determined sections that have an overlap with the
		// new section
		final List<SignalingSection> overlappingSections = signalingSections
				.stream()
				.filter(section -> newSection.getSignalBetween()
						.contains(section.getStartSignal()))
				.toList();
		signalingSections.removeAll(overlappingSections);
		signalingSections.add(newSection);

	}

	private void transform(final TMFactory factory,
			final SignalingSection signalingSection) {
		final Signal startSignal = signalingSection.getStartSignal();
		signalingSection.determinVorSignal();
		final RowFactory rg = factory.newRowGroup(startSignal);
		final List<Signal> vorSignalOfSection = signalingSection
				.getVorSignalOfSection();
		// Only add "Stop" entry row if signal is not fiktiv
		if (startSignal.getSignalFiktiv() == null) {
			final List<Signal> signalBlocks = new ArrayList<>();
			signalBlocks.addAll(vorSignalOfSection);
			signalBlocks.add(startSignal);
			fillRow(rg, String.format("(%s)", //$NON-NLS-1$
					startSignal.getBezeichnung()
							.getBezeichnungTabelle()
							.getWert()),
					signalBlocks);
		}

		final List<SignalingRouteSection> abschnitte = new ArrayList<>(
				signalingSection.getSignalingRouteSections());

		abschnitte.sort(new SignalingRouteSectionComparator());

		abschnitte.forEach(abschnitt -> {
			abschnitt.determineRelevantSignalsOfSection();
			final SortedSet<Signal> sectionRelevantSignals = abschnitt
					.getSectionRelevantSignals();
			final List<Signal> signalBlocks = new ArrayList<>();

			signalBlocks.addAll(vorSignalOfSection);
			signalBlocks.addAll(sectionRelevantSignals);
			fillRow(rg, abschnitt.toString(), signalBlocks);

		});
	}

	private void fillRow(final RowFactory group, final String colAValue,
			final List<Signal> signalingBlocks) {
		final TableRow signalLabelRow = group.newTableRow();
		final TableRow signalInfoRow = group.newTableRow();
		fill(signalLabelRow, getColumn(cols, SslsColumns.Signal_Abschnitt),
				colAValue, v -> v);
		fill(signalInfoRow, getColumn(cols, SslsColumns.Signal_Abschnitt),
				colAValue, v -> v);
		int i = 2;
		for (final Signal signal : signalingBlocks) {
			for (int m = i; m < i + 7; m++) {
				fill(signalLabelRow,
						getColumn(cols,
								SslsColumns.colPositionFromIntToString(m)),
						signal,
						s -> s.getBezeichnung()
								.getBezeichnungTabelle()
								.getWert());
				// TODO
				fill(signalInfoRow,
						getColumn(cols,
								SslsColumns.colPositionFromIntToString(m)),
						signal, s -> ""); //$NON-NLS-1$
			}
			i += 7;

		}
	}

}
