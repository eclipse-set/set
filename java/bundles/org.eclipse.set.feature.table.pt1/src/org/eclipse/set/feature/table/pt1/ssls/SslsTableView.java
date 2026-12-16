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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.eclipse.nebula.widgets.nattable.grid.layer.ColumnHeaderLayer;
import org.eclipse.nebula.widgets.nattable.layer.LabelStack;
import org.eclipse.nebula.widgets.nattable.layer.cell.DataCell;
import org.eclipse.nebula.widgets.nattable.layer.cell.IConfigLabelAccumulator;
import org.eclipse.nebula.widgets.nattable.selection.SelectionLayer;
import org.eclipse.set.feature.table.ToolboxTableView;
import org.eclipse.set.feature.table.abstracttableview.ColumnGroup4HeaderLayer;
import org.eclipse.set.feature.table.abstracttableview.NatTableColumnGroupHelper;
import org.eclipse.set.model.tablemodel.ColumnDescriptor;
import org.eclipse.set.model.tablemodel.CompareStateCellContent;
import org.eclipse.set.model.tablemodel.RowGroup;
import org.eclipse.set.model.tablemodel.StringCellContent;
import org.eclipse.set.model.tablemodel.TableCell;
import org.eclipse.set.model.tablemodel.TableRow;
import org.eclipse.set.model.tablemodel.extensions.ColumnDescriptorExtensions;
import org.eclipse.set.model.tablemodel.extensions.RowGroupExtensions;
import org.eclipse.set.model.tablemodel.extensions.TableExtensions;
import org.eclipse.set.model.tablemodel.extensions.TableRowExtensions;
import org.eclipse.set.ppmodel.extensions.EObjectExtensions;
import org.eclipse.set.utils.table.TableModelInstanceBodyDataProvider;

/**
 * Custom table view part for Ssls
 * 
 * @author truong
 */
public class SslsTableView extends ToolboxTableView {

	/**
	 * Ssls body data provider with special spanning handle
	 */
	private class SslsBodyDataProvider
			extends TableModelInstanceBodyDataProvider {
		private final Map<Integer, ColumnDescriptor> leaves;

		public SslsBodyDataProvider(final int propertyCount,
				final List<TableRow> instances) {
			super(propertyCount, instances);
			final RowGroup group = TableRowExtensions
					.getGroup(instances.getFirst());
			leaves = ColumnDescriptorExtensions
					.getLeaves(RowGroupExtensions.getTable(group)
							.getColumndescriptors()
							.getFirst())
					.stream()
					.collect(Collectors.toMap(
							col -> Integer.valueOf(
									SslsColumns.colPositionFromStringToInt(
											col.getColumnPosition()) - 1),
							col -> col));
		}

		@Override
		public DataCell getCellByPosition(final int column, final int row) {
			final int startColumnPosition = getStartColumnPosition(column, row);
			final int spanColumn = getColumnSpan(startColumnPosition, row);
			final int rowStartPosition = getRowStartPosition(column, row);
			final int rowSpan = getRowSpan(column, row);
			return new DataCell(startColumnPosition, rowStartPosition,
					spanColumn, rowSpan);
		}

		@Override
		public Object getDataValue(final int columnIndex, final int rowIndex) {
			final String value = EObjectExtensions
					.getNullableObject(filteredInstances, rows -> {
						final TableRow row = rows.get(rowIndex);
						final TableCell tableCell = row.getCells()
								.get(columnIndex);
						if (tableCell
								.getContent() instanceof final CompareStateCellContent compareCellContent
								&& compareCellContent
										.getNewValue() instanceof final StringCellContent stringContent) {
							final String seperator = compareCellContent
									.getSeparator() == null //
											? stringContent
													.getSeparator() == null //
															? System.lineSeparator() //
															: stringContent
																	.getSeparator() //
											: compareCellContent.getSeparator();
							return stringContent.getValue()
									.stream()
									.collect(Collectors.joining(seperator));
						}
						return null;
					})
					.orElse(null);
			if (value == null) {
				logger.debug("column={} row={} is empty", //$NON-NLS-1$
						Integer.valueOf(columnIndex),
						Integer.valueOf(rowIndex));
				return NULL_VALUE;
			}
			return value;
		}

		@SuppressWarnings("boxing")
		private boolean isMergeable(final int colIndexA, final int colIndexB,
				final int rowIndex) {
			final ColumnDescriptor colA = leaves.get(colIndexA);
			final ColumnDescriptor colB = leaves.get(colIndexB);
			if (colA != null && colB != null && colA.isUnit()
					&& colB.isUnit()) {
				return isColumnGroupMergeable(colA.getParent(),
						colB.getParent(), rowIndex);
			}
			return false;
		}

		private boolean isColumnGroupMergeable(final ColumnDescriptor colA,
				final ColumnDescriptor colB, final int row) {
			// Both column should be enable column merge and the columns
			// different
			// group should not be merge
			if (ColumnDescriptorExtensions.isRoot(colA.getParent())
					|| colA.getParent() != colB.getParent()) {
				return false;
			}
			// The rows with even index are the signal label row
			return row % 2 == 0;
		}

		protected int getStartColumnPosition(final int columnPosition,
				final int rowPosition) {
			int columnPos;
			for (columnPos = columnPosition; columnPos >= 0; columnPos--) {
				if (columnPos <= 0 || !isMergeable(columnPosition,
						columnPosition - 1, rowPosition)) {
					break;
				}
			}
			return columnPos;
		}

		protected int getColumnSpan(final int columnPosition,
				final int rowPosition) {
			int span = 1;
			int pos = columnPosition;
			while (pos < getColumnCount() - 1
					&& isMergeable(pos, pos + 1, rowPosition)) {
				span++;
				pos++;
			}
			return span;
		}

		protected int getRowStartPosition(final int columnPosition,
				final int rowPosition) {
			return rowPosition % 2 != 0 && columnPosition == 0 ? rowPosition - 1
					: rowPosition;
		}

		protected int getRowSpan(final int columnPosition,
				final int rowPosition) {
			return rowPosition % 2 == 0 && columnPosition == 0 ? 2 : 1;
		}
	}

