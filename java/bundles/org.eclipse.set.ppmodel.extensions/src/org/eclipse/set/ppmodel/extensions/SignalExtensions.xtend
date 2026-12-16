/**
 * Copyright (c) 2015 DB Netz AG and others.
 * 
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v2.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v20.html
 */
package org.eclipse.set.ppmodel.extensions

import java.math.BigDecimal
import java.util.Collections
import java.util.LinkedList
import java.util.List
import java.util.Optional
import java.util.Set
import java.util.function.Predicate
import org.eclipse.set.basis.graph.TopPoint
import org.eclipse.set.core.services.graph.TopologicalGraphService
import org.eclipse.set.model.planpro.Ansteuerung_Element.Aussenelementansteuerung
import org.eclipse.set.model.planpro.Ansteuerung_Element.ENUMAussenelementansteuerungArt
import org.eclipse.set.model.planpro.Ansteuerung_Element.Stell_Bereich
import org.eclipse.set.model.planpro.Ansteuerung_Element.Stellelement
import org.eclipse.set.model.planpro.Basisobjekte.Punkt_Objekt
import org.eclipse.set.model.planpro.Basisobjekte.Punkt_Objekt_TOP_Kante_AttributeGroup
import org.eclipse.set.model.planpro.Fahrstrasse.Fstr_Zug_Rangier
import org.eclipse.set.model.planpro.Flankenschutz.Fla_Schutz
import org.eclipse.set.model.planpro.Geodaten.TOP_Kante
import org.eclipse.set.model.planpro.Gleis.Gleis_Bezeichnung
import org.eclipse.set.model.planpro.Ortung.FMA_Komponente
import org.eclipse.set.model.planpro.Ortung.Schaltmittel_Zuordnung
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Ne31str
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Ne32str
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Ne33str
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Ne34str
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Ne35str
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Zs3v
import org.eclipse.set.model.planpro.Signalbegriffe_Struktur.Signalbegriff_ID_TypeClass
import org.eclipse.set.model.planpro.Signale.ENUMBefestigungArt
import org.eclipse.set.model.planpro.Signale.ENUMRahmenArt
import org.eclipse.set.model.planpro.Signale.ENUMSignalArt
import org.eclipse.set.model.planpro.Signale.Signal
import org.eclipse.set.model.planpro.Signale.Signal_Befestigung
import org.eclipse.set.model.planpro.Signale.Signal_Rahmen
import org.eclipse.set.model.planpro.Signale.Signal_Signalbegriff
import org.eclipse.set.model.planpro.Weichen_und_Gleissperren.W_Kr_Gsp_Element
import org.slf4j.Logger
import org.slf4j.LoggerFactory

import static org.eclipse.set.model.planpro.Signale.ENUMFiktivesSignalFunktion.*
import static org.eclipse.set.model.planpro.Signale.ENUMSignalFunktion.*

import static extension org.eclipse.set.ppmodel.extensions.AussenelementansteuerungExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.BereichObjektExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FahrwegExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FmaKomponenteExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FstrFahrwegExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FstrZugRangierExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.PunktObjektTopKanteExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.SignalRahmenExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.SignalbegriffExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.utils.CollectionExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.utils.IterableExtensions.*
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Ne2
import org.eclipse.set.core.services.Services

/**
 * This class extends {@link Signal}.
 */
class SignalExtensions extends PunktObjektExtensions {

	static val Logger logger = LoggerFactory.getLogger(typeof(SignalExtensions))

	static val String PREFIX_VORSIGNALBAKE = "Ne3"

	/**
	 * @param signal this Signal
	 * 
	 * @returns list of Fla_Schutz elements
	 */
	def static List<Fla_Schutz> flaSchutz(
		Signal signal
	) {
		return signal.container.flaSchutz.filter [
			flaSchutzSignal !== null && flaSchutzSignal.IDFlaSignal?.wert ==
				signal.identitaet.wert
		].toList
	}

