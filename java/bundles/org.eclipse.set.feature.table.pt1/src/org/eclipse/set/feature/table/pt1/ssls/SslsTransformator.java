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
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.stream.Collectors;

import org.eclipse.set.core.services.enumtranslation.EnumTranslationService;
import org.eclipse.set.core.services.graph.TopologicalGraphService;
import org.eclipse.set.feature.table.pt1.AbstractPlanPro2TableModelTransformator;
import org.eclipse.set.model.planpro.Signale.Signal;
import org.eclipse.set.model.tablemodel.ColumnDescriptor;
import org.eclipse.set.model.tablemodel.Table;
import org.eclipse.set.model.tablemodel.TableRow;
import org.eclipse.set.model.tablemodel.TablemodelFactory;
import org.eclipse.set.model.tablemodel.extensions.ColumnDescriptorExtensions;
import org.eclipse.set.ppmodel.extensions.FstrZugRangierExtensions;
import org.eclipse.set.ppmodel.extensions.container.MultiContainer_AttributeGroup;
import org.eclipse.set.utils.table.ColumnDescriptorModelBuilder;
import org.eclipse.set.utils.table.GroupBuilder;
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
	private final List<ColumnDescriptor> signalInfoBlocks;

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
		this.signalInfoBlocks = List.of( //
				getColumn(cols, SslsColumns.Schrim_System),
				getColumn(cols, SslsColumns.Kern_Zusatzlicht),
				getColumn(cols, SslsColumns.Geschwindigkeit_Anzeiger),
				getColumn(cols, SslsColumns.Geschwindigkeit_VorAnzeiger),
				getColumn(cols, SslsColumns.Richtung_Anzeiger),
				getColumn(cols, SslsColumns.Richtung_VorAnzeiger),
				getColumn(cols, SslsColumns.Zs));
	}

	@Override
	public Table transformTableContent(
			final MultiContainer_AttributeGroup container,
			final TMFactory factory) {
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
			final ColumnDescriptorModelBuilder columnDescriptorModelBuilder = new ColumnDescriptorModelBuilder(
					factory.getTable());
			final GroupBuilder groupBuilder = new GroupBuilder(
					columnDescriptorModelBuilder,
					ColumnDescriptorExtensions.getRoot(factory.getTable()
							.getColumndescriptors()
							.getFirst()));
			addNewColumnBlock(maxRelevantSignalOfSection.get().intValue(),
					groupBuilder);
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
		// Only add "Stop" entry row if signal is not fiktiv
		if (startSignal.getSignalFiktiv() == null) {
			fill(rg.newTableRow(),
					getColumn(cols, SslsColumns.Signal_Abschnitt), startSignal,
					signal -> String.format("(%s)", //$NON-NLS-1$
							signal.getBezeichnung()
									.getBezeichnungTabelle()
									.getWert()));
		}

		final List<SignalingRouteSection> abschnitte = new ArrayList<>(
				signalingSection.getSignalingRouteSections());

		abschnitte.sort(new SignalingRouteSectionComparator());
		final List<Signal> vorSignals = signalingSection
				.getVorSignalOfSection();
		abschnitte.forEach(abschintt -> {
			final TableRow row = rg.newTableRow();
			abschintt.determineRelevantSignalsOfSection();
			final SortedSet<Signal> sectionRelevantSignals = abschintt
					.getSectionRelevantSignals();
			// Signal Abschnitt
			fill( //
					row, //
					getColumn(cols, SslsColumns.Signal_Abschnitt), //
					abschintt, //
					SignalingRouteSection::toString);

			// Start at column B
			int i = 2;
			// Signaling
			for (final Signal vorSignal : vorSignals) {
				fill(row,
						getColumn(cols,
								SslsColumns.colPositionFromIntToString(i)),
						vorSignal,
						s -> s.getBezeichnung()
								.getBezeichnungTabelle()
								.getWert());
				i += 7;
			}
			for (final Signal signal : sectionRelevantSignals) {
				fill(row,
						getColumn(cols,
								SslsColumns.colPositionFromIntToString(i)),
						signal,
						s -> s.getBezeichnung()
								.getBezeichnungTabelle()
								.getWert());
				i += 7;
			}

		});
	}

	private void addNewColumnBlock(final int count,
			final GroupBuilder rootBuilder) {
		final long currentBlockCount = cols.stream()
				.filter(col -> col.getChildren().size() == signalInfoBlocks
						.size())
				.count();

		if (currentBlockCount < count) {
			int additionBlockCount = count - (int) currentBlockCount;
			final Optional<String> lastColPosition = cols.stream()
					.filter(col -> col.getColumnPosition() != null)
					.map(ColumnDescriptor::getColumnPosition)
					.max(Comparator.comparingInt(String::length)
							.thenComparing(String.CASE_INSENSITIVE_ORDER));
			if (lastColPosition.isEmpty()) {
				throw new RuntimeException("Can't find last column position");
			}
			int intPosition = SslsColumns
					.colPositionFromStringToInt(lastColPosition.get());
			while (additionBlockCount > 0) {
				additionBlockCount--;
				final ColumnDescriptor blockParent = signalInfoBlocks.getFirst()
						.getParent();
				final GroupBuilder groupBuilder = rootBuilder
						.addGroup(blockParent.getLabel());
				cols.add(groupBuilder.getGroupRoot());
				for (final ColumnDescriptor col : signalInfoBlocks) {
					intPosition++;
					final ColumnDescriptor newCol = TablemodelFactory.eINSTANCE
							.createColumnDescriptor();
					final String colPositionStr = SslsColumns
							.colPositionFromIntToString(intPosition);
					newCol.setColumnPosition(colPositionStr);
					newCol.setWidth(col.getWidth());
					newCol.setHeight(col.getHeight());
					newCol.setLabel(col.getLabel());
					groupBuilder.add(newCol);
					cols.add(newCol);
				}
			}
		}
	}
}
