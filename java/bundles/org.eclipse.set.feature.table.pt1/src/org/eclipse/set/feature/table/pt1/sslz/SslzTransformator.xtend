/**
 * Copyright (c) 2016 DB Netz AG and others.
 * 
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v2.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v20.html
 */
package org.eclipse.set.feature.table.pt1.sslz

import java.util.Collection
import java.util.Collections
import java.util.Comparator
import java.util.List
import java.util.Set
import org.eclipse.set.basis.MixedStringComparator
import org.eclipse.set.core.services.enumtranslation.EnumTranslationService
import org.eclipse.set.feature.table.pt1.AbstractPlanPro2TableModelTransformator
import org.eclipse.set.model.planpro.Basisobjekte.Basis_Objekt
import org.eclipse.set.model.planpro.Fahrstrasse.ENUMFstrMittelArt
import org.eclipse.set.model.planpro.Fahrstrasse.Fstr_Signalisierung
import org.eclipse.set.model.planpro.Fahrstrasse.Fstr_Zug_Rangier
import org.eclipse.set.model.planpro.Gleis.ENUMGleisart
import org.eclipse.set.model.planpro.Gleis.Gleis_Bezeichnung
import org.eclipse.set.model.planpro.Ortung.FMA_Anlage
import org.eclipse.set.model.planpro.Ortung.FMA_Komponente
import org.eclipse.set.model.planpro.Ortung.Zugeinwirkung
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Hp0
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Kl
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.ZlO
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.ZlU
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Zs13
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Zs2
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Zs2v
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Zs3
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Zs3v
import org.eclipse.set.model.planpro.Signalbegriffe_Ril_301.Zs6
import org.eclipse.set.model.planpro.Signalbegriffe_Struktur.Signalbegriff_ID_TypeClass
import org.eclipse.set.model.planpro.Signale.Signal
import org.eclipse.set.model.planpro.Signale.Signal_Signalbegriff
import org.eclipse.set.model.tablemodel.ColumnDescriptor
import org.eclipse.set.model.tablemodel.extensions.Utils
import org.eclipse.set.ppmodel.extensions.container.MultiContainer_AttributeGroup
import org.eclipse.set.ppmodel.extensions.utils.Case
import org.eclipse.set.utils.table.TMFactory
import org.osgi.service.event.EventAdmin
import org.slf4j.Logger
import org.slf4j.LoggerFactory

import static org.eclipse.set.feature.table.pt1.sslz.SslzColumns.*
import static org.eclipse.set.model.planpro.Bahnuebergang.ENUMBUESicherungsart.*
import static org.eclipse.set.model.planpro.Gleis.ENUMGleisart.*

import static extension org.eclipse.set.ppmodel.extensions.BasisAttributExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.BedienAnzeigeElementExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FahrwegExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FmaAnlageExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FstrAbhaengigkeitExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FstrNichthaltfallExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FstrSignalisierungExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.FstrZugRangierExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.SchaltmittelZuordnungExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.SignalExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.SignalRahmenExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.SignalbegriffExtensions.*
import static extension org.eclipse.set.ppmodel.extensions.utils.Debug.*
import org.eclipse.set.model.planpro.Gleis.Gleis_Abschnitt

/**
 * Table transformation for a Zugstraßentabelle (SSLZ).
 * 
 * @author Rumpf
 */
class SslzTransformator extends AbstractPlanPro2TableModelTransformator {

	static val Logger logger = LoggerFactory.getLogger(
		typeof(SslzTransformator))

	static val SIGNALBEGRIFF_COMPARATOR = new MixedStringComparator(
		"(?<letters1>[A-Za-z]*)(?<number1>[0-9]*)(?<letters2>[A-Za-z]*)(\\((?<number2>[0-9]*)(?<letters3>[A-Za-z]*)\\))?")

