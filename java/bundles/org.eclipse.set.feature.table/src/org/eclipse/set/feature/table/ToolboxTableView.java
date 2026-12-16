/**
 * Copyright (c) 2016 DB Netz AG and others.
 *
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v2.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v20.html
 */
package org.eclipse.set.feature.table;

import static org.eclipse.set.feature.table.abstracttableview.ToolboxTableModelThemeConfiguration.toPixel;

import java.lang.reflect.InvocationTargetException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.lang3.ThreadUtils;
import org.eclipse.core.runtime.Assert;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.e4.core.services.nls.Translation;
import org.eclipse.e4.ui.di.UISynchronize;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.emf.common.command.CommandStackListener;
import org.eclipse.emf.common.util.ECollections;
import org.eclipse.jface.layout.GridDataFactory;
import org.eclipse.nebula.widgets.nattable.NatTable;
import org.eclipse.nebula.widgets.nattable.config.ConfigRegistry;
import org.eclipse.nebula.widgets.nattable.data.IDataProvider;
import org.eclipse.nebula.widgets.nattable.filterrow.FilterRowHeaderComposite;
import org.eclipse.nebula.widgets.nattable.filterrow.IFilterStrategy;
import org.eclipse.nebula.widgets.nattable.grid.data.DefaultColumnHeaderDataProvider;
import org.eclipse.nebula.widgets.nattable.grid.data.DefaultCornerDataProvider;
import org.eclipse.nebula.widgets.nattable.grid.data.DefaultRowHeaderDataProvider;
import org.eclipse.nebula.widgets.nattable.grid.layer.ColumnHeaderLayer;
import org.eclipse.nebula.widgets.nattable.grid.layer.CornerLayer;
import org.eclipse.nebula.widgets.nattable.grid.layer.GridLayer;
import org.eclipse.nebula.widgets.nattable.grid.layer.RowHeaderLayer;
import org.eclipse.nebula.widgets.nattable.group.ColumnGroupGroupHeaderLayer;
import org.eclipse.nebula.widgets.nattable.group.ColumnGroupHeaderLayer;
import org.eclipse.nebula.widgets.nattable.group.ColumnGroupModel;
import org.eclipse.nebula.widgets.nattable.group.config.DefaultColumnGroupHeaderLayerConfiguration;
import org.eclipse.nebula.widgets.nattable.layer.DataLayer;
import org.eclipse.nebula.widgets.nattable.layer.ILayer;
import org.eclipse.nebula.widgets.nattable.layer.LabelStack;
import org.eclipse.nebula.widgets.nattable.layer.SpanningDataLayer;
import org.eclipse.nebula.widgets.nattable.layer.cell.DataCell;
import org.eclipse.nebula.widgets.nattable.layer.cell.IConfigLabelAccumulator;
import org.eclipse.nebula.widgets.nattable.layer.cell.ILayerCell;
import org.eclipse.nebula.widgets.nattable.painter.cell.decorator.CustomLineBorderDecorator;
import org.eclipse.nebula.widgets.nattable.resize.command.RowHeightResetCommand;
import org.eclipse.nebula.widgets.nattable.selection.SelectionLayer;
import org.eclipse.nebula.widgets.nattable.viewport.command.ShowRowInViewportCommand;
import org.eclipse.set.basis.FreeFieldInfo;
import org.eclipse.set.basis.OverwriteHandling;
import org.eclipse.set.basis.constants.Events;
import org.eclipse.set.basis.constants.ExportType;
import org.eclipse.set.basis.constants.TableType;
import org.eclipse.set.basis.constants.ToolboxConstants;
import org.eclipse.set.basis.constants.ToolboxViewState;
import org.eclipse.set.basis.extensions.MApplicationElementExtensions;
import org.eclipse.set.basis.guid.Guid;
import org.eclipse.set.basis.table.OperationalAreaEnum;
import org.eclipse.set.basis.table.OperationalAreaEnum.OperationalAreaObject;
import org.eclipse.set.core.services.Services;
import org.eclipse.set.core.services.configurationservice.UserConfigurationService;
import org.eclipse.set.feature.table.abstracttableview.ColumnGroup4HeaderLayer;
import org.eclipse.set.feature.table.abstracttableview.ColumnGroupGroupGroupHeaderLayer;
import org.eclipse.set.feature.table.abstracttableview.NatTableColumnGroupHelper;
import org.eclipse.set.feature.table.abstracttableview.ToolboxTableModelThemeConfiguration;
import org.eclipse.set.feature.table.messages.Messages;
import org.eclipse.set.feature.table.messages.MessagesWrapper;
import org.eclipse.set.model.planpro.Basisobjekte.Ur_Objekt;
import org.eclipse.set.model.planpro.PlanPro.Container_AttributeGroup;
import org.eclipse.set.model.tablemodel.ColumnDescriptor;
import org.eclipse.set.model.tablemodel.CompareTableCellContent;
import org.eclipse.set.model.tablemodel.PlanCompareRow;
import org.eclipse.set.model.tablemodel.PlanCompareRowType;
import org.eclipse.set.model.tablemodel.RowGroup;
import org.eclipse.set.model.tablemodel.Table;
import org.eclipse.set.model.tablemodel.TableCell;
import org.eclipse.set.model.tablemodel.TableRow;
import org.eclipse.set.model.tablemodel.extensions.ColumnDescriptorExtensions;
import org.eclipse.set.model.tablemodel.extensions.Headings;
import org.eclipse.set.model.tablemodel.extensions.TableCellExtensions;
import org.eclipse.set.model.tablemodel.extensions.TableExtensions;
import org.eclipse.set.model.tablemodel.extensions.TableRowExtensions;
import org.eclipse.set.model.titlebox.Titlebox;
import org.eclipse.set.ppmodel.extensions.utils.PlanProToFreeFieldTransformation;
import org.eclipse.set.ppmodel.extensions.utils.PlanProToTitleboxTransformation;
import org.eclipse.set.services.export.ExportService;
import org.eclipse.set.services.export.TableCompileService;
import org.eclipse.set.services.table.TableService;
import org.eclipse.set.services.table.TableService.TableRendererUtil;
import org.eclipse.set.services.table.TableStatus;
import org.eclipse.set.utils.BasePart;
import org.eclipse.set.utils.RefreshAction;
import org.eclipse.set.utils.SelectableAction;
import org.eclipse.set.utils.events.ContainerDataChanged;
import org.eclipse.set.utils.events.DefaultToolboxEventHandler;
import org.eclipse.set.utils.events.JumpToSiteplanEvent;
import org.eclipse.set.utils.events.JumpToSourceLineEvent;
import org.eclipse.set.utils.events.JumpToTableEvent;
import org.eclipse.set.utils.events.SelectedOperationalAreaChangedEvent;
import org.eclipse.set.utils.events.TableDataChangeEvent;
import org.eclipse.set.utils.events.ToolboxEventHandler;
import org.eclipse.set.utils.events.ToolboxEvents;
import org.eclipse.set.utils.exception.ExceptionHandler;
import org.eclipse.set.utils.table.BodyLayerStack;
import org.eclipse.set.utils.table.Pt1TableChangeProperties;
import org.eclipse.set.utils.table.TableInfo;
import org.eclipse.set.utils.table.TableInfo.Pt1TableCategory;
import org.eclipse.set.utils.table.TableModelInstanceBodyDataProvider;
import org.eclipse.set.utils.table.menu.TableMenuService;
import org.eclipse.set.utils.table.sorting.AbstractCompareWithDependencyOnServiceCriterion;
import org.eclipse.set.utils.table.sorting.TableRowGroupComparator;
import org.eclipse.swt.events.SelectionEvent;
import org.eclipse.swt.widgets.Composite;
import org.osgi.service.event.Event;
import org.osgi.service.event.EventHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.Lists;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.inject.Inject;