	/**
	 * checks if the given signal is start signal of any route.
	 * @param signal this Signal
	 * 
	 * @returns boolean
	 */
	def static boolean isStartOfAnyTrainRoute(Signal signal) {
		if (signal === null) {
			return false
		}
		return signal.container.fstrZugRangier.exists [
			fstrFahrweg?.start === signal && fstrZug !== null
		]
	}

	/**
	 * checks if the given signal is start or end signal of any route.
	 * @param signal this Signal
	 * 
	 * @returns boolean
	 */
	def static boolean isStartOrDestinationOfAnyTrainRoute(Signal signal) {
		return signal.container.fstrZugRangier.filter[fstrZug !== null].exists [
			fstrFahrweg?.start === signal || fstrFahrweg?.zielSignal === signal
		]

	}

	/**
	 * @param signal this Signal
	 * @param isStart whether the wanted end is the start of a shunting route
	 * (true) or the destination (false)
	 * 
	 * @return whether the given signal is the given end of any shunting route
	 */
	def static boolean isStartOrDestinationOfAnyShuntingRoute(Signal signal,
		boolean isStart) {
		for (Fstr_Zug_Rangier zugRangier : signal.container.fstrZugRangier) {
			var String IDEnd
			if (isStart) {
				IDEnd = zugRangier?.fstrFahrweg?.IDStart?.value?.identitaet?.
					wert
			} else {
				IDEnd = zugRangier?.fstrFahrweg?.IDZiel?.value?.identitaet?.wert
			}
			if (zugRangier?.fstrRangier !== null &&
				signal.identitaet.wert.equals(IDEnd)) {
				return true
			}
		}
		return false
	}

	/**
	 * @param signal this Signal
	 * 
	 * @returns list of all Signal_Rahmen elements, which reference (= are connected to) the provided Signal.
	 */
	def static Iterable<Signal_Rahmen> signalRahmen(Signal signal) {
		return signal.container.signalRahmen.filter[r|r.signal == signal]
	}

	/**
	 * @param signal this signal
	 * 
	 * @return whether this signal is an alleinstehendes Zusatzsignal
	 */
	def static boolean isAlleinstehendesZusatzsignal(Signal signal) {
		val signalFunktion = signal.signalReal?.signalFunktion?.wert
		val signalbegriffe = signal.signalbegriffe
		return signalFunktion ===
			ENUM_SIGNAL_FUNKTION_ALLEINSTEHENDES_ZUSATZSIGNAL &&
			signalbegriffe.containsSignalbegriffID(Zs3v)
	}

	def static boolean isInWirkrichtungOfSignal(
		TopologicalGraphService topGraphService, Signal signal,
		Punkt_Objekt object) {
		return signal.singlePoints.forall [ signalPotk |
			val startPoint = new TopPoint(signalPotk)
			val inDirection = signalPotk.isWirkrichtungTopDirection
			return object.singlePoints.forall [ potk |
				val endPoint = new TopPoint(potk)
				return topGraphService.
					findShortestPathInDirection(startPoint, endPoint,
						inDirection).isPresent
			]
		]
	}

	def static boolean isInWirkrichtungOfSignal(
		TopologicalGraphService topGraphService, Signal signal,
		TOP_Kante topKante) {
		if (signal.topKanten.exists[it === topKante]) {
			return false
		}
		val signalTopPoint = new TopPoint(signal)
		val topNodeA = new TopPoint(topKante, BigDecimal.ZERO)
		val topNodeB = new TopPoint(topKante,
			topKante?.TOPKanteAllg?.TOPLaenge?.wert)
		val inDirection = signal.singlePoint.isWirkrichtungTopDirection
		return topGraphService.
			findShortestPathInDirection(signalTopPoint, topNodeA, inDirection).
			isPresent &&
			topGraphService.
				findShortestPathInDirection(signalTopPoint, topNodeB,
					inDirection).isPresent
	}