	static val List<ENUMGleisart> NOT_USABLE = #[ENUM_GLEISART_ANSCHLUSSGLEIS,
		ENUM_GLEISART_NEBENGLEIS, ENUM_GLEISART_SONSTIGE]

	static val String EMPTY_FILLING = ""

	static val String WARNING_SYMBOL = "\u26A0"

	new(Set<ColumnDescriptor> cols,
		EnumTranslationService enumTranslationService, EventAdmin eventAdmin) {
		super(cols, enumTranslationService, eventAdmin)
	}

	override transformTableContent(MultiContainer_AttributeGroup container,
		TMFactory factory) {
		for (fstrZugRangier : container.fstrZugRangier.filter[isZ]) {

			if (Thread.currentThread.interrupted) {
				return null
			}
			val instance = factory.newTableRow(fstrZugRangier)
			val nextBlockFstr = fstrZugRangier.recursiveNextBlockFstrZugRangier

			// A: Sslz.Grundsatzangaben.Bezeichnung
			fill(
				instance,
				cols.getColumn(Grundsatzangaben_Bezeichnung),
				fstrZugRangier,
				[getZugFstrBezeichnung([true])]
			)

			// B: Sslz.Grundsatzangaben.Fahrweg.Start
			fill(instance, cols.getColumn(Start), fstrZugRangier, [
				fahrwegStart
			])

			// C: Sslz.Grundsatzangaben.Fahrweg.Ziel
			fillIterable(
				instance,
				cols.getColumn(Ziel),
				fstrZugRangier,
				[followBlocks([fahrwegZiel], nextBlockFstr)]
			)

			// D: Sslz.Grundsatzangaben.Fahrweg.Nummer
			fill(
				instance,
				cols.getColumn(Nummer),
				fstrZugRangier,
				[fahrwegNummer]
			)

			// E: Sslz.Grundsatzangaben.Fahrweg.Entscheidungsweiche
			fillIterable(
				instance,
				cols.getColumn(Entscheidungsweiche),
				fstrZugRangier,
				[getEntscheidungsweichen(NOT_USABLE).map[bezeichnung]],
				MIXED_STRING_COMPARATOR,
				[it]
			)

			// F: Sslz.Grundsatzangaben.Durchrutschweg.Bezeichnung
			fill(instance, cols.getColumn(Durchrutschweg_Bezeichnung),
				fstrZugRangier, [
					val bezeichnung = fstrZugRangier?.fstrDWeg?.bezeichnung?.
						bezeichnungFstrDWeg?.wert
					if (bezeichnung === null)
						return null

					val vorzug = fstrZugRangier?.fstrZug?.fstrZugDWeg?.
						DWegVorzug?.wert
					if (vorzug === null)
						return '''«bezeichnung» «WARNING_SYMBOL»'''
					if (vorzug)
						return '''«bezeichnung»*'''
					else
						return bezeichnung
				])

			// G: Sslz.Grundsatzangaben.Art
			fillIterable(
				instance,
				cols.getColumn(Art),
				fstrZugRangier,
				[followBlocks([fstrZugArt], nextBlockFstr)]
			)

			// H: Sslz.Einstellung.Autom_Einstellung
			fillIterable(instance, cols.getColumn(Autom_Einstellung),
				fstrZugRangier, [
					followBlocks([
						fstrZug?.automatischeEinstellung?.translate ?: ""
					], nextBlockFstr)
				])

			// I: Sslz.Einstellung.F_Bedienung
			fillIterable(
				instance,
				cols.getColumn(F_Bedienung),
				fstrZugRangier,
				[
					followBlocks([
						fstrZugRangierAllg?.FBedienung?.wert?.translate ?: ""
					], nextBlockFstr)
				]
			)

			// J: Sslz.Abhaengigkeiten.Inselgleis
			fillIterable(
				instance,
				cols.getColumn(Inselgleis),
				fstrZugRangier,
				[
					followBlocksIterable([
						fstrFahrweg?.zielSignal?.zgFahrtGleichzeitigVerbot?.
							fillInselgleis
					], nextBlockFstr)
				]
			)

			// K: Sslz.Abhaengigkeiten.Ueberwachte_Ssp
			fillIterable(
				instance,
				cols.getColumn(Ueberwachte_Ssp),
				fstrZugRangier,
				[
					followBlocksIterable([
						fstrFahrweg?.abhaengigkeiten?.map [
							schluesselsperre?.bezeichnung?.bezeichnungTabelle?.
								wert
						]
					], nextBlockFstr)
				]
			)

			if (logger.debugEnabled) {
				logger.
					debug('''IDBUEEinschaltung=«fstrZugRangier.fstrZug?.IDBUEEinschaltung»''')
			}

			// L: Sslz.Abhaengigkeiten.Abhaengiger_BUe
			fillIterable(
				instance,
				cols.getColumn(Abhaengiger_BUe),
				fstrZugRangier,
				[
					followBlocksIterable([
						(fstrFahrweg.BUes + BUesImGefahrraum).filter [
							!#{
								ENUMBUE_SICHERUNGSART_P,
								ENUMBUE_SICHERUNGSART_PUND_LF,
								ENUMBUE_SICHERUNGSART_UE,
								ENUMBUE_SICHERUNGSART_UE_UND_P
							}.contains(BUEAnlageAllg?.BUESicherungsart?.wert)
						].toSet.map[bezeichnung?.bezeichnungTabelle?.wert]
					], nextBlockFstr)
				]
			)

			// M: Sslz.Abhaengigkeiten.Nichthaltfallabschnitt
			fillIterable(
				instance,
				cols.getColumn(Nichthaltfallabschnitt),
				fstrZugRangier,
				[
					followBlocksIterable([
						fstrNichthaltfall.map [
							fmaAnlage?.IDGleisAbschnitt?.value?.bezeichnung?.
								bezeichnungTabelle?.wert
						]
					], nextBlockFstr)
				]
			)

			// N: Sslz.Abhaengigkeiten.Zweites_Haltfallkrit
			fillIterable(
				instance,
				cols.getColumn(Zweites_Haltfallkrit),
				fstrZugRangier,
				[
					followBlocks([
						fstrFahrweg?.start?.zweitesHaltfallkriterium?.schalter?.
							schalterBezeichnung ?: ""
					], nextBlockFstr)
				]
			)

			// O: Sslz.Abhaengigkeiten.Anrueckverschluss
			fillIterable(
				instance,
				cols.getColumn(Anrueckverschluss),
				fstrZugRangier,
				[
					followBlocks([
						fstrFahrweg?.start?.anrueckverschluss?.filterNull //
						?.map[schalter] //
						?.filterNull.toSet //
						?.map [
							switch (it) {
								case FMA_Anlage:
									(it as FMA_Anlage).IDGleisAbschnitt?.value
								default:
									it
							}
						] //
						?.filterNull //
						?.map[schalterBezeichnung] //
						?.sortWith(MIXED_STRING_COMPARATOR) //
						?.join(ITERABLE_FILLING_SEPARATOR) ?: ""
					], nextBlockFstr)
				]
			)

			// P: Sslz.Signalisierung.Geschwindigkeit_Startsignal.Hg
			fillIterable(instance, cols.getColumn(Hg), fstrZugRangier, [
				followBlocks([
					fstrFahrweg?.fstrVHg?.wert?.toString
				], nextBlockFstr)
			])

			// Q: Sslz.Signalisierung.Geschwindigkeit_Startsignal.Fahrweg
			fillIterable(
				instance,
				cols.getColumn(Fahrweg),
				fstrZugRangier,
				[
					followBlocks([
						geschwindigkeit.orElse(null)?.toString ?: ""
					], nextBlockFstr)
				]
			)

			// R: Sslz.Signalisierung.Geschwindigkeit_Startsignal.DWeg
			fillIterable(instance, cols.getColumn(DWeg), fstrZugRangier, [
				followBlocks([
					fstrDWeg?.fstrDWegSpezifisch?.DWegV?.wert?.toString
				], nextBlockFstr)
			])

			// S: Sslz.Signalisierung.Geschwindigkeit_Startsignal.Besonders
			fillIterable(instance, cols.getColumn(Besonders), fstrZugRangier, [
				followBlocks([
					fstrZugRangierAllg?.fstrV?.wert?.toString
				], nextBlockFstr)
			])

			// T: Sslz.Signalisierung.Geschwindigkeit_Startsignal.Zs3
			fillIterable(
				instance,
				cols.getColumn(Geschwindigkeit_Startsignal_Zs3),
				fstrZugRangier,
				[
					followBlocksIterable([signalBegriffZs3ByStartSignal],
						nextBlockFstr, SIGNALBEGRIFF_COMPARATOR)
				]
			)

			// U: Sslz.Signalisierung.Geschwindigkeit_Startsignal.Aufwertung_Mwtfstr
			fillIterable(
				instance,
				cols.getColumn(Aufwertung_Mwtfstr),
				fstrZugRangier,
				[
					followBlocks([
						fstrMittel?.fstrMittelVAufwertung?.wert?.translate ?: ""
					], nextBlockFstr)
				]
			)

			// V: Sslz.Signalisierung.Sonstiges_Startsignal.Zusatzlicht
			fillIterable(
				instance,
				cols.getColumn(Zusatzlicht),
				fstrZugRangier,
				[
					followBlocks([ fstr |
						fstr.fstrFahrweg.start.signalbegriffe.exists [
							hasSignalbegriffID(typeof(ZlO)) &&
								fstr.fstrSignalisierung.map [
									signalSignalbegriff
								].toList.contains(it)
						] ? "x" : null
					], nextBlockFstr)
				]
			)

			// W: Sslz.Signalisierung.Sonstiges_Startsignal.Zs3v
			fillIterable(
				instance,
				cols.getColumn(Zs3v),
				fstrZugRangier,
				[
					followBlocksIterable([
						getRelevantSignalBegriffAtSignal(fstrFahrweg.start,
							typeof(Zs3v)).map[signalBegriffSymbol]
					], nextBlockFstr, SIGNALBEGRIFF_COMPARATOR)
				]
			)

			// X: Sslz.Signalisierung.Sonstiges_Startsignal.Zs2
			fillIterable(
				instance,
				cols.getColumn(Zs2),
				fstrZugRangier,
				[
					followBlocksIterable([
						fstrSignalisierung.
							getFstrSignalisierungSymbol(typeof(Zs2))
					], nextBlockFstr, SIGNALBEGRIFF_COMPARATOR)
				]
			)

			// Y: Sslz.Signalisierung.Sonstiges_Startsignal.Zs2v*
			fillIterable(
				instance,
				cols.getColumn(Zs2v),
				fstrZugRangier,
				[
					followBlocksIterable([
						getRelevantSignalBegriffAtSignal(fstrFahrweg.start,
							typeof(Zs2v)).map [
							signalbegriffID.symbol
						]
					], nextBlockFstr, SIGNALBEGRIFF_COMPARATOR)
				]
			)

			// Z: Sslz.Signalisierung.Sonstiges_Startsignal.Zs6
			fillIterable(
				instance,
				cols.getColumn(Sonstiges_Startsignal_Zs6),
				fstrZugRangier,
				[
					followBlocks([
						if (fstrFahrweg.start.signalbegriffe.exists [
							hasSignalbegriffID(typeof(Zs6))
						]) {
							val zs6Begriffes = fstrFahrweg.start.signalbegriffe.
								filter [
									hasSignalbegriffID(typeof(Zs6))
								]
							val existZs6Begriffe = fstrSignalisierung.map [
								signalSignalbegriff
							].exists [
								zs6Begriffes.contains(it)
							]
							if (existZs6Begriffe) {
								return '''«Boolean.TRUE.translate»«IF zs6Begriffes.exists[!signalSignalbegriffAllg?.geschaltet?.wert]» (F)«ENDIF»'''
							}
							return Boolean.FALSE.translate
						} else {
							return null
						}
					], nextBlockFstr)
				]
			)

			// AA: Sslz.Signalisierung.Sonstiges_Startsignal.Zs13
			fillIterable(
				instance,
				cols.getColumn(Zs13),
				fstrZugRangier,
				[
					followBlocks([
						val zs13Begriff = fstrSignalisierung.map [
							signalSignalbegriff
						].filter [
							signalbegriffID instanceof Zs13
						]
						if (zs13Begriff.nullOrEmpty) {
							return ''
						}
						return '''«Boolean.TRUE.translate»«IF zs13Begriff.exists[!signalSignalbegriffAllg?.geschaltet?.wert]» (F)«ENDIF»'''
					], nextBlockFstr)
				]
			)

			// AB: Sslz.Signalisierung.Im_Fahrweg.Zs3
			fillIterable(
				instance,
				cols.getColumn(Im_Fahrweg_Zs3),
				fstrZugRangier,
				[
					followBlocksIterable([ fstr |
						val zs3NichtStartZiel = fstr.fstrSignalisierung.filter [
							signalSignalbegriff !== null &&
								signalSignalbegriff.
									hasSignalbegriffID(typeof(Zs3)) &&
								signalSignalbegriff.signalRahmen.signal !==
									fstr.fstrFahrweg.start &&
								signalSignalbegriff.signalRahmen.signal !==
									fstr.fstrFahrweg.zielSignal
						].sortBy [
							signalSignalbegriff?.signalbegriffID?.symbol
						]
						zs3NichtStartZiel.map [
							'''«signalSignalbegriff?.signalRahmen?.signal?.bezeichnung?.bezeichnungTabelle?.wert»«
						»(«signalSignalbegriff?.signalBegriffSymbol»)'''
						]
					], nextBlockFstr)
				]
			)

			// Analysis: Sslz.Signalisierung.Im_Fahrweg.Zs6
			if (logger.debugEnabled) {
				try {
					logger.
						debug('''signalbegriffeImFahrweg=«fstrZugRangier.fstrFahrweg.signalbegriffeImFahrweg.debugString»''')
					logger.
						debug('''fstrSignalisierung=«fstrZugRangier.fstrSignalisierung.debugString»''')
				} catch (Exception e) {
					logger.error(e.message)
				}
			}
			// AC: Sslz.Signalisierung.Im_Fahrweg.Zs6
			fillIterable(
				instance,
				cols.getColumn(Im_Fahrweg_Zs6),
				fstrZugRangier,
				[
					followBlocks([
						val begriff = fstrFahrweg.signalbegriffeImFahrweg.
							findFirst [ b1 |
								b1.hasSignalbegriffID(typeof(Zs6)) &&
									fstrSignalisierung.exists [ b2 |
										b2.signalSignalbegriff === b1
									]
							]
						if (begriff === null) {
							return ""
						}
						return '''«begriff.signalRahmen?.signal?.bezeichnung?.
							bezeichnungTabelle?.wert»«IF !begriff?.signalSignalbegriffAllg?.geschaltet?.wert» (F)«ENDIF»'''
					], nextBlockFstr)
				]
			)

			// AD: Sslz.Signalisierung.Im_Fahrweg.Kennlicht
			fillIterable(
				instance,
				cols.getColumn(Kennlicht),
				fstrZugRangier,
				[
					followBlocksIterable([
						fstrSignalisierung.getSignalberiffsWithType(typeof(Kl)).
							map [
								signalRahmen.signal?.bezeichnung?.
									bezeichnungTabelle?.wert
							]
					], nextBlockFstr)
				]
			)

			// AE: Sslz.Signalisierung.Im_Fahrweg.Vorsignalisierung
			fillIterable(
				instance,
				cols.getColumn(Vorsignalisierung),
				fstrZugRangier,
				[
					followBlocksIterable([
						vorsignalisierung.map [ vorsignal |
							getVorsignalBezeichnung(vorsignal)
						]
					], nextBlockFstr)
				]
			)

			// AF: Sslz.Bemerkung
			fillIterable(
				instance,
				cols.getColumn(Bemerkung),
				fstrZugRangier,
				[
					followBlocks([ fstr |
						val switchCase = fstr.getSwitchCase(
							new Case<Fstr_Zug_Rangier>([
								it.container.fstrAbhaengigkeit.map [
									IDBedienAnzeigeElement?.value?.
										bedienAnzeigeElementAllg
								].filterNull.findFirst [
									it?.taste !== null || it?.schalter !== null
								] !== null
							], [
								val bedAnzeigeElemente = fstrFahrweg?.
									abhaengigkeiten?.map [
										bedienAnzeigeElement
									]?.filterNull ?: Collections.emptyList

								'''«FOR bae : bedAnzeigeElemente»«bae.comment[translate]»«bae» «ENDFOR»'''.
									toString.trim
							]), new Case<Fstr_Zug_Rangier>(
								[!IDFstrAusschlussBesonders.empty], [
								val fstrAusschlussBesonders = IDFstrAusschlussBesonders.
									map [
										value?.getZugFstrBezeichnung([ art |
											isZ(art)
										])
									]

								'''«IF !fstrAusschlussBesonders.nullOrEmpty»Besonderer Ausschluss: «ENDIF»«
								»«FOR s : fstrAusschlussBesonders»«s» «ENDFOR»'''.
									toString.trim
							]))
						val content = switchCase?.filling?.apply(fstr)
						return content?.filterNull?.sortWith(
							switchCase?.comparator)?.join(
							switchCase?.seperator === null
								? ITERABLE_FILLING_SEPARATOR
								: switchCase.seperator)
					], nextBlockFstr)
				]
			)

			fillFootnotes(instance, fstrZugRangier)

			if (logger.debugEnabled) {
				logger.debug(Utils.debugString(
					instance
				))
				logger.
					debug('''rowGroups=«factory.table.tablecontent.rowgroups.size»''')
				logger.debug('''rows=«factory.table.tablecontent.rowgroups.fold(
						0, [sum,rg|sum+rg.rows.size])»''')
			}
		// Representation-GUIDs füllen
		}

		return factory.table
	}

	def List<String> fillInselgleis(
		Collection<Gleis_Bezeichnung> tracks
	) {
		return tracks.map[bezeichnung.bezGleisBezeichnung.wert].filterNull.
			toSet.toList
	}

	private def String fahrwegStart(
		Fstr_Zug_Rangier fstrZugRangier
	) {
		return fstrZugRangier?.fstrFahrweg?.start?.bezeichnung?.
			bezeichnungTabelle?.wert
	}

	private def String fahrwegZiel(
		Fstr_Zug_Rangier fstrZugRangier
	) {
		return fstrZugRangier?.fstrFahrweg?.zielSignal?.bezeichnung?.
			bezeichnungTabelle?.wert
	}

	private def followBlocks(Fstr_Zug_Rangier fstrZugRangier,
		(Fstr_Zug_Rangier)=>String fn,
		Iterable<Fstr_Zug_Rangier> nextBlockFstr) {
		val rootContent = fn.apply(fstrZugRangier)
		val blockContent = nextBlockFstr.map [
			val content = fn.apply(it)
			if (content === null || content.trim.length === 0) {
				return null;
			}
			return '''[«content.trim»]'''
		].filterNull
		val contentList = #[#[rootContent], blockContent].flatten.toList
		return contentList
	}

	private def followBlocksIterable(Fstr_Zug_Rangier fstrZugRangier,
		(Fstr_Zug_Rangier)=>Iterable<String> fn,
		Iterable<Fstr_Zug_Rangier> nextBlockFstr) {
		return fstrZugRangier.followBlocksIterable(fn, nextBlockFstr,
			MIXED_STRING_COMPARATOR)
	}

	private def followBlocksIterable(Fstr_Zug_Rangier fstrZugRangier,
		(Fstr_Zug_Rangier)=>Iterable<String> fn,
		Iterable<Fstr_Zug_Rangier> nextBlockFstr,
		Comparator<String> comparator) {
		val rootContent = fn.apply(fstrZugRangier).filterNull.sortWith(
			comparator)
		val blockContent = nextBlockFstr.flatMap [
			fn.apply(it)
		].filterNull.sortWith(comparator).map [
			if (it === null || it.trim.length === 0) {
				return null;
			}
			return '''[«it.trim»]'''
		].filterNull
		val contentList = #[rootContent, blockContent].flatten.toList
		return contentList
	}

	private def String fahrwegNummer(
		Fstr_Zug_Rangier fstrZugRangier
	) {
		if (fstrZugRangier?.fstrZugRangierAllg?.fstrReihenfolge?.wert.
			intValue != 0) {
			return fstrZugRangier?.fstrZugRangierAllg?.fstrReihenfolge?.wert.
				toString
		}
		return EMPTY_FILLING
	}

	private def List<String> getSignalBegriffZs3ByStartSignal(
		Fstr_Zug_Rangier fstrZugRangier) {
		val fstrMittelArt = fstrZugRangier?.fstrMittel?.fstrMittelArt?.wert
		val signalBegriffAtZielSignal = fstrZugRangier?.
			getRelevantSignalBegriffAtSignal(
				fstrZugRangier?.fstrFahrweg?.zielSignal, typeof(Zs3))
		if ((fstrMittelArt === ENUMFstrMittelArt.ENUM_FSTR_MITTEL_ART_ZM ||
			fstrMittelArt === ENUMFstrMittelArt.ENUM_FSTR_MITTEL_ART_ZUM) &&
			!signalBegriffAtZielSignal.isNullOrEmpty) {
			return signalBegriffAtZielSignal.map[signalBegriffSymbol]
		}

		val startSignal = fstrZugRangier?.fstrFahrweg?.start
		if (startSignal === null) {
			return #[]
		}
		val signalBegriffOfSignal = startSignal.signalRahmen?.flatMap [
			signalbegriffe
		].filter[it !== null && hasSignalbegriffID(typeof(Zs3))].toList
		return fstrZugRangier.fstrSignalisierung.filter [ fstrSignal |
			signalBegriffOfSignal.exists [
				it === fstrSignal.IDSignalSignalbegriff?.value
			]
		].map [
			val signalSignalbegriffSymbol = IDSignalSignalbegriff?.value?.
				signalBegriffSymbol
			if (IDSignalSignalbegriffZiel === null) {
				return signalSignalbegriffSymbol
			}
			val signalSignalbegriffziel = IDSignalSignalbegriffZiel.value
			if (signalSignalbegriffziel !== null &&
				(signalSignalbegriffziel.hasSignalbegriffID(typeof(Zs3)) ||
					signalSignalbegriffziel.hasSignalbegriffID(typeof(Hp0)))) {
				return '''«signalSignalbegriffSymbol»(«
					»«IF signalSignalbegriffziel.hasSignalbegriffID(typeof(Hp0))»0«
					»«ELSE»«signalSignalbegriffziel.signalBegriffSymbol»«ENDIF»)'''
			}
			return null
		].filterNull.toList
	}

	private def List<Signal_Signalbegriff> getRelevantSignalBegriffAtSignal(
		Fstr_Zug_Rangier fstrZugRangier, Signal signal,
		Class<? extends Signalbegriff_ID_TypeClass> signalBegriff) {
		if (signal === null) {
			return #[]
		}
		val relevantSignalBegriff = signal.signalRahmen.flatMap [
			signalbegriffe
		].filter[hasSignalbegriffID(signalBegriff)].toList
		val fstrSignalisierung = fstrZugRangier.fstrSignalisierung.toList

		return fstrSignalisierung.map[IDSignalSignalbegriff.value].filter [ s |
			relevantSignalBegriff.exists[it === s]
		].toList
	}

	private def String getVorsignalBezeichnung(Fstr_Zug_Rangier fstrZugRangier,
		Signal vorsignal) {
		if (vorsignal === null) {
			return ""
		}

		val fstrSignalisierung = fstrZugRangier.fstrSignalisierung.toList
		val existsZl = fstrSignalisierung.map [
			IDSignalSignalbegriff.value
		].exists [
			(hasSignalbegriffID(typeof(ZlO)) ||
				hasSignalbegriffID(typeof(ZlU))) &&
				signalRahmen.signal === vorsignal
		]
		val zielSignal = fstrZugRangier.fstrFahrweg.zielSignal
		if (!(zielSignal.hasSignalbegriffID(typeof(Zs2)) ||
			zielSignal.hasSignalbegriffID(typeof(Zs3)))) {
			return '''«vorsignal.bezeichnung.bezeichnungTabelle.wert»«IF existsZl» (Zl)«ENDIF»'''
		}

		val relevantFstrSignalisierung = fstrSignalisierung.filter [
			signalSignalbegriff !== null &&
				signalSignalbegriff.signalRahmen?.signal === vorsignal
		].filter [
			(signalSignalbegriff.hasSignalbegriffID(typeof(Zs2v)) ||
				signalSignalbegriff.hasSignalbegriffID(typeof(Zs3v)))
		].toList

		val zs2vSymbols = relevantFstrSignalisierung.
			getFstrSignalisierungSymbol(typeof(Zs2v))
		val zs3vSymbols = relevantFstrSignalisierung.
			getFstrSignalisierungSymbol(typeof(Zs3v))

		val additionInfo = #[zs2vSymbols.join(","), zs3vSymbols.join(","),
			existsZl ? "Zl" : ""].filter[!nullOrEmpty].join("/")
		return '''«vorsignal.bezeichnung.bezeichnungTabelle.wert»«IF !additionInfo.nullOrEmpty» («additionInfo»)«ENDIF»'''
	}

	private def <T extends Signalbegriff_ID_TypeClass> List<String> getFstrSignalisierungSymbol(
		List<Fstr_Signalisierung> fstrSignalisierung, Class<T> type) {
		return fstrSignalisierung.getSignalberiffsWithType(type).map [
			signalBegriffSymbol
		]
	}

	private def String getSignalBegriffSymbol(
		Signal_Signalbegriff signalBegriff) {
		if (signalBegriff === null) {
			return ""
		}
		return '''«signalBegriff.signalbegriffID?.symbol»«
		»«IF !signalBegriff.signalSignalbegriffAllg?.geschaltet?.wert»F«ENDIF»'''
	}

	private def dispatch String getSchalterBezeichnung(Basis_Objekt obj) {
		return ""
	}

	private def dispatch String getSchalterBezeichnung(FMA_Anlage fmaAnalge) {
		return fmaAnalge.bzBezeichner
	}

	private def dispatch String getSchalterBezeichnung(
		FMA_Komponente fmaKomponent) {
		return fmaKomponent?.bezeichnung?.bezeichnungTabelle?.wert
	}

	private def dispatch String getSchalterBezeichnung(
		Zugeinwirkung zugEinwickung) {
		return zugEinwickung?.bezeichnung?.bezeichnungTabelle?.wert
	}

	private def dispatch String getSchalterBezeichnung(
		Gleis_Abschnitt gleisAbschnitte) {
		return gleisAbschnitte?.bezeichnung?.bezeichnungTabelle?.wert
	}

}