/**
 * View class for all toolbox table views. This class is responsible for
 * creating the actual nattable with all its layers.
 * 
 * @author rumpf
 */
public class ToolboxTableView extends BasePart {

	protected record TableLayers(BodyLayerStack bodyLayerStack,
			SpanningDataLayer bodyDataLayer, DataLayer columnHeaderDataLayer,
			ILayer headerLayer, RowHeaderLayer rowHeaderLayer,
			GridLayer gridLayer) {
		public SelectionLayer selectionLayer() {
			return bodyLayerStack.getSelectionLayer();
		}
	}

	protected static final int DEBUG_WIDTH_CORRECTION = 0;

	static final Logger logger = LoggerFactory
			.getLogger(ToolboxTableView.class);

	@Inject
	private TableCompileService compileService;

	@Inject
	private ExportService exportService;
	protected NatTable natTable;

	protected TableLayers tableLayers;

	protected final List<TableRow> tableInstances = Lists.newLinkedList();

	private ToolboxEventHandler<JumpToTableEvent> tableSelectRowHandler;
	private ToolboxEventHandler<TableDataChangeEvent> tableDataChangeHandler;
	private ToolboxEventHandler<SelectedOperationalAreaChangedEvent> selectionControlAreaHandler;
	private int scrollToPositionRequested = -1;
	private ToolboxTableFootnoteView tableFooting;
	@Inject
	@Translation
	Messages messages;

	@Inject
	UISynchronize sync;

	protected Table table;

	@Inject
	protected TableService tableService;

	@Inject
	TableMenuService tableMenuService;

	@Inject
	UserConfigurationService userConfigService;

	protected TableType tableType;

	protected Optional<Set<String>> operationalAreaIds;

	/**
	 * this injection is only needed to invoke the call of the respective
	 * context function which will lead to registration of the messages as an
	 * osgi service. DON'T DELETE UNLESS YOU KNOW WHAT YOU ARE DOING ;-)
	 */
	@Inject
	MessagesWrapper wrapper;

	protected TableModelInstanceBodyDataProvider bodyDataProvider;

	private EventHandler secondaryPlanningLoadedHandler;
	protected TableInfo tableInfo;

	private OperationalAreaEnum operationalAreaType;

	/**
	 * constructor
	 */
	public ToolboxTableView() {
		super();
	}

	@Override
	public TableType getTableType() {
		return tableType;
	}

	private FreeFieldInfo getFreeFieldInfo() {
		final PlanProToFreeFieldTransformation planProToFreeField = PlanProToFreeFieldTransformation
				.create(getSessionService());
		return planProToFreeField.transform();
	}

