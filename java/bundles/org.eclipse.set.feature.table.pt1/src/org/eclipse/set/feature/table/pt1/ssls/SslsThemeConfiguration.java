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

import org.eclipse.nebula.widgets.nattable.NatTable;
import org.eclipse.nebula.widgets.nattable.config.CellConfigAttributes;
import org.eclipse.nebula.widgets.nattable.config.IConfigRegistry;
import org.eclipse.nebula.widgets.nattable.data.IDataProvider;
import org.eclipse.nebula.widgets.nattable.grid.layer.GridLayer;
import org.eclipse.nebula.widgets.nattable.layer.AbstractLayer;
import org.eclipse.nebula.widgets.nattable.layer.DataLayer;
import org.eclipse.nebula.widgets.nattable.painter.cell.ICellPainter;
import org.eclipse.nebula.widgets.nattable.painter.cell.TextPainter;
import org.eclipse.nebula.widgets.nattable.painter.cell.VerticalTextPainter;
import org.eclipse.nebula.widgets.nattable.painter.cell.decorator.BeveledBorderDecorator;
import org.eclipse.nebula.widgets.nattable.style.CellStyleAttributes;
import org.eclipse.nebula.widgets.nattable.style.DisplayMode;
import org.eclipse.nebula.widgets.nattable.style.HorizontalAlignmentEnum;
import org.eclipse.nebula.widgets.nattable.style.Style;
import org.eclipse.nebula.widgets.nattable.util.GUIHelper;
import org.eclipse.set.core.services.dialog.DialogService;
import org.eclipse.set.feature.table.abstracttableview.ToolboxTableModelThemeConfiguration;
import org.eclipse.set.model.tablemodel.ColumnDescriptor;
import org.eclipse.set.nattable.utils.PlanProTableCellPainter;
import org.eclipse.set.utils.SetImages;
import org.eclipse.swt.graphics.Image;

/**
 * 
 */
public class SslsThemeConfiguration
		extends ToolboxTableModelThemeConfiguration {
	static final String NATTABLE_VERTICAL_CELL = "VERTICAL_CELL"; //$NON-NLS-1$
	static final String SSLS_TABLE_CELL = "SSLS_TABLE_CELL"; //$NON-NLS-1$

	static final String SSLS_FIRST_COLUMN_CELL = "SSLS_FIRST_COLUMN_CELL"; //$NON-NLS-1$

	/**
	 * @param natTable
	 *            the {@link NatTable}
	 * @param headerLayer
	 *            the
	 * @param dataLayer
	 *            {@link DataLayer}
	 * @param gridLayer
	 *            the {@link GridLayer}
	 * @param heading
	 *            the root column descriptor
	 * @param bodyLayer
	 *            the body layer
	 * @param bodyDataProvider
	 *            the {@link IDataProvider}
	 * @param dialogService
	 *            the {@link DialogService}
	 */
	public SslsThemeConfiguration(final NatTable natTable,
			final AbstractLayer headerLayer, final DataLayer dataLayer,
			final GridLayer gridLayer, final ColumnDescriptor heading,
			final AbstractLayer bodyLayer, final IDataProvider bodyDataProvider,
			final DialogService dialogService) {
		super(natTable, headerLayer, dataLayer, gridLayer, heading, bodyLayer,
				bodyDataProvider, dialogService);
	}

	@Override
	public void configureRegistry(final IConfigRegistry configRegistry) {
		super.configureRegistry(configRegistry);
		registerSslsHeaderStyle(configRegistry);
		registerSslsTableCellStyle(configRegistry);
		registerSslsTableCellLeftAlginStyle(configRegistry);
	}

	private static void registerSslsHeaderStyle(
			final IConfigRegistry configRegistry) {
		final BeveledBorderDecorator verticalPainter = new BeveledBorderDecorator(
				new VerticalTextPainter(false, true, true));
		registerCellPainter(configRegistry, verticalPainter,
				NATTABLE_VERTICAL_CELL);
	}

	private void registerSslsTableCellStyle(
			final IConfigRegistry configRegistry) {
		configRegistry.registerConfigAttribute(CellConfigAttributes.CELL_STYLE,
				getRedTextStyle(), DisplayMode.NORMAL, SSLS_TABLE_CELL);
		registerCellPainter(configRegistry, createTableCellPainter(),
				SSLS_TABLE_CELL);
	}

	private void registerSslsTableCellLeftAlginStyle(
			final IConfigRegistry configRegistry) {
		final Style redText = getRedTextStyle();
		redText.setAttributeValue(CellStyleAttributes.HORIZONTAL_ALIGNMENT,
				HorizontalAlignmentEnum.LEFT);
		configRegistry.registerConfigAttribute(CellConfigAttributes.CELL_STYLE,
				redText, DisplayMode.NORMAL, SSLS_FIRST_COLUMN_CELL);

		registerCellPainter(configRegistry, createTableCellPainter(),
				SSLS_FIRST_COLUMN_CELL);
	}

	private ICellPainter createTableCellPainter() {
		final Image yellowWarningImage = createImage(resourceManager,
				SetImages.WARNING_YELLOW);
		final Image redWarningImage = createImage(resourceManager,
				SetImages.WARNING_RED);
		final Image blackWarningImage = createImage(resourceManager,
				SetImages.IC_WARNING_BLACK_18DP_1X);
		return new PlanProTableCellPainter(new TextPainter(false, false),
				yellowWarningImage, redWarningImage, blackWarningImage);
	}

	private static void registerCellPainter(
			final IConfigRegistry configRegistry,
			final ICellPainter cellPainter, final String label) {
		for (final DisplayMode mode : DisplayMode.values()) {
			configRegistry.registerConfigAttribute(
					CellConfigAttributes.CELL_PAINTER, cellPainter, mode,
					label);
		}
	}

	private static Style getRedTextStyle() {
		final Style redText = new Style();
		redText.setAttributeValue(CellStyleAttributes.FOREGROUND_COLOR,
				GUIHelper.COLOR_RED);
		return redText;
	}
}
