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

import java.util.List;

import org.eclipse.set.model.tablemodel.ColumnDescriptor;
import org.eclipse.set.model.tablemodel.Table;
import org.eclipse.set.model.tablemodel.TablemodelFactory;
import org.eclipse.set.model.tablemodel.extensions.ColumnDescriptorExtensions;
import org.eclipse.set.utils.table.ColumnDescriptorModelBuilder;
import org.eclipse.set.utils.table.GroupBuilder;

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

	/**
	 * The signaling block columns
	 */
	public static final List<String> SIGNALING_BLOCK_COLUMNS = List.of(
			Schrim_System, //
			Kern_Zusatzlicht, //
			Geschwindigkeit_Anzeiger, //
			Geschwindigkeit_VorAnzeiger, //
			Richtung_Anzeiger, //
			Richtung_VorAnzeiger, //
			Zs);

	/**
	 * @param colPosition
	 *            alphabet column position, start with A
	 * @return the column position, start with A = 1
	 */
	public static int colPositionFromStringToInt(final String colPosition) {
		int n = 0;
		for (final char c : colPosition.toCharArray()) {
			n = n * 26 + c - 'A' + 1;
		}
		return n;
	}

	/**
	 * @param position
	 *            column position, start with 1 = A
	 * @return the alphabet column position
	 */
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

	/**
	 * Add the Signaling block (column B to G)
	 * 
	 * @param table
	 *            the Ssls table
	 * @param blockCount
	 *            the Signaling block count
	 */
	public static void addNewSignalingInfoBlock(final Table table,
			final int blockCount) {
		final List<ColumnDescriptor> infoBlockColumn = table
				.getColumndescriptors()
				.stream()
				.filter(col -> col.getColumnPosition() != null
						&& SIGNALING_BLOCK_COLUMNS
								.contains(col.getColumnPosition())
						&& !col.isUnit())
				.sorted((first, second) -> first.getColumnPosition()
						.compareTo(second.getColumnPosition()))
				.toList();
		if (infoBlockColumn.isEmpty()) {
			return;
		}
		final ColumnDescriptor first = table.getColumndescriptors().getFirst();
		final ColumnDescriptor rootColumn = ColumnDescriptorExtensions
				.getRoot(first);

		final ColumnDescriptorModelBuilder columnDescriptorModelBuilder = new ColumnDescriptorModelBuilder(
				table);

		final GroupBuilder rootBuilder = new GroupBuilder(
				columnDescriptorModelBuilder, rootColumn);
		final ColumnDescriptor blockParent = infoBlockColumn.getFirst()
				.getParent();
		int lastPosition = colPositionFromStringToInt(Zs);
		for (int i = 1; i < blockCount; i++) {
			final GroupBuilder group = rootBuilder
					.addGroup(blockParent.getLabel());
			for (final ColumnDescriptor col : infoBlockColumn) {
				final ColumnDescriptor newCol = TablemodelFactory.eINSTANCE
						.createColumnDescriptor();
				final String colPositionStr = SslsColumns
						.colPositionFromIntToString(++lastPosition);
				newCol.setColumnPosition(colPositionStr);
				newCol.setWidth(col.getWidth());
				newCol.setHeight(col.getHeight());
				newCol.setLabel(col.getLabel());
				group.add(newCol, "");
			}
		}

	}
}
