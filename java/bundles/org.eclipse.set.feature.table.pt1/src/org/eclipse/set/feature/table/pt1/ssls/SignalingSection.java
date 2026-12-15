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

import static org.eclipse.set.model.planpro.Signale.ENUMFiktivesSignalFunktion.*;
import static org.eclipse.set.ppmodel.extensions.BasisAttributExtensions.getContainer;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.nebula.widgets.nattable.sort.SortDirectionEnum;
import org.eclipse.set.basis.Pair;
import org.eclipse.set.basis.graph.TopPoint;
import org.eclipse.set.core.services.graph.TopologicalGraphService;
import org.eclipse.set.model.planpro.Fahrstrasse.Fstr_Zug_Rangier;
import org.eclipse.set.model.planpro.Signale.ENUMFiktivesSignalFunktion;
import org.eclipse.set.model.planpro.Signale.ENUMSignalArt;
import org.eclipse.set.model.planpro.Signale.Signal;
import org.eclipse.set.ppmodel.extensions.EObjectExtensions;
import org.eclipse.set.ppmodel.extensions.FstrZugRangierExtensions;
import org.eclipse.set.ppmodel.extensions.PunktObjektExtensions;
import org.eclipse.set.ppmodel.extensions.PunktObjektTopKanteExtensions;
import org.eclipse.set.ppmodel.extensions.SignalExtensions;

import com.google.common.collect.Streams;

/**
 * The Signaling section
 * 
 * @author truong
 * 
 */
public class SignalingSection {
	Signal startSignal;
	private final LinkedHashSet<SignalingRouteSection> signalingRouteSections;
	private final List<Fstr_Zug_Rangier> allTrainRoute;
	private final int MAXIMAL_ROUTE_SECTION = 4;
	private final TopologicalGraphService topGraphService;
	private Optional<List<Signal>> distantSignalsOfSection;

	private static final List<ENUMFiktivesSignalFunktion> SPECIAL_HANLDE_FIKTIVE_SIGNAL = List
			.of(ENUM_FIKTIVES_SIGNAL_FUNKTION_ZUG_START_AWANST,
					ENUM_FIKTIVES_SIGNAL_FUNKTION_FAP_START,
					ENUM_FIKTIVES_SIGNAL_FUNKTION_FAP_ZIEL,
					ENUM_FIKTIVES_SIGNAL_FUNKTION_ZUG_START_OHNE_SIGNAL);

	/**
	 * @param startSignal
	 *            the start {@link Signal}
	 * @param topGraphService
	 *            the {@link TopologicalGraphService}
	 */
	public SignalingSection(final Signal startSignal,
			final TopologicalGraphService topGraphService) {
		this.startSignal = startSignal;
		allTrainRoute = Streams
				.stream(getContainer(startSignal).getFstrZugRangier())
				.filter(FstrZugRangierExtensions::isZ)
				.toList();
		signalingRouteSections = new LinkedHashSet<>();
		this.topGraphService = topGraphService;
		determineFstrAbschnitte();
	}

	private void determineFstrAbschnitte() {
		final List<Fstr_Zug_Rangier> fstrZugFromStart = allTrainRoute.stream()
				.filter(fstrZug -> FstrZugRangierExtensions
						.getStartSignal(fstrZug)
						.equals(startSignal))
				.toList();
		signalingRouteSections.addAll(fstrZugFromStart.stream().map(fstrZug -> {
			return new SignalingRouteSection(startSignal, fstrZug,
					topGraphService);
		}).toList());
		if (isSpecialHandleFiktiveSignal()) {
			return;
		}
		fstrZugFromStart.forEach(fstr -> determineFstrAbschnitte(fstr, 1));
	}

	private boolean isSpecialHandleFiktiveSignal() {
		if (startSignal.getSignalFiktiv() == null) {
			return false;
		}

		return startSignal.getSignalFiktiv()
				.getFiktivesSignalFunktion()
				.stream()
				.anyMatch(func -> SPECIAL_HANLDE_FIKTIVE_SIGNAL
						.contains(func.getWert()));
	}

	private void determineFstrAbschnitte(final Fstr_Zug_Rangier fstrZug,
			final int sectionCount) {
		if (sectionCount >= MAXIMAL_ROUTE_SECTION) {
			return;
		}
		final Signal endSignal = FstrZugRangierExtensions
				.getZielSignal(fstrZug);
		// TODO: Point 2.1.a in excel template
		// Find the next sections from the end signal of last section
		final List<Fstr_Zug_Rangier> fstrZugsFromEndSignal = allTrainRoute
				.stream()
				.filter(fstr -> endSignal
						.equals(FstrZugRangierExtensions.getStartSignal(fstr)))
				.toList();
		if (fstrZugsFromEndSignal.isEmpty()) {
			return;
		}
		fstrZugsFromEndSignal.forEach(nextFstr -> {
			addNextAbschnitte(fstrZug, nextFstr);
			determineFstrAbschnitte(nextFstr, sectionCount + 1);
		});
	}