	private Path getAttachmentPath(final String guid) {
		try {
			return getModelSession().getToolboxFile()
					.getMediaPath(Guid.create(guid));
		} catch (final UnsupportedOperationException e) {
			return null; // .ppxml-Files do not support attachments
		}
	}

	private Titlebox getTitlebox() {
		final PlanProToTitleboxTransformation planProToTitlebox = new PlanProToTitleboxTransformation(
				getSessionService());
		return planProToTitlebox.transform(tableInfo.nameInfo(),
				this::getAttachmentPath);
	}

	private boolean isDisplayedDataAffected(
			final Container_AttributeGroup container) {
		if (tableType == TableType.DIFF) {
			return true;
		}
		return getModelSession()
				.getContainer(tableType.getContainerForTable()) == container;
	}

	private void outdatedUpdate() {
		if (isOutdated()) {
			updateTableView(Collections.emptyList());
			setOutdated(false);
		}
	}

	private String extractShortcut() {
		return tableService.extractShortcut(getToolboxPart().getElementId());
	}

	@PostConstruct
	protected void postConstruct() {
		tableSelectRowHandler = new DefaultToolboxEventHandler<>() {
			@Override
			public void accept(final JumpToTableEvent t) {
				tableSelectRowHandler(t);
			}
		};

		ToolboxEvents.subscribe(getBroker(), JumpToTableEvent.class,
				tableSelectRowHandler);

		tableDataChangeHandler = new DefaultToolboxEventHandler<>() {
			@Override
			public void accept(final TableDataChangeEvent t) {
				if (!t.getProperties().isEmpty()
						&& t.getProperties()
								.getFirst() instanceof Pt1TableChangeProperties
						&& t.getTableShortcut()
								.equalsIgnoreCase(extractShortcut())) {
					bodyDataProvider.updateContent(row -> tableService
							.fillDelayCells(row, t.getProperties()
									.stream()
									.map(Pt1TableChangeProperties.class::cast)
									.toList(), tableType));
					natTable.refresh();
				}
			}
		};
		ToolboxEvents.subscribe(getBroker(), TableDataChangeEvent.class,
				tableDataChangeHandler, TableDataChangeEvent.TOPIC);

		selectionControlAreaHandler = new DefaultToolboxEventHandler<>() {
			@Override
			public void accept(final SelectedOperationalAreaChangedEvent t) {
				// Check if current table belong to the operational event
				if (t.getOperationalAreaType() == operationalAreaType) {
					final Set<OperationalAreaObject> operationalAreas = t
							.getOperationalAreas();
					// When the combo value: all content was selected then
					// operational areas is empty and planing area ignored is
					// true
					if (operationalAreas.isEmpty()
							&& t.isPlanningAreaIgnored()) {
						operationalAreaIds = Optional.empty();
						// When the combo value: planing area was selected
					} else if (operationalAreas.isEmpty()) {
						operationalAreaIds = Optional
								.of(Collections.emptySet());
					} else {
						operationalAreaIds = Optional
								.of(operationalAreas.stream()
										.map(OperationalAreaObject::areaId)
										.collect(Collectors.toSet()));
						final TableStatus tableStatus = tableService
								.getTablesStatus(tableInfo.category())
								.getOrDefault(tableInfo, null);
						if (tableStatus != null) {
							tableStatus.reset();
						}
					}
					tableType = t.getTableType();
					updateTableView(Pt1TableCategory
							.getTableCategoriesByOperationalArea(
									operationalAreaType));
				}

			}
		};

		ToolboxEvents.subscribe(getBroker(),
				SelectedOperationalAreaChangedEvent.class,
				selectionControlAreaHandler);

		secondaryPlanningLoadedHandler = this::comparePlaningLoadedHandler;
		getBroker().subscribe(Events.COMPARE_PLAN_COMPLETE_LOADED,
				secondaryPlanningLoadedHandler);
	}

	protected void comparePlaningLoadedHandler(final Event event) {
		if (!event.getTopic()
				.equalsIgnoreCase(Events.COMPARE_PLAN_COMPLETE_LOADED)) {
			return;
		}
		updateTableView(Arrays.asList(Pt1TableCategory.values()));
	}

	@Override
	@PreDestroy
	protected void preDestroy() {
		super.preDestroy();
		logger.trace("preDestroy"); //$NON-NLS-1$ LOG
		ToolboxEvents.unsubscribe(getBroker(), tableSelectRowHandler);
		ToolboxEvents.unsubscribe(getBroker(), tableDataChangeHandler);
		ToolboxEvents.unsubscribe(getBroker(), selectionControlAreaHandler);
		getBroker().unsubscribe(secondaryPlanningLoadedHandler);
		getBroker().send(Events.CLOSE_PART, extractShortcut());
	}

	private void tableSelectRowHandler(final JumpToTableEvent event) {
		// IMPROVE: here should be check, if the table is target of jump event.
		// Currently can't check this, because the jump event from siteplan no
		// contain target table.
		// Determine the row by searching for the leading object
		final int rowIndex = TableExtensions
				.getLeadingObjectRowIndexByGUID(table, event.getSearchKey());
		if (rowIndex == -1) {
			return;
		}

		// Select the row
		tableLayers.bodyLayerStack.getSelectionLayer()
				.selectRow(0, rowIndex, false, false);
		scrollToPositionRequested = rowIndex;
	}