	@Override
	protected void applyTheme(final ColumnDescriptor root) {
		natTable.setTheme(new SslsThemeConfiguration(natTable,
				tableLayers.columnHeaderDataLayer(),
				tableLayers.bodyDataLayer(), tableLayers.gridLayer(), root,
				tableLayers.bodyDataLayer(), bodyDataProvider,
				getDialogService()));
	}

	@Override
	protected TableModelInstanceBodyDataProvider getSpaningDataProvider() {
		return new SslsBodyDataProvider(TableExtensions.getPropertyCount(table),
				tableInstances);
	}

	@Override
	protected ColumnGroup4HeaderLayer createGroupHeaderLayer(
			final ColumnHeaderLayer columnHeaderLayer,
			final ColumnDescriptor rootColumnDescriptor,
			final SelectionLayer selectionLayer) {
		final ColumnGroup4HeaderLayer group4HeaderLayer = super.createGroupHeaderLayer(
				columnHeaderLayer, rootColumnDescriptor, selectionLayer);
		final Set<String> signalingBlockColumnLabel = ColumnDescriptorExtensions
				.getLeaves(rootColumnDescriptor)
				.stream()
				.map(ColumnDescriptor::getParent)
				.filter(col -> col.getColumnPosition() != null
						&& SslsColumns.SIGNALING_BLOCK_COLUMNS
								.contains(col.getColumnPosition()))
				.map(ColumnDescriptor::getLabel)
				.collect(Collectors.toSet());

		group4HeaderLayer.getColumnGroupHeaderLayer()
				.setConfigLabelAccumulator(
						(configLabels, columnPosition, rowPosition) -> {
							final Object dataValue = group4HeaderLayer
									.getColumnGroupHeaderLayer()
									.getDataValueByPosition(columnPosition,
											rowPosition);

							if (dataValue != null
									&& dataValue instanceof final String label
									&& signalingBlockColumnLabel
											.contains(label.replace(
													NatTableColumnGroupHelper.ZERO_WIDTH_SPACE,
													""))) { //$NON-NLS-1$
								configLabels.addLabel(
										SslsThemeConfiguration.NATTABLE_VERTICAL_CELL);
							}
						});
		return group4HeaderLayer;
	}

	@Override
	protected IConfigLabelAccumulator addTableCellLabelConfig() {
		return (final LabelStack configLabels, final int columnPosition,
				final int rowPosition) -> {
			if (columnPosition == 0) {
				configLabels.addLabel(
						SslsThemeConfiguration.SSLS_FIRST_COLUMN_CELL);
				return;
			}
			configLabels.addLabel(SslsThemeConfiguration.SSLS_TABLE_CELL);
		};
	}

	@Override
	protected void export() {
		getDialogService().openInformation(getToolboxShell(), getViewTitle(),
				"Aktuell kann Ssls Table nicht exportieren!"); //$NON-NLS-1$
	}
}