	/**
	 * @param signal this Signal
	 * @param gruppe the Befestigungsgruppe
	 * 
	 * @returns list of Signal Rahmen with Signalbefestigungen contained in the
	 * given Befestigungsgruppe
	 */
	def static List<Signal_Rahmen> signalRahmenForBefestigung(Signal signal,
		Iterable<Signal_Befestigung> gruppe) {
		return signal.signalRahmen.filter [
			gruppe.filterNull.map[identitaet?.wert].filterNull.contains(
				IDSignalBefestigung?.wert)
		].toList
	}

	/**
	 * Returns the rotation for the signal on the siteplan (counterclockwise
	 * in degrees) at the first coordinate found for the single point
	 * of the Signal.
	 * 
	 * @param signal this Signal
	 * 
	 * @returns the rotation
	 */
	def static double rotation(Signal signal) {
		// we ignore all coordinates but the first
		return signal.singlePoints.get(0).coordinate.getEffectiveRotation
	}

	/**
	 * @param signal this signal
	 * 
	 * @return set of all Signalbegriffe of all Signalrahmen of this signal
	 */
	def static Set<Signalbegriff_ID_TypeClass> getSignalbegriffIds(
		Signal signal) {
		return signal.signalRahmen.map[signalbegriffe].flatten.map [
			signalbegriffID
		].toSet
	}

	/**
	 * @param signal this signal
	 * 
	 * @return set of all Signalbegriffe of all Signalrahmen of this signal
	 */
	def static Set<Signal_Signalbegriff> getSignalbegriffe(Signal signal) {
		return signal.signalRahmen.map[signalbegriffe].flatten.toSet
	}

	/**
	 * @param signal this signal
	 * 
	 * @return whether this signal is a Vorsignalbake
	 */
	def static boolean isVorsignalbake(Signal signal) {
		return signal.signalbegriffIds.exists [
			typeName.startsWith(PREFIX_VORSIGNALBAKE)
		]
	}

	/**
	 * @param signal this signal
	 * 
	 * @return all Gleisschaltmittel for the Anrückverschluss
	 */
	def static List<Schaltmittel_Zuordnung> getAnrueckverschluss(
		Signal signal
	) {
		return signal?.signalFstrS?.IDAnrueckverschluss?.map[value]?.
			filterNull?.toList ?: Collections.emptyList
	}

	/**
	 * @param signal this signal
	 * @param getFirstControlFunc the function to get Aussenelemntansteuerung from signal
	 * @return the relevant Aussenelementansteuerung or null, if no element matched the condition
	 */
	def static Aussenelementansteuerung getControlElement(Signal signal,
		(Signal)=>Aussenelementansteuerung getFirstControlFunc,
		List<ENUMAussenelementansteuerungArt> requiredType) {
		val aea = getFirstControlFunc.apply(signal)
		val Predicate<Aussenelementansteuerung> isRelevantAea = [ ele |
			requiredType.exists [
				it == aea?.AEAAllg?.aussenelementansteuerungArt?.wert
			]
		]

		return isRelevantAea.test(aea) ? aea : null
	}

	/**
	 * @param signal this signal
	 * 
	 * @return the Signal Real Aktiv Stellelement
	 */
	def static Stellelement getRealAktivStellelement(Signal signal) {
		return signal.signalReal?.signalRealAktiv?.IDStellelement?.value
	}

	/**
	 * @param signal this signal
	 * 
	 * @return the Stellelement of this Signal (or <code>null</code> if it does not exists) 
	 */
	def static Stellelement getStellelement(
		Signal signal
	) {
		val signalRealAktiv = signal.signalReal?.signalRealAktiv
		return signalRealAktiv?.IDStellelement?.value
	}