	/**
	 * transform the current planpro model to the specific view table model.
	 * 
	 * @param elementId
	 *            the element id of the part
	 * 
	 * @return the table view model
	 */
	protected Table transformToTableModel() {
		return tableService.createDiffTable(tableInfo, tableType,
				operationalAreaIds, true);
	}

	private void updateTableView(final List<Pt1TableCategory> tableCategories) {
		tableService.updateTable(this, tableCategories, new TableRendererUtil(
				this::transformToTableModel, transformedTable -> {
					if (transformedTable == null) {
						return;
					}
					showErroneousTableStatus();
					updateModel(getToolboxPart(), transformedTable);
					natTable.doCommand(new RowHeightResetCommand());
					natTable.refresh();
					updateButtons();

					// Update footnotes
					tableFooting.updateFootnotes(transformedTable);
					// Update widget layout
					natTable.getParent().layout();
				}));
	}

	@Override
	protected void createView(final Composite parent) {
		tableInfo = tableService.getTableInfo(this);
		// initialize table type
		tableType = getModelSession().getTableType();
		operationalAreaType = tableInfo.getOperationalAreaType();
		operationalAreaIds = operationalAreaType == null ? Optional.empty()
				: getModelSession()
						.getSelectedOperationalAreasId(operationalAreaType);

		tableService.updateTable(this, Collections.emptyList(),
				new TableRendererUtil(this::transformToTableModel,
						transformedTable -> {
							if (transformedTable == null) {
								return;
							}
							updateModel(getToolboxPart(), transformedTable);
						}));

		// if the table was not created (possibly the creation was canceled by
		// the user), we stop here with creating the view
		if (table == null) {
			return;
		}
		showErroneousTableStatus();
		subcribeTriggerResortEvent();

		final ColumnDescriptor rootColumnDescriptor = table
				.getColumndescriptors()
				.get(0);

		if (logger.isDebugEnabled()) {
			// PLANPRO-1916: create time-expensive debug text only in this case
			logger.info(Headings.getTreeString(rootColumnDescriptor));
			logger.info(
					Headings.getWidthTestCsv(rootColumnDescriptor, input -> {
						if (input == null) {
							return Integer.valueOf(0);
						}
						return Integer.valueOf(toPixel(input.floatValue())
								+ DEBUG_WIDTH_CORRECTION);
					}));
		}

		// Body layer stack
		// create the bodydataProvider. this cannot happen in the constructor as
		// the abstract constructor is called before the subclass constructor
		// is called
		Assert.isNotNull(tableInstances);
		bodyDataProvider = getSpaningDataProvider();

		final SpanningDataLayer bodyDataLayer = new SpanningDataLayer(
				bodyDataProvider);

		final BodyLayerStack bodyLayerStack = new BodyLayerStack(bodyDataLayer);

		bodyLayerStack.freezeColumns(tableService.getFixedColumns(tableInfo));

		final SelectionLayer selectionLayer = bodyLayerStack
				.getSelectionLayer();

		// column header stack
		final IDataProvider columnHeaderDataProvider = new DefaultColumnHeaderDataProvider(
				ColumnDescriptorExtensions
						.getColumnLabels(rootColumnDescriptor));
		final DataLayer columnHeaderDataLayer = new DataLayer(
				columnHeaderDataProvider);
		final ColumnHeaderLayer columnHeaderLayer = new ColumnHeaderLayer(
				columnHeaderDataLayer, bodyLayerStack,
				bodyLayerStack.getSelectionLayer());
		final boolean anyMatch = existsColumnGroup(rootColumnDescriptor);
		// IMPROVE: The table header level should be determined automatically,
		// and the corresponding header layers should be created accordingly. At
		// present, only tables with 1, 2, or 4 levels are supported.
		ILayer headerLayer = anyMatch
				? createGroupHeaderLayer(columnHeaderLayer,
						rootColumnDescriptor, selectionLayer)
				: createHeaderLayer(columnHeaderLayer, rootColumnDescriptor,
						selectionLayer);
		final IDataProvider rowHeaderDataProvider = new DefaultRowHeaderDataProvider(
				bodyDataProvider);
		final DataLayer rowHeaderDataLayer = new DataLayer(
				rowHeaderDataProvider, 40, 20);
		final RowHeaderLayer rowHeaderLayer = new RowHeaderLayer(
				rowHeaderDataLayer, bodyLayerStack,
				bodyLayerStack.getSelectionLayer());

		if (tableService.enableFiltering(tableInfo)) {
			final ConfigRegistry configRegistry = new ConfigRegistry();
			headerLayer = new FilterRowHeaderComposite<>(
					new FilterStrategy<>(bodyDataProvider), headerLayer,
					columnHeaderDataLayer.getDataProvider(), configRegistry);
		}

		// Corner Layer stack
		final DefaultCornerDataProvider cornerDataProvider = new DefaultCornerDataProvider(
				columnHeaderDataProvider, rowHeaderDataProvider);
		final DataLayer cornerDataLayer = new DataLayer(cornerDataProvider);
		final CornerLayer cornerLayer = new CornerLayer(cornerDataLayer,
				rowHeaderLayer, headerLayer);

		// gridlayer
		final GridLayer gridLayer = new GridLayer(bodyLayerStack, headerLayer,
				rowHeaderLayer, cornerLayer);
		tableLayers = new TableLayers(bodyLayerStack, bodyDataLayer,
				columnHeaderDataLayer, headerLayer, rowHeaderLayer, gridLayer);
		natTable = new NatTable(parent, gridLayer, false);
		GridDataFactory.fillDefaults()
				.grab(true, true)
				.minSize(-1, 500)
				.applyTo(natTable);
		configureNatTable(rootColumnDescriptor);

		// display footnotes
		tableFooting = new ToolboxTableFootnoteView(parent);
		tableFooting.updateFootnotes(table);
		// export action
		getBanderole().setExportAction(new SelectableAction() {
			@Override
			public String getText() {
				return messages.ToolboxTableView_Export;
			}

			@Override
			public void selected(final SelectionEvent e) {
				export();
			}
		});

		// update buttons
		final CommandStackListener commandStackListener = event -> sync
				.syncExec(this::updateButtons);
		getModelSession().getEditingDomain()
				.getCommandStack()
				.addCommandStackListener(commandStackListener);

		natTable.addDisposeListener(
				event -> getModelSession().getEditingDomain()
						.getCommandStack()
						.removeCommandStackListener(commandStackListener));

		natTable.addPaintListener(e -> {
			if (scrollToPositionRequested != -1) {
				natTable.doCommand(new ShowRowInViewportCommand(
						scrollToPositionRequested));
				scrollToPositionRequested = -1;
			}
		});

		updateButtons();
	}

