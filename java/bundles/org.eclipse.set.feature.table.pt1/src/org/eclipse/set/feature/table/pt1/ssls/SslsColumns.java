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

/**
 * Symbolic addressing for Ssls columns.
 * 
 * @author truong
 */
@SuppressWarnings("nls")
public class SslsColumns {
	/**
	 * Ssls.Grundsatzangaben.Signalisierungsabschnitt
	 */
	public static final String Signal_Abschnitt = "A";

	/**
	 * Ssls.Grundsatzangaben.Fahrweg.Start
	 */
	public static final String Schrim_System = "B";

	/**
	 * Ssls.Grundsatzangaben.Fahrweg.Ziel
	 */
	public static final String Kern_Zusatzlicht = "C";

	/**
	 * Ssls.Grundsatzangaben.Fahrweg.Entscheidungsweiche
	 */
	public static final String Geschwindigkeit_Anzeiger = "D";

	/**
	 * Ssls.Grundsatzangaben.Durchrutschweg.Bezeichnung
	 */
	public static final String Geschwindigkeit_VorAnzeiger = "E";

	/**
	 * Ssls.Grundsatzangaben.Art
	 */
	public static final String Richtung_Anzeiger = "F";
	/**
	 * Ssls.Grundsatzangaben.Art
	 */
	public static final String Richtung_VorAnzeiger = "G";
	/**
	 * Ssls.Grundsatzangaben.Art
	 */
	public static final String Zs = "H";

	public static int colPositionFromStringToInt(final String colPosition) {
		int n = 0;
		for (final char c : colPosition.toCharArray()) {
			n = n * 26 + c - 'A' + 1;
		}
		return n;
	}

	public static String colPositionFromIntToString(final int position) {
		final StringBuilder stringBuilder = new StringBuilder();
		int charIndex = position;
		while (charIndex > 0) {
			charIndex--;
			stringBuilder.insert(0, (char) ('A' + charIndex % 26));
			charIndex /= 26;
		}
		return stringBuilder.toString();
	}
}