	/**
	 * @param signal this Grenzzeichen
	 * 
	 * @return the Weiche of this Grenzzeichen (or <code>null</code> if no Weiche is found)
	 */
	def static W_Kr_Gsp_Element getWKrGspElement(Signal signal) {
		val weichenElemente = signal.container.WKrGspElement.filter [
			weicheElement?.IDGrenzzeichen?.value?.identitaet?.wert ==
				signal.identitaet.wert
		]
		if (weichenElemente.empty) {
			logger.
				debug('''No weicheElement.IDGrenzzeichen found for Signal «signal.identitaet.wert».''')
			return null
		}
		if (weichenElemente.size == 1) {
			return weichenElemente.get(0)
		}
		throw new IllegalArgumentException(
			'''Signal «signal.identitaet.wert» is Grenzzeichen for {«FOR e : weichenElemente SEPARATOR ", "»«e.bezeichnung?.bezeichnungTabelle?.wert»«ENDFOR»}'''
		)
	}

	/**
	 * @param signal this Signal
	 * 
	 * @return whether this Signal has the given Signalbegriff ID
	 */
	def static <T extends Signalbegriff_ID_TypeClass> boolean hasSignalbegriffID(
		Signal signal, Class<T> type) {
		return signal.signalbegriffe.containsSignalbegriffID(type)
	}

	/**
	 * @param signal this Signal
	 * @param type the Signalbegriff ID
	 * 
	 * @return the Signalbegriffe of the given Signal with the given Signalbegriff ID
	 */
	def static <T extends Signalbegriff_ID_TypeClass> Set<Signal_Signalbegriff> getSignalbegriffe(
		Signal signal,
		Class<T> type
	) {
		return signal.signalbegriffe.filter[hasSignalbegriffID(type)].toSet
	}

	/**
	 * @param signal this Signal
	 * 
	 * @return Gleisbezeichnungen des Inselgleises, von dem aus eine
	 * gleichzeitige Rangierfahrt aus dem Inselgleis untersagt ist
	 */
	def static Set<Gleis_Bezeichnung> getRaFahrtGleichzeitigVerbot(
		Signal signal
	) {
		return (
			signal?.signalFstrAusInselgleis?.IDRaFahrtGleichzeitigVerbot?.map [
			value
		]?.filterNull ?: Collections.emptySet
		).toSet
	}

	/**
	 * @param signal this Signal
	 * 
	 * @return Gleisbezeichnungen des Inselgleises, von dem aus eine
	 * gleichzeitige Zugfahrt aus dem Inselgleis untersagt ist
	 */
	def static Set<Gleis_Bezeichnung> getZgFahrtGleichzeitigVerbot(
		Signal signal
	) {
		return (
			signal?.signalFstrAusInselgleis?.IDZgFahrtGleichzeitigVerbot?.map [
			value
		]?.filterNull ?: Collections.emptySet
		).toSet
	}

	/**
	 * @param signal this Signal
	 * 
	 * @return Gleisschaltmittel, dessen Befahrung als zweites Haltfallkriterium dient 
	 */
	static def Schaltmittel_Zuordnung getZweitesHaltfallkriterium(
		Signal signal
	) {
		return signal?.signalFstrS?.IDZweitesHaltfallkriterium?.value
	}

	/**
	 * @param signal this Signal
	 * @param signalBefestigung the Befestigung of Signal
	 * 
	 * @return the mount point for the given Signal and Befestigung
	 */
	def static Punkt_Objekt_TOP_Kante_AttributeGroup getMountPoint(
		Signal signal, Signal_Befestigung signalBefestigung) {
		return signal.singlePoints.filter [ e |
			e.topKante.identitaet ===
				signalBefestigung.singlePoints.unique.topKante.identitaet
		].toList.unique
	}

// Tolerant distance in meter
	static final double tolerantDistance = 1