	protected void configureNatTable(final ColumnDescriptor root) {
		final SelectionLayer selectionLayer = tableLayers.selectionLayer();
		addMenuItems();
		configureSearch();
		natTable.addConfiguration(tableMenuService
				.createMenuConfiguration(natTable, selectionLayer));
		natTable.configure();
		applyTheme(root);
		configureLabels(selectionLayer);
		selectionLayer.clear();
	}

	protected void configureSearch() {
		tableLayers.bodyLayerStack
				.addSearchConfiguration(natTable.getConfigRegistry(), cell -> {
					final DataCell cellByPosition = bodyDataProvider
							.getCellByPosition(cell.getColumnPosition(),
									cell.getRowPosition());
					return TableRowExtensions.getPlainStringValue(
							tableInstances.get(cellByPosition.getRowPosition()),
							cellByPosition.getColumnPosition());
				});
	}

	protected void applyTheme(final ColumnDescriptor root) {
		natTable.setTheme(new ToolboxTableModelThemeConfiguration(natTable,
				tableLayers.columnHeaderDataLayer, tableLayers.bodyDataLayer,
				tableLayers.gridLayer, root, tableLayers.bodyLayerStack,
				bodyDataProvider, getDialogService()));

	}

	protected void configureLabels(final SelectionLayer selectionLayer) {
		tableLayers.bodyLayerStack
				.setConfigLabelAccumulator(addTableCellLabelConfig());
		selectionLayer.setConfigLabelAccumulator((final LabelStack configLabels,
				final int columnPosition,
				final int rowPosition) -> configLabels.addLabel(
						ToolboxConstants.SEARCH_CELL_DISPLAY_CONVERTER));
	}

	class FilterStrategy<T> implements IFilterStrategy<T> {

		private final TableModelInstanceBodyDataProvider tableDataProvider;

		public FilterStrategy(
				final TableModelInstanceBodyDataProvider tableDataProvider) {
			this.tableDataProvider = tableDataProvider;
		}

		@Override
		public void applyFilter(
				final Map<Integer, Object> filterIndexToObjectMap) {
			tableDataProvider.applyFilter(filterIndexToObjectMap);
			natTable.refresh();
		}

	}