	private void addNextAbschnitte(final Fstr_Zug_Rangier fstr,
			final Fstr_Zug_Rangier nextFstr) {
		final List<SignalingRouteSection> foundedAbschnitte = signalingRouteSections
				.stream()
				.filter(section -> section.getRouteSection().equals(fstr))
				.toList();
		foundedAbschnitte.forEach(section -> {
			final List<SignalingRouteSection> preRouteSections = new LinkedList<>(
					section.getPreRouteSections());
			preRouteSections.add(section);
			// The section always start with the start Signal of the signaling
			// route
			final SignalingRouteSection next = new SignalingRouteSection(
					startSignal, nextFstr, preRouteSections, topGraphService);
			signalingRouteSections.add(next);
		});
	}

	/**
	 * @return the start {@link Signal}
	 */
	public Signal getStartSignal() {
		return startSignal;
	}

	/**
	 * @return the signaling route sections
	 */
	public Set<SignalingRouteSection> getSignalingRouteSections() {
		return signalingRouteSections;
	}

	/**
	 * @return the end {@link Signal} of this signaling section
	 */
	public Signal getEndSignal() {
		final Set<Signal> signalBetween = getSignalBetween();
		final SignalingRouteSection lastSection = signalingRouteSections
				.stream()
				.filter(routeSection -> !signalBetween
						.contains(routeSection.getEndRouteSecionSignal()))
				.findFirst()
				.orElse(null);
		if (lastSection == null) {
			throw new RuntimeException("Missing last section"); //$NON-NLS-1$
		}
		return lastSection.getEndRouteSecionSignal();
	}

	/**
	 * @return the signals between start and end {@link Signal} of this
	 *         Signaling section
	 */
	public Set<Signal> getSignalBetween() {
		return signalingRouteSections.stream()
				.flatMap(routeSection -> routeSection.getElementBetween()
						.stream()
						.map(Pair::getFirst))
				.collect(Collectors.toSet());
	}

	/**
	 * Determine the distant signals of the signaling section
	 * 
	 * @return the distant signals of section
	 */
	@SuppressWarnings("boxing")
	public List<Signal> getDistantSignals() {
		if (distantSignalsOfSection == null
				|| distantSignalsOfSection.isEmpty()) {
			distantSignalsOfSection = Optional.of(new LinkedList<Signal>());
			final Set<Signal> relevantDistantSignal = PunktObjektExtensions
					.findRelevantPOInRadius( //
							startSignal,
							s -> SignalExtensions.isSameWirkrichtung(
									topGraphService, startSignal, s),
							container -> Streams.stream(container.getSignal())
									.filter(s -> EObjectExtensions
											.getNullableObject(s, e -> {
												final ENUMSignalArt signalArt = e
														.getSignalReal()
														.getSignalRealAktivSchirm()
														.getSignalArt()
														.getWert();
												return Boolean.valueOf(
														signalArt == ENUMSignalArt.ENUM_SIGNAL_ART_VORSIGNAL
																|| signalArt == ENUMSignalArt.ENUM_SIGNAL_ART_VORSIGNALWIEDERHOLER);
											})
											.orElse(Boolean.FALSE)
											.booleanValue())
									.toList(),
							1300,
							Optional.ofNullable(!PunktObjektTopKanteExtensions
									.isWirkrichtungTopDirection(
											PunktObjektExtensions
													.getSinglePoint(
															startSignal))));
			distantSignalsOfSection.get().addAll(relevantDistantSignal);
			distantSignalsOfSection.get()
					.sort(signalBetweenComparator(topGraphService, startSignal,
							SortDirectionEnum.DESC));
		}
		return distantSignalsOfSection.get();
	}

	protected static Comparator<Signal> signalBetweenComparator(
			final TopologicalGraphService graphService, final Signal start,
			final SortDirectionEnum sortDirection) {
		return (first, second) -> {
			final BigDecimal firstDistance = graphService
					.findShortestDistance(new TopPoint(start),
							new TopPoint(first))
					.orElse(BigDecimal.ZERO);
			final BigDecimal secondDistance = graphService
					.findShortestDistance(new TopPoint(start),
							new TopPoint(second))
					.orElse(BigDecimal.ZERO);
			if (sortDirection == SortDirectionEnum.ASC) {
				return firstDistance.compareTo(secondDistance);
			}
			return secondDistance.compareTo(firstDistance);
		};
	}
}