	def static boolean isSsksSignalBelongToArea(Signal signal,
		Stell_Bereich controlArea) {
		val stellElement = signal.stellelement
		if (stellElement?.IDEnergie?.value.isBelongToControlArea(controlArea) ||
			stellElement?.IDInformation?.value.
				isBelongToControlArea(controlArea)) {
			return true
		}

		val existsFiktivesSignalFAPStart = signal.signalFiktiv !== null &&
			signal.signalFiktiv.fiktivesSignalFunktion.exists [
				wert === ENUM_FIKTIVES_SIGNAL_FUNKTION_FAP_START ||
					wert === ENUM_FIKTIVES_SIGNAL_FUNKTION_ZENTRALBLOCK_START
			]

		if (existsFiktivesSignalFAPStart) {
			val fstrFahrwegs = signal.container.fstrZugRangier.map [
				IDFstrFahrweg.value
			].filterNull.filter[IDStart?.value === signal]
			return fstrFahrwegs.map[IDZiel?.value].filterNull.filter(Signal).
				exists [
					controlArea.contains(it)
				]

		}

		val existsFiktivesSignalFAPZiel = signal.signalFiktiv !== null &&
			signal.signalFiktiv.fiktivesSignalFunktion.exists [
				wert === ENUM_FIKTIVES_SIGNAL_FUNKTION_FAP_ZIEL ||
					wert === ENUM_FIKTIVES_SIGNAL_FUNKTION_ZENTRALBLOCK_ZIEL
			]
		if (existsFiktivesSignalFAPZiel) {
			val fstrFahrwegs = signal.container.fstrZugRangier.map [
				IDFstrFahrweg.value
			].filterNull.filter[IDZiel?.value === signal]
			return fstrFahrwegs.map[IDStart?.value].filterNull.filter(Signal).
				exists [
					controlArea.contains(it)
				]
		}

		if ((signal.signalReal !== null &&
			signal.signalReal.signalRealAktiv === null) ||
			(signal.signalFiktiv !== null && !existsFiktivesSignalFAPStart &&
				!existsFiktivesSignalFAPZiel)) {
			return signal.punktObjektTOPKante.exists [
				controlArea.contains(it, tolerantDistance)
			]
		}

		return false
	}

	def static boolean isSskxSignalBelongToArea(Signal signal,
		Stell_Bereich area) {
		if (area.contains(signal, tolerantDistance)) {
			return true
		}

		val signalBegriffes = signal.signalbegriffe
		// when a distant signal board located outside the interlocking area announces a signal that belongs to the interlocking area.
		if (signalBegriffes.exists[hasSignalbegriffID(Ne2)]) {
			return org.eclipse.set.ppmodel.extensions.SignalExtensions.isAnnouncedSignalPartOfArea(signal, area)
		}
		// When vorsignal of signalbalken in area
		val vorsignalbalkenTypes = Set.of(Ne31str, Ne32str, Ne33str, Ne34str,
			Ne35str)
		if (!signalBegriffes.exists [
			vorsignalbalkenTypes.exists[type|hasSignalbegriffID(it, type)]
		]) {
			return false
		}

		return !findRelevantPOInRadius(
			signal,
			[
				Services.topGraphService.
					isVorsignalOfSignalBalken(signal, it, #[area])
			],
			[it.signal],
			500,
			Optional.of(signal.singlePoint.isWirkrichtungTopDirection)
		).nullOrEmpty
	}

	def static boolean isVorsignalOfSignalBalken(
		TopologicalGraphService topGraphSerivce, Signal balkenSignal,
		Signal vorsignal, Iterable<Stell_Bereich> controlAreas) {
		val signalRealAktiv = vorsignal.signalReal?.signalRealAktiv
		val aktivSchrimType = vorsignal.signalReal?.signalRealAktivSchirm?.
			signalArt?.wert
		val aea = signalRealAktiv?.IDStellelement?.value?.IDInformation?.value
		if (signalRealAktiv !== null && aktivSchrimType ==
			ENUMSignalArt.ENUM_SIGNAL_ART_VORSIGNAL) {
			return controlAreas.
				exists[IDAussenelementansteuerung?.value == aea] && //
			// Only do check direction, when necessary
			!isInWirkrichtungOfSignal(Services.topGraphService, vorsignal,
				balkenSignal)
		}
		return vorsignal.hasSignalbegriffID(Ne2) && controlAreas.exists [
			contains(vorsignal) || vorsignal.isAnnouncedSignalPartOfArea(it)
		] && //
		// Only do check direction, when necessary
		!isInWirkrichtungOfSignal(Services.topGraphService, vorsignal,
			balkenSignal)

	}

	private static def boolean isAnnouncedSignalPartOfArea(Signal signal,
		Stell_Bereich area) {
		if (!signal.hasSignalbegriffID(Ne2)) {
			return area.contains(signal)
		}

		val signalBoardDirection = signal.singlePoint.isWirkrichtungTopDirection
		val relevantAnnouncesSignalType = #[
			ENUMSignalArt.ENUM_SIGNAL_ART_HAUPTSIGNAL,
			ENUMSignalArt.ENUM_SIGNAL_ART_HAUPTSPERRSIGNAL,
			ENUMSignalArt.ENUM_SIGNAL_ART_MEHRABSCHNITTSSIGNAL,
			ENUMSignalArt.ENUM_SIGNAL_ART_MEHRABSCHNITTSSPERRSIGNAL].toSet
		return !findRelevantPOInRadius(
			signal,
			[ s |
				s.singlePoints.exists [
					isWirkrichtungTopDirection === signalBoardDirection
				]
			],
			[
				it.signal.filter [
					relevantAnnouncesSignalType.contains(
						signalReal?.signalRealAktivSchirm?.signalArt?.wert)
				]
			],
			1300,
			Optional.of(signalBoardDirection)
		).nullOrEmpty
	}