	protected IConfigLabelAccumulator addTableCellLabelConfig() {
		return (final LabelStack configLabels, final int columnPosition,
				final int rowPosition) -> {
			final int rowIndexByPosition = tableLayers.bodyLayerStack
					.getRowIndexByPosition(rowPosition);
			final int columnIndexByPosition = tableLayers.bodyLayerStack
					.getColumnIndexByPosition(columnPosition);
			final TableRow tableRow = tableInstances.get(rowIndexByPosition);

			final TableCell tableCell = tableRow.getCells()
					.get(columnIndexByPosition);

			// The border of compare row should be only outside
			if (tableRow instanceof final PlanCompareRow compareRow) {
				if (compareRow
						.getRowType() == PlanCompareRowType.CHANGED_GUID_ROW) {
					configLabels.addLabel(
							ToolboxConstants.TABLE_COMPARE_CHANGED_GUID_ROW_CELL_LABEL);
				}
				if (columnIndexByPosition == 0) {
					configLabels.addLabel(
							ToolboxConstants.TABLE_COMPARE_TABLE_ROW_FIRST_CELL_LABEL);
					configLabels.addAll(List.of(
							CustomLineBorderDecorator.BOTTOM_LINE_BORDER_LABEL,
							CustomLineBorderDecorator.LEFT_LINE_BORDER_LABEL,
							CustomLineBorderDecorator.TOP_LINE_BORDER_LABEL));
				} else if (columnIndexByPosition == tableRow.getCells().size()
						- 1) {
					configLabels.addLabel(
							ToolboxConstants.TABLE_COMPARE_TABLE_ROW_LAST_CELL_LABEL);
					configLabels.addAll(List.of(
							CustomLineBorderDecorator.BOTTOM_LINE_BORDER_LABEL,
							CustomLineBorderDecorator.RIGHT_LINE_BORDER_LABEL,
							CustomLineBorderDecorator.TOP_LINE_BORDER_LABEL));
				} else {
					configLabels.addLabel(
							ToolboxConstants.TABLE_COMPARE_TABLE_ROW_CELL_LABEL);
					configLabels.addAll(List.of(
							CustomLineBorderDecorator.BOTTOM_LINE_BORDER_LABEL,
							CustomLineBorderDecorator.TOP_LINE_BORDER_LABEL));
				}
			} else if (tableCell
					.getContent() instanceof CompareTableCellContent) {
				configLabels.addLabel(
						ToolboxConstants.TABLE_COMPARE_TABLE_CELL_LABEL);
			}

			if (TableCellExtensions.getFormat(tableCell)
					.isTopologicalCalculation()) {
				configLabels.addLabel(ToolboxConstants.TABLE_TOPOLOGICAL_CELL);
			}
		};
	}

	private boolean existsColumnGroup(final ColumnDescriptor columnDescriptor) {
		if (ColumnDescriptorExtensions.isRoot(columnDescriptor)) {
			return columnDescriptor.getChildren()
					.stream()
					.anyMatch(this::existsColumnGroup);
		}

		if (ColumnDescriptorExtensions.isLeaf(columnDescriptor)) {
			return false;
		}

		if (columnDescriptor.getChildren().size() > 1) {
			return true;
		}

		return existsColumnGroup(columnDescriptor.getChildren().getFirst());
	}

	private ILayer createHeaderLayer(final ColumnHeaderLayer columnHeaderLayer,
			final ColumnDescriptor rootColumnDescriptor,
			final SelectionLayer selectionLayer) {
		final boolean existUnitRow = ColumnDescriptorExtensions
				.getLeaves(rootColumnDescriptor)
				.stream()
				.anyMatch(ColumnDescriptor::isUnit);
		final ColumnGroupModel columnGroupModel = new ColumnGroupModel();
		final ColumnGroupHeaderLayer columnGroupHeaderLayer = new ColumnGroupHeaderLayer(
				columnHeaderLayer, selectionLayer, columnGroupModel);
		if (existUnitRow) {
			NatTableColumnGroupHelper.addGroups(rootColumnDescriptor,
					columnGroupHeaderLayer);
			columnGroupHeaderLayer
					.setRowHeight(toPixel((float) ColumnDescriptorExtensions
							.getGroupRowHeight(rootColumnDescriptor)));
			final ColumnGroupModel columnGroupGroupModel = new ColumnGroupModel();
			final ColumnGroupGroupHeaderLayer columnGroupGroupHeaderLayer = new ColumnGroupGroupHeaderLayer(
					columnGroupHeaderLayer, columnGroupGroupModel);
			NatTableColumnGroupHelper.addColumnNumbers(rootColumnDescriptor,
					columnGroupGroupHeaderLayer);
			columnGroupGroupHeaderLayer
					.setRowHeight(toPixel((float) ColumnDescriptorExtensions
							.getGroupGroupRowHeight(rootColumnDescriptor)));
			return columnGroupGroupHeaderLayer;
		}

		NatTableColumnGroupHelper.addColumnNumbers(rootColumnDescriptor,
				columnGroupHeaderLayer);

		columnGroupHeaderLayer
				.setRowHeight(toPixel((float) ColumnDescriptorExtensions
						.getGroupRowHeight(rootColumnDescriptor)));
		return columnGroupHeaderLayer;
	}

