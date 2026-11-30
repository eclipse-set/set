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
package org.eclipse.set.feature.export.test.xlsx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Method;

import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRichTextString;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.eclipse.set.feature.export.xlsx.ExcelExportBuilder;
import org.eclipse.set.model.tablemodel.MultiColorCellContent;
import org.eclipse.set.model.tablemodel.MultiColorContent;
import org.eclipse.set.model.tablemodel.TablemodelFactory;
import org.junit.jupiter.api.Test;

/**
 * 
 */
public class ExcelExportBuilderTest {
	ExcelExportBuilder testee;
	MultiColorCellContent multiColorCellContent;
	XSSFRichTextString richText;
	private XSSFFont defaultFont;

	@Test
	void testCreateRichTextCellForSimpleMultiColorContentCell()
			throws Exception {
		givenExcelExportBuilder();
		givenSimpleMultiColorContentCell(true);
		whenCreateMultiColorRichTextCell();
		expectSimpleMultiColorDisableRichTextCellEqual();

		givenSimpleMultiColorContentCell(false);
		whenCreateMultiColorRichTextCell();
		expectSimpleMultiColorEnableRichTextCellEqual();
	}

	@Test
	void testCreateRichTextCellForComplexeMultiColorContentCell()
			throws Exception {
		givenExcelExportBuilder();
		givenComplexMultiColorContentCell(true);
		whenCreateMultiColorRichTextCell();
		expectComplexeMultiColorDisableRichTextCellEqual();

		givenComplexMultiColorContentCell(false);
		whenCreateMultiColorRichTextCell();
		expectComplexeMultiColorEnableRichTextCellEqual();
	}

	private void expectComplexeMultiColorEnableRichTextCellEqual() {
		assertEquals(
				"ComplexTestCell: ComplexValueComplexValue - Second ComplexValueComplexValue End\r\n", //$NON-NLS-1$
				richText.toString());
		assertEquals(IndexedColors.LIGHT_ORANGE.getIndex(),
				richText.getFontAtIndex(18).getColor());
		assertEquals(IndexedColors.LIGHT_ORANGE.getIndex(),
				richText.getFontAtIndex(51).getColor());
		assertEquals(IndexedColors.BLACK.getIndex(),
				richText.getFontAtIndex(10).getColor());
		assertEquals(IndexedColors.RED.getIndex(),
				richText.getFontAtIndex(32).getColor());
		assertEquals(IndexedColors.RED.getIndex(),
				richText.getFontAtIndex(65).getColor());

	}

	private void expectComplexeMultiColorDisableRichTextCellEqual() {
		assertEquals(
				"ComplexTestCell: ComplexValue - Second ComplexValue End\r\n", //$NON-NLS-1$
				richText.toString());
		assertEquals(defaultFont, richText.getFontAtIndex(20));
		assertEquals(defaultFont, richText.getFontAtIndex(1));
		assertEquals(defaultFont, richText.getFontAtIndex(40));

	}

	private void givenComplexMultiColorContentCell(
			final boolean disableMultiColor) {
		multiColorCellContent = TablemodelFactory.eINSTANCE
				.createMultiColorCellContent();

		final MultiColorContent colorContent = TablemodelFactory.eINSTANCE
				.createMultiColorContent();
		colorContent.setFormatPlaceHolder("%s");
		colorContent.setStringFormat("ComplexTestCell: %s - Second %s End"); //$NON-NLS-1$
		colorContent.setDisableMultiColor(disableMultiColor);
		colorContent.setMultiColorValue("ComplexValue"); //$NON-NLS-1$
		multiColorCellContent.getValue().add(colorContent);

	}

	private void expectSimpleMultiColorEnableRichTextCellEqual() {
		assertEquals("SimpleTestCell: SimpleValueSimpleValue\r\n", //$NON-NLS-1$
				richText.toString());
		assertEquals(IndexedColors.LIGHT_ORANGE.getIndex(),
				richText.getFontAtIndex(18).getColor());
		assertEquals(IndexedColors.BLACK.getIndex(),
				richText.getFontAtIndex(10).getColor());
		assertEquals(IndexedColors.RED.getIndex(),
				richText.getFontAtIndex(32).getColor());
	}

	private void expectSimpleMultiColorDisableRichTextCellEqual() {
		assertEquals("SimpleTestCell: SimpleValue\r\n", richText.toString()); //$NON-NLS-1$
		assertEquals(defaultFont, richText.getFontAtIndex(10));
		assertEquals(defaultFont, richText.getFontAtIndex(1));
		assertEquals(defaultFont, richText.getFontAtIndex(17));
	}

	void givenExcelExportBuilder() throws Exception {
		testee = new ExcelExportBuilder();
		try (final XSSFWorkbook workbook = new XSSFWorkbook()) {
			final XSSFCellStyle xssfCellStyle = new XSSFCellStyle(
					workbook.getStylesSource());
			defaultFont = workbook.createFont();
			xssfCellStyle.setFont(defaultFont);
			final XSSFSheet sheet = workbook.createSheet();
			sheet.createRow(0).createCell(1).setCellStyle(xssfCellStyle);

			final Method createNewValueFontMethode = testee.getClass()
					.getDeclaredMethod("createCellNewValueFont", //$NON-NLS-1$
							XSSFWorkbook.class);
			createNewValueFontMethode.setAccessible(true);
			createNewValueFontMethode.invoke(testee, workbook);

			final Method createOldValueFontMethode = testee.getClass()
					.getDeclaredMethod("createCellOldValueFont", //$NON-NLS-1$
							XSSFWorkbook.class);
			createOldValueFontMethode.setAccessible(true);
			createOldValueFontMethode.invoke(testee, workbook);
		}

	}

	void givenSimpleMultiColorContentCell(final boolean disableMultiColor) {
		multiColorCellContent = TablemodelFactory.eINSTANCE
				.createMultiColorCellContent();

		final MultiColorContent colorContent = TablemodelFactory.eINSTANCE
				.createMultiColorContent();
		colorContent.setFormatPlaceHolder("%s"); //$NON-NLS-1$
		colorContent.setStringFormat(
				"SimpleTestCell: " + colorContent.getFormatPlaceHolder()); //$NON-NLS-1$
		colorContent.setDisableMultiColor(disableMultiColor);
		colorContent.setMultiColorValue("SimpleValue"); //$NON-NLS-1$
		multiColorCellContent.getValue().add(colorContent);
	}

	void whenCreateMultiColorRichTextCell() throws Exception {
		final Method createMultiColorRichTextCell = testee.getClass()
				.getDeclaredMethod("createRichTextCell", //$NON-NLS-1$
						MultiColorCellContent.class);
		createMultiColorRichTextCell.setAccessible(true);
		richText = (XSSFRichTextString) createMultiColorRichTextCell
				.invoke(testee, multiColorCellContent);
	}
}