	def static List<FMA_Komponente> getFmaKomponenten(Signal signal) {
		val fstrFahrwegs = signal.container.fstrFahrweg.filter [
			start === signal || zielSignal === signal
		]
		val dwegs = fstrFahrwegs.flatMap[fstrDweg].toList
		val fmaAnlages = dwegs.flatMap[IDFMAAnlageFreimeldung].map[value].
			filterNull
		return signal.container.FMAKomponente.filter [ fmaKomponent |
			fmaAnlages.exists[fmaKomponent.belongsTo(it)]
		].toList
	}

	def static String getTableBezeichnung(Signal signal) {
		return signal?.bezeichnung?.bezeichnungTabelle?.wert
	}

	def static List<List<Signal_Befestigung>> getBefestigungsgruppen(
		Signal signal, List<ENUMBefestigungArt> mastTypeOfSignalWithTwoMast) {
		val result = new LinkedList<List<Signal_Befestigung>>
		val rahmen = signal.signalRahmen
		val befestigungen = rahmen.map[it -> signalBefestigung].distinctBy [
			value
		].filterNull.toList

		val mast = befestigungen.filter [
			val befestigungArt = value?.signalBefestigungAllg?.befestigungArt?.
				wert
			befestigungArt !== null &&
				mastTypeOfSignalWithTwoMast.contains(befestigungArt)
		]
		switch mast {
			// condition "zwei Befestigungen"
			case mast.size == 2: {
				val mainMast = befestigungen.filter [
					key.rahmenArt?.wert == ENUMRahmenArt.ENUM_RAHMEN_ART_SCHIRM
				].filter [
					mastTypeOfSignalWithTwoMast.contains(
						value.signalBefestigungAllg?.befestigungArt?.wert)
				].map[value].toSet
				val subMast = mast.map[value].filter[!mainMast.contains(it)]
				result.add(0, mainMast.toList)
				result.add(1, subMast.toList)
			}
			case mast.size > 2:
				throw new IllegalArgumentException('''«signal.bezeichnung?.bezeichnungAussenanlage?.toString» has more than two Befestigung Signal''')
			default:
				result.add(befestigungen.map[value].toList)
		}
		return result
	}
}