	protected ColumnGroup4HeaderLayer createGroupHeaderLayer(
			final ColumnHeaderLayer columnHeaderLayer,
			final ColumnDescriptor rootColumnDescriptor,
			final SelectionLayer selectionLayer) {
		// column groups
		final ColumnGroupModel columnGroupModel = new ColumnGroupModel();
		final ColumnGroupHeaderLayer columnGroupHeaderLayer = new ColumnGroupHeaderLayer(
				columnHeaderLayer, selectionLayer, columnGroupModel);
		NatTableColumnGroupHelper.addGroups(rootColumnDescriptor,
				columnGroupHeaderLayer);
		columnGroupHeaderLayer.addConfiguration(
				new DefaultColumnGroupHeaderLayerConfiguration(columnGroupModel,
						true));
		columnGroupHeaderLayer
				.setRowHeight(toPixel((float) ColumnDescriptorExtensions
						.getGroupRowHeight(rootColumnDescriptor)));
		// column group groups
		final ColumnGroupModel columnGroupGroupModel = new ColumnGroupModel();
		final ColumnGroupGroupHeaderLayer columnGroupGroupHeaderLayer = new ColumnGroupGroupHeaderLayer(
				columnGroupHeaderLayer, columnGroupGroupModel);
		NatTableColumnGroupHelper.addGroupGroups(rootColumnDescriptor,
				columnGroupGroupHeaderLayer);
		columnGroupGroupHeaderLayer.addConfiguration(
				new DefaultColumnGroupHeaderLayerConfiguration(
						columnGroupGroupModel, true));
		columnGroupGroupHeaderLayer
				.setRowHeight(toPixel((float) ColumnDescriptorExtensions
						.getGroupGroupRowHeight(rootColumnDescriptor)));

		// column group group groups
		final ColumnGroupModel columnGroupGroupGroupModel = new ColumnGroupModel();
		final ColumnGroupGroupGroupHeaderLayer columnGroupGroupGroupHeaderLayer = new ColumnGroupGroupGroupHeaderLayer(
				columnGroupGroupHeaderLayer, columnGroupHeaderLayer,
				selectionLayer, columnGroupGroupGroupModel);
		NatTableColumnGroupHelper.addGroupGroupGroups(rootColumnDescriptor,
				columnGroupGroupGroupHeaderLayer);
		columnGroupGroupGroupHeaderLayer
				.setRowHeight(toPixel((float) ColumnDescriptorExtensions
						.getGroupGroupGroupRowHeight(rootColumnDescriptor)));

		// column group4
		final ColumnGroupModel columnGroup4Model = new ColumnGroupModel();
		final ColumnGroup4HeaderLayer columnGroup4HeaderLayer = new ColumnGroup4HeaderLayer(
				columnGroupGroupGroupHeaderLayer, columnGroupGroupHeaderLayer,
				columnGroupHeaderLayer, selectionLayer, columnGroup4Model);
		NatTableColumnGroupHelper.addColumnNumbers(rootColumnDescriptor,
				columnGroup4HeaderLayer);
		columnGroup4HeaderLayer
				.setRowHeight(toPixel((float) ColumnDescriptorExtensions
						.getGroup4RowHeight(rootColumnDescriptor)));
		return columnGroup4HeaderLayer;
	}

	@Override
	protected SelectableAction getOutdatedAction() {
		return new RefreshAction(this, e -> outdatedUpdate());
	}

	@Override
	protected void handleContainerDataChanged(final ContainerDataChanged e) {
		if (isDisplayedDataAffected(e.getContainer())) {
			setOutdated(true);
		}
	}

	@Override
	protected void updateViewContainerDataChanged(
			final List<Container_AttributeGroup> container) {
		outdatedUpdate();
	}

	protected void export() {
		final List<Thread> transformatorThreads = ThreadUtils.getAllThreads()
				.stream()
				.filter(t -> t != null
						&& t.getName().startsWith(extractShortcut())
						&& t.isAlive())
				.toList();
		if (!transformatorThreads.isEmpty() && !getDialogService()
				.confirmExportNotCompleteTable(getToolboxShell())) {
			return;
		}

		// IMPROVE: we should use current table to export instead of new compile
		// currently the Excel export only INITIAL or FINAL state, therefore
		// need to new compile to take INITAL/FINAL state table
		final Map<TableType, Table> tables = compileService.compile(tableInfo,
				getModelSession(), operationalAreaIds);
		final Optional<String> optionalOutputDir = getDialogService()
				.selectDirectory(getToolboxShell(),
						userConfigService.getLastExportPath().toString());
		try {
			getDialogService().showProgress(getToolboxShell(),
					monitor -> optionalOutputDir.ifPresent(outputDir -> {
						monitor.beginTask(messages.ToolboxTableView_ExportTable,
								IProgressMonitor.UNKNOWN);
						exportService.exportTable(tables,
								ExportType.PLANNING_RECORDS, getTitlebox(),
								getFreeFieldInfo(), tableInfo, outputDir,
								getModelSession().getToolboxPaths(),
								getModelSession().getTableType(),
								OverwriteHandling
										.forUserConfirmation(path -> Boolean
												.valueOf(getDialogService()
														.confirmOverwrite(
																getToolboxShell(),
																path))),
								new ExceptionHandler(getToolboxShell(),
										getDialogService()));
					}));
			optionalOutputDir.ifPresent(outputDir -> {
				getDialogService().openDirectoryAfterExport(getToolboxShell(),
						Path.of(outputDir));
				userConfigService.setLastExportPath(Path.of(outputDir));
			});
		} catch (InvocationTargetException | InterruptedException e) {
			Thread.currentThread().interrupt();
			getDialogService().error(getToolboxShell(), e);
		}
	}

	void updateButtons() {
		getBanderole().setEnableExport(!getModelSession().isDirty());
	}

	void updateModel(final MPart part, final Table transformedTable) {
		// update banderole
		getBanderole().setTableType(tableType);
		table = transformedTable;
		// flag creation
		MApplicationElementExtensions.setViewState(part,
				ToolboxViewState.CREATED);

		tableInstances.clear();
		tableInstances.addAll(TableExtensions.getTableRows(table));
		if (bodyDataProvider != null) {
			bodyDataProvider.refresh();
		}
	}

	private void addMenuItems() {
		tableMenuService.addMenuItem(tableMenuService.createShowInTextViewItem(
				createJumpToSourceLineEvent(), tableLayers.selectionLayer(),
				rowPosition -> getRowReferenceObjectGuid(rowPosition) != null));
		tableMenuService.addMenuItem(tableMenuService.createShowInSitePlanItem(
				createJumpToSiteplanEvent(), tableLayers.selectionLayer(),
				rowPosition -> {
					final List<TableRow> tableRows = TableExtensions
							.getTableRows(table);
					final Ur_Objekt object = TableRowExtensions
							.getLeadingObject(tableRows.get(rowPosition));
					return object != null && Services.getSiteplanService()
							.isSiteplanElement(object);
				}));
	}

	protected JumpToSourceLineEvent createJumpToSourceLineEvent() {
		return new JumpToSourceLineEvent(this) {
			@Override
			public String getObjectGuid() {
				final Collection<ILayerCell> selectedCells = tableLayers
						.selectionLayer()
						.getSelectedCells();
				if (selectedCells.isEmpty()) {
					return null;
				}
				final int rowPosition = selectedCells.iterator()
						.next()
						.getRowPosition();
				final List<TableRow> tableRows = TableExtensions
						.getTableRows(table);
				return TableRowExtensions
						.getLeadingObjectGuid(tableRows.get(rowPosition));
			}
		};
	}

	protected JumpToSiteplanEvent createJumpToSiteplanEvent() {
		return new JumpToSiteplanEvent(getToolboxPart().getElementId()) {
			@Override
			public TableRow getRow() {
				final Collection<ILayerCell> selectedCells = tableLayers
						.selectionLayer()
						.getSelectedCells();
				if (selectedCells.isEmpty()) {
					return null;
				}
				final int rowPosition = selectedCells.iterator()
						.next()
						.getRowPosition();
				final List<TableRow> tableRows = TableExtensions
						.getTableRows(table);
				return tableRows.get(rowPosition);
			}
		};
	}

	private String getRowReferenceObjectGuid(final int rowPosition) {
		final List<TableRow> tableRows = TableExtensions.getTableRows(table);
		return TableRowExtensions
				.getLeadingObjectGuid(tableRows.get(rowPosition));
	}

	/**
	 * The table can contains the TableRow comparator, which need the another
	 * service to be completed, then can execute. This function will subscribe
	 * the needed event and trigger resort, when all event was triggered
	 */
	private void subcribeTriggerResortEvent() {
		final Comparator<RowGroup> comparator = tableService
				.getRowGroupComparator(tableInfo, tableType);
		if (table != null
				&& comparator instanceof final TableRowGroupComparator rowGroupComparator) {
			// This is new instance of Comparator, therefore need call sort
			// here
			// to determine the waiting on another service criterion
			ECollections.sort(table.getTablecontent().getRowgroups(),
					rowGroupComparator);
			final List<String> triggerComparisonEvent = rowGroupComparator
					.getCriteria()
					.stream()
					.filter(AbstractCompareWithDependencyOnServiceCriterion.class::isInstance)
					.map(criterion -> (AbstractCompareWithDependencyOnServiceCriterion<TableRow>) criterion)
					.filter(criterion -> !criterion
							.getTriggerComparisonEventTopic()
							.isEmpty())
					.map(AbstractCompareWithDependencyOnServiceCriterion::getTriggerComparisonEventTopic)
					.toList();
			if (triggerComparisonEvent.isEmpty()) {
				return;
			}
			final List<String> triggeredEvents = new ArrayList<>();
			triggerComparisonEvent.forEach(triggerEvent -> getBroker()
					.subscribe(triggerEvent, event -> {
						triggeredEvents.add(triggerEvent);
						if (triggeredEvents.size() == triggerComparisonEvent
								.size()
								&& triggeredEvents
										.containsAll(triggerComparisonEvent)) {
							tableService.sortTable(table, tableInfo, tableType);
							tableInstances.clear();
							tableInstances.addAll(
									TableExtensions.getTableRows(table));
							if (bodyDataProvider != null) {
								bodyDataProvider.refresh();
							}
							natTable.refresh();
						}
					}));
			if (!rowGroupComparator.getCriterionsException().isEmpty()) {
				getDialogService().openInformation(getToolboxShell(),
						getViewTitle(), messages.TableTransform_Sort_Error);
			}
		}
	}

	private void showErroneousTableStatus() {
		final TableStatus status = tableService
				.getTablesStatus(tableInfo.category())
				.getOrDefault(tableInfo, null);
		if (status == null) {
			getDialogService().error(getToolboxShell(),
					messages.TableTransform_Error_Msg);
		} else if (status.isNonTransformable()) {
			getDialogService().error(getToolboxShell(),
					messages.TableTransform_Error,
					messages.TableTransform_Error_Msg,
					status.getTransformException().get());
		} else if (!status.isSortSuccess()) {
			getDialogService().openInformation(getToolboxShell(),
					getViewTitle(), messages.TableTransform_Sort_Error);
		}
	}

	protected TableModelInstanceBodyDataProvider getSpaningDataProvider() {
		return new TableModelInstanceBodyDataProvider(
				TableExtensions.getPropertyCount(table), tableInstances);
	}
}
