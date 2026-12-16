/**
 * Copyright (c) 2016 DB Netz AG and others.
 *
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v2.0
 * which accompanies this distribution, and is available at
 * http://www.eclipse.org/legal/epl-v20.html
 */
package org.eclipse.set.feature.table.internal;

import static org.eclipse.set.basis.extensions.MApplicationElementExtensions.isOpenPart;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.e4.core.services.events.IEventBroker;
import org.eclipse.e4.core.services.nls.Translation;
import org.eclipse.e4.ui.model.application.ui.basic.MPart;
import org.eclipse.emf.common.util.ECollections;
import org.eclipse.emf.ecore.util.EcoreUtil;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.operation.IRunnableWithProgress;
import org.eclipse.set.basis.IModelSession;
import org.eclipse.set.basis.MissingSupplier;
import org.eclipse.set.basis.cache.Cache;
import org.eclipse.set.basis.constants.ContainerType;
import org.eclipse.set.basis.constants.Events;
import org.eclipse.set.basis.constants.TableType;
import org.eclipse.set.basis.constants.ToolboxConstants;
import org.eclipse.set.basis.constants.ToolboxViewState;
import org.eclipse.set.basis.extensions.MApplicationElementExtensions;
import org.eclipse.set.basis.files.ToolboxFileRole;
import org.eclipse.set.basis.part.PartDescription;
import org.eclipse.set.basis.table.OperationalAreaEnum;
import org.eclipse.set.basis.threads.Threads;
import org.eclipse.set.core.services.Services;
import org.eclipse.set.core.services.cache.CacheService;
import org.eclipse.set.core.services.dialog.DialogService;
import org.eclipse.set.core.services.part.ToolboxPartService;
import org.eclipse.set.core.services.session.SessionService;
import org.eclipse.set.feature.table.PlanPro2TableTransformationService;
import org.eclipse.set.feature.table.messages.Messages;
import org.eclipse.set.model.tablemodel.ColumnDescriptor;
import org.eclipse.set.model.tablemodel.CompareStateCellContent;
import org.eclipse.set.model.tablemodel.CompareTableCellContent;
import org.eclipse.set.model.tablemodel.Footnote;
import org.eclipse.set.model.tablemodel.RowGroup;
import org.eclipse.set.model.tablemodel.Table;
import org.eclipse.set.model.tablemodel.TableRow;
import org.eclipse.set.model.tablemodel.TablemodelFactory;
import org.eclipse.set.model.tablemodel.extensions.FootnoteExtensions;
import org.eclipse.set.model.tablemodel.extensions.TableCellExtensions;
import org.eclipse.set.model.tablemodel.extensions.TableExtensions;
import org.eclipse.set.model.tablemodel.extensions.TableRowExtensions;
import org.eclipse.set.ppmodel.extensions.PlanProSchnittstelleExtensions;
import org.eclipse.set.ppmodel.extensions.container.MultiContainer_AttributeGroup;
import org.eclipse.set.ppmodel.extensions.utils.TableNameInfo;
import org.eclipse.set.services.table.TableDiffService;
import org.eclipse.set.services.table.TableDiffService.TableCompareType;
import org.eclipse.set.services.table.TableService;
import org.eclipse.set.services.table.TableStatus;
import org.eclipse.set.utils.BasePart;
import org.eclipse.set.utils.ToolboxConfiguration;
import org.eclipse.set.utils.table.Pt1TableChangeProperties;
import org.eclipse.set.utils.table.TableError;
import org.eclipse.set.utils.table.TableInfo;
import org.eclipse.set.utils.table.TableInfo.Pt1TableCategory;
import org.eclipse.set.utils.table.TableTransformationService;
import org.eclipse.set.utils.table.sorting.TableRowGroupComparator;
import org.eclipse.swt.widgets.Display;
import org.eclipse.xtext.xbase.lib.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.base.Strings;
import com.google.common.collect.Streams;

import jakarta.inject.Inject;

/**
 * TableService implementation with the task of transforming the planpro model
 * into table model instances for selected tables.
 * <p>
 * The table service collects {@link TableTransformationService} instances from
 * the osgi service registry for each toolbox table. These instances need to
 * fill in the osgi service property named <code>table.shortcut</code> with the
 * shortcut table name (e.g. "ssld").
 * <p>
 * The table service caches transformed tables and listens to to basic events in
 * the toolbox via the osgi event admin service on the topic
 * <code>modelsession/container/*</code> which will lead to invalidate all cache
 * entries in any case an event is received.
 * 
 * @author rumpf
 *
 */
public final class TableServiceImpl implements TableService {

	static final Logger logger = LoggerFactory
			.getLogger(TableServiceImpl.class);

	@Inject
	IEventBroker broker;

	@Inject
	CacheService cacheService;

	@Inject
	@Translation
	Messages messages;

	@Inject
	ToolboxPartService partService;

	@Inject
	DialogService dialogService;

	@Inject
	SessionService sessionService;

	private final Map<TableInfo, PlanPro2TableTransformationService> modelServiceMap = new ConcurrentHashMap<>();

	private final Map<TableCompareType, TableDiffService> diffServiceMap = new ConcurrentHashMap<>();
	private static final Queue<Pair<BasePart, TableRendererUtil>> transformTableThreads = new LinkedList<>();
	private final Map<String, Set<Footnote>> footnotesPerTable = new ConcurrentHashMap<>();
	private static final Map<TableInfo, List<Pt1TableChangeProperties>> tableChangedData = new ConcurrentHashMap<>();
	private static final Map<TableInfo, TableStatus> tablesStatus = new ConcurrentHashMap<>();

	/**
	 * @return the cach service
	 */
	public CacheService getCacheService() {
		return ToolboxConfiguration.isDebugMode() ? Services.getNoCacheService()
				: cacheService;
	}

	/**
	 * adds a model service. For a model service to be properly added it has to
	 * set the <code>table.shortcut</code property.
	 * 
	 * @param service
	 *            the service
	 * @param properties
	 *            the service properties
	 * @throws IllegalAccessException
	 *             if the table.shortcut property is not set
	 */
	void addModelService(final PlanPro2TableTransformationService service,
			final Map<String, Object> properties)
			throws IllegalAccessException {
		final TableInfo tableInfo = TableServiceContextFunction
				.getTableInfo(properties, service.getTableNameInfo());
		modelServiceMap.put(tableInfo, service);
	}

	void addModelServiceByInfo(final TableInfo tableInfo,
			final PlanPro2TableTransformationService service) {
		modelServiceMap.put(tableInfo, service);
	}

	void addDiffService(final TableDiffService diffService) {
		diffServiceMap.put(diffService.getCompareType(), diffService);
	}

	void addDiffSerivce(final TableCompareType compareType,
			final TableDiffService diffService) {
		diffServiceMap.put(compareType, diffService);
	}

	void removeDiffService(final TableCompareType compareType) {
		if (diffServiceMap.containsKey(compareType)) {
			diffServiceMap.remove(compareType);
		}
	}

	void addChangedTableData(final String tableShortcut,
			final List<Pt1TableChangeProperties> changedData) {
		tableChangedData.compute(getTableInfo(tableShortcut), (key, value) -> {
			if (value == null || value.isEmpty()) {
				return new ArrayList<>(changedData);
			}
			value.addAll(changedData);
			return value;
		});
	}

	private Table createDiffStateTable(final TableInfo tableInfo,
			final IModelSession modelSession) {
		final PlanPro2TableTransformationService modelService = getModelService(
				tableInfo);
		final Table startTable = modelService
				.transform(PlanProSchnittstelleExtensions.getContainer(
						modelSession.getPlanProSchnittstelle(),
						ContainerType.INITIAL));
		final Table zielTable = modelService
				.transform(PlanProSchnittstelleExtensions.getContainer(
						modelSession.getPlanProSchnittstelle(),
						ContainerType.FINAL));
		if (zielTable == null || startTable == null) {
			return null;
		}
		// The table columns of ssls sind dynamic, also between initial and
		// final state can the columns difference, therefore currently transform
		// only final state
		if (tableInfo.shortcut().equals("ssls")) {
			final Table mockStart = EcoreUtil.copy(zielTable);
			mockStart.getTablecontent().getRowgroups().clear();
			return diffServiceMap.get(TableCompareType.STATE)
					.createDiffTable(mockStart, zielTable);
		}
		return diffServiceMap.get(TableCompareType.STATE)
				.createDiffTable(startTable, zielTable);
	}

	@Override
	public String extractShortcut(final PartDescription element) {
		return element.getToolboxViewName().substring(0, 4);
	}

	@Override
	public String extractShortcut(final String elementId) {
		final String[] parts = elementId.split("\\."); //$NON-NLS-1$
		return parts[parts.length - 1];
	}

	@Override
	public TableInfo getTableInfo(final BasePart part) {
		final String shortcut = extractShortcut(
				part.getToolboxPart().getElementId());
		return getTableInfo(shortcut);
	}

	@Override
	public TableInfo getTableInfo(final String shortcut) {
		return modelServiceMap.keySet()
				.stream()
				.filter(table -> table.shortcut().equalsIgnoreCase(shortcut))
				.findFirst()
				.orElse(null);
	}

	private PlanPro2TableTransformationService getModelService(
			final TableInfo tableInfo) {
		final PlanPro2TableTransformationService transformService = modelServiceMap
				.get(tableInfo);
		if (transformService == null) {
			throw new IllegalArgumentException(
					"no model service for " + tableInfo.shortcut() + " found!"); //$NON-NLS-1$ //$NON-NLS-2$
		}
		return transformService;
	}

	@Override
	public Collection<TableInfo> getAvailableTables() {
		return modelServiceMap.keySet()
				.stream()
				.filter(tableInfo -> tablesStatus.get(tableInfo) == null
						|| !tablesStatus.get(tableInfo).isNonTransformable())
				.toList();
	}

	@Override
	public Set<Integer> getFixedColumns(final TableInfo tableInfo) {
		return getModelService(tableInfo).getFixedColumnsPos();
	}

	@Override
	public boolean enableFiltering(final TableInfo tableInfo) {
		return getModelService(tableInfo).enableFiltering();
	}

	@Override
	public Map<TableInfo, Collection<TableError>> getTableErrors(
			final IModelSession modelSession,
			final Optional<Set<String>> operationalAreaIds,
			final Pt1TableCategory tableCategory) {
		final HashMap<TableInfo, Collection<TableError>> result = new HashMap<>();
		getAvailableTables().forEach(tableInfo -> {
			if (tableCategory == null
					|| tableInfo.category().equals(tableCategory)) {
				final Optional<List<TableError>> tableErrors = TableServiceUtils
						.getCachedTableError(getCacheService(), tableInfo,
								modelSession, getModelService(tableInfo),
								operationalAreaIds);
				if (tableErrors.isPresent()
						|| !TableService.isTransformComplete(tableInfo, null)) {
					result.put(tableInfo, tableErrors.orElse(null));
				}
			}
		});
		return result;

	}

	private void saveTableError(final TableInfo tableInfo,
			final IModelSession modelSession,
			final Collection<TableError> errors,
			final TableStatus tableStatus) {
		final String shortName = tableInfo.nameInfo().getShortName();
		final String shortCut = tableInfo.shortcut();

		errors.forEach(error -> error.setSource(shortName));

		// Only considered table in main session
		if (modelSession.getToolboxFile()
				.getRole() == ToolboxFileRole.SESSION) {
			tableStatus.setContainsErrors(!errors.isEmpty());
		}

		getCacheService()
				.getCache(modelSession.getPlanProSchnittstelle(),
						ToolboxConstants.CacheId.TABLE_ERRORS)
				.set(shortCut, errors);
		broker.post(Events.TABLEERROR_CHANGED, null);
	}

	private Object loadTransform(final TableInfo tableInfo,
			final IModelSession modelSession, final TableType tableType,
			final TableStatus tableStatus) {
		final PlanPro2TableTransformationService modelService = getModelService(
				tableInfo);

		Table transformedTable = null;
		if (tableType == TableType.SINGLE) {
			transformedTable = modelService
					.transform(PlanProSchnittstelleExtensions.getContainer(
							modelSession.getPlanProSchnittstelle(),
							ContainerType.SINGLE));
		} else {
			transformedTable = createDiffStateTable(tableInfo, modelSession);
		}

		modelService.format(transformedTable);
		if (Thread.currentThread().isInterrupted()
				|| transformedTable == null) {
			return MissingSupplier.MISSING_VALUE;
		}

		// sorting
		saveTableToCache(transformedTable, modelSession, tableInfo,
				tableStatus);
		return transformedTable;
	}

	private static boolean isContainerContainArea(
			final MultiContainer_AttributeGroup container,
			final OperationalAreaEnum operationalAreaType,
			final String areaId) {
		return Streams
				.stream(container
						.get(operationalAreaType.getOperationalAreaClass()))
				.anyMatch(sb -> sb.getIdentitaet().getWert().equals(areaId));
	}

	/**
	 * removes a model service.
	 * 
	 * @param properties
	 *            the service properties
	 * @param service
	 *            the {@link PlanPro2TableTransformationService}
	 * @throws IllegalAccessException
	 *             if the table.shortcut property is not set
	 */
	public void removeModelService(final Map<String, Object> properties,
			final PlanPro2TableTransformationService service)
			throws IllegalAccessException {
		final TableInfo tableInfo = TableServiceContextFunction
				.getTableInfo(properties, service.getTableNameInfo());
		modelServiceMap.remove(tableInfo);
	}

	@Override
	public String transformToCsv(final TableInfo tableInfo,
			final TableType tableType, final IModelSession modelSession,
			final Optional<Set<String>> operationalAreas) {
		final Table[] latest = { null };

		transformToTable(t -> latest[0] = t, tableInfo, tableType, modelSession,
				operationalAreas, new TableStatus());
		return transformToCsv(latest[0]);
	}

	/**
	 * 
	 * @param table
	 * @return table as csv string
	 */
	@SuppressWarnings("static-method")
	private String transformToCsv(final Table table) {
		if (table == null) {
			return ""; //$NON-NLS-1$
		}
		final List<TableRow> rows = TableExtensions.getTableRows(table);
		final List<ColumnDescriptor> colNames = table.getColumndescriptors()
				.stream() //
				.filter(descriptor -> !Strings
						.isNullOrEmpty(descriptor.getLabel())) //
				.toList();
		final String delimeter = ";"; //$NON-NLS-1$
		final StringBuilder builder = new StringBuilder();
		for (final ColumnDescriptor colName : colNames) {
			builder.append(colName.getLabel()).append(delimeter);
		}
		builder.append("\n"); //$NON-NLS-1$

		for (final TableRow row : rows) {
			for (final ColumnDescriptor colName : colNames) {
				try {
					builder.append(TableCellExtensions.getPlainStringValue(
							TableRowExtensions.getCell(row, colName)))
							.append(delimeter);
				} catch (final Exception e) {
					builder.append(e.toString());
				}
			}
			builder.append("\n"); //$NON-NLS-1$
		}
		return builder.toString();
	}

	/**
	 * 
	 * @param saveLastSuccessfulTable
	 *            the consumer to save last successful transformed table
	 * @param tableInfo
	 *            the {@link TableInfo}
	 * @param tableType
	 *            the {@link TableType}
	 * @param modelSession
	 *            the {@link IModelSession}
	 * @param operationalAreaIds
	 *            the GUID of the selected operational area
	 * @param tableStatus
	 *            the {@link TableStatus}
	 */
	private void transformToTable(final Consumer<Table> saveLastSuccessfulTable,
			final TableInfo tableInfo, final TableType tableType,
			final IModelSession modelSession,
			final Optional<Set<String>> operationalAreaIds,
			final TableStatus tableStatus) {
		final Cache cache = getCacheService().getCache(
				modelSession.getPlanProSchnittstelle(),
				ToolboxConstants.SHORTCUT_TO_TABLE_CACHE_ID);
		final Object table = cache.get(tableInfo.shortcut(), () -> {
			final Object transformed = loadTransform(tableInfo, modelSession,
					tableType, tableStatus);
			if (transformed != null
					&& transformed instanceof final Table transformedTable) {
				return transformedTable;
			}
			return MissingSupplier.MISSING_VALUE;
		});

		if (!(table instanceof Table)) {
			return;
		}

		// Return empty table, when the selected table state not contains the
		// selected operational
		// area
		if (tableType != TableType.DIFF && !operationalAreaIds.isEmpty()
				&& !operationalAreaIds.get().isEmpty()
				&& operationalAreaIds.get()
						.stream()
						.noneMatch(area -> isContainerContainArea(
								modelSession.getContainer(
										tableType.getContainerForTable()),
								tableInfo.getOperationalAreaType(), area))) {
			saveLastSuccessfulTable.accept(createEmptyTable(tableInfo));
		}

		saveLastSuccessfulTable.accept((Table) table);

		// Filter the table row, which belong to current table state
		final Table stateTable = TableServiceUtils
				.filterTableByState(EcoreUtil.copy((Table) table), tableType);
		saveLastSuccessfulTable.accept(stateTable);
		// Filter the table row, which belong to current control area
		final Table resultTable = TableServiceUtils
				.filterRowGroupBelongToOperationalArea(
						EcoreUtil.copy(stateTable), tableType, tableInfo,
						modelSession, getModelService(tableInfo),
						operationalAreaIds);
		TableServiceUtils.clearEmptyRow(resultTable);
		saveLastSuccessfulTable.accept(resultTable);

		getModelService(tableInfo).addAdditionRow(stateTable, resultTable,
				operationalAreaIds);
		saveLastSuccessfulTable.accept(resultTable);
	}

	private Table createEmptyTable(final TableInfo tableInfo) {
		final Table emptyTable = TablemodelFactory.eINSTANCE.createTable();
		emptyTable.setTablecontent(
				TablemodelFactory.eINSTANCE.createTableContent());
		getModelService(tableInfo).buildHeading(emptyTable);
		return emptyTable;
	}

	private void storageFootnotes(final ToolboxFileRole sessionRole,
			final TableInfo tableInfo, final Table resultTable) {
		if (resultTable == null || resultTable.getTablecontent() == null) {
			return;
		}
		final Function<TableInfo, String> createKeyValue = info -> {
			final TableNameInfo nameInfo = info.nameInfo();
			return sessionRole.toString() + "/" + nameInfo.getShortName(); //$NON-NLS-1$
		};
		final UnaryOperator<String> extractShortName = key -> key
				.substring(key.lastIndexOf("/") + 1); //$NON-NLS-1$
		// Filter footnotes, which already in another tables visualization
		if (tableInfo.shortcut()
				.equalsIgnoreCase(ToolboxConstants.WORKNOTES_TABLE_SHORTCUT)) {
			final List<TableInfo> missingTables = getAvailableTables().stream()
					.filter(table -> !table.shortcut()
							.equalsIgnoreCase(
									ToolboxConstants.WORKNOTES_TABLE_SHORTCUT)
							&& !footnotesPerTable
									.containsKey(createKeyValue.apply(table)))
					.toList();
			FootnoteExtensions.fillSxxxTableColumnD(resultTable,
					footnotesPerTable, missingTables.isEmpty(),
					extractShortName);
			return;
		}
		final Set<Footnote> tableNotes = FootnoteExtensions
				.getNotesInTable(resultTable);
		footnotesPerTable.put(createKeyValue.apply(tableInfo), tableNotes);
		// Reload Sxxx table only when all tables was transformed
		if (transformTableThreads.isEmpty()) {
			broker.send(Events.RELOAD_WORKNOTES_TABLE, null);
		}
	}

	private void saveTableToCache(final Table table,
			final IModelSession modelSession, final TableInfo tableInfo,
			final TableStatus tableStatus) {
		final String threadName = String.format("%s/saveCache", //$NON-NLS-1$
				tableInfo.shortcut());
		final PlanPro2TableTransformationService modelService = getModelService(
				tableInfo);
		// It will create a separate transformation for each table state, which
		// means each table state will have its own list of table errors.
		final Collection<TableError> errors = modelService.getTableErrors();
		final Thread storageCacheThread = new Thread(() -> {
			final Runnable storageFunc = () -> {
				final Cache cache = getCacheService().getCache(
						modelSession.getPlanProSchnittstelle(),
						ToolboxConstants.SHORTCUT_TO_TABLE_CACHE_ID);
				if (table == null) {
					return;
				}
				tableChangedData.computeIfPresent(tableInfo, (key, value) -> {
					if (value.isEmpty()) {
						return Collections.emptyList();
					}
					fillDelayCells(TableExtensions.getTableRows(table), value,
							TableType.DIFF);
					return Collections.emptyList();
				});

				cache.set(tableInfo.shortcut(), table);
				saveTableError(tableInfo, modelSession, errors, tableStatus);
			};

			if (TableService.isTransformComplete(tableInfo,
					s -> !s.equalsIgnoreCase(threadName))) {
				storageFunc.run();
				return;
			}
			while (!TableService.isTransformComplete(tableInfo,
					s -> !s.equalsIgnoreCase(threadName))) {
				try {
					Thread.sleep(2000);
				} catch (final InterruptedException e) {
					Thread.currentThread().interrupt();
					return;
				}
			}
			storageFunc.run();
		}, threadName);
		storageCacheThread.start();

	}

	@Override
	public void updateTable(final BasePart tablePart,
			final List<Pt1TableCategory> tableCategories,
			final TableRendererUtil rendereUtil) {
		// Find which table categories should be update
		final List<String> tablePrefixes = List
				.of(ToolboxConstants.ESTW_TABLE_PART_ID_PREFIX,
						ToolboxConstants.ETCS_TABLE_PART_ID_PREFIX,
						ToolboxConstants.ESTW_SUPPLEMENT_PART_ID_PREFIX)
				.stream()
				.filter(prefix -> tableCategories.isEmpty()
						|| tableCategories.stream()
								.map(Pt1TableCategory::getId)
								.anyMatch(prefix::contains))
				.toList();
		// Get already open table parts
		final List<MPart> openTableParts = partService.getOpenParts()
				.stream()
				.filter(part -> tablePrefixes.stream()
						.anyMatch(prefix -> part.getElementId()
								.startsWith(prefix))
						// Table overview will be update through changed table
						// errors
						&& !part.getElementId()
								.endsWith(ToolboxConstants.TABLE_OVERVIEW_ID))
				.map(MPart.class::cast)
				.toList();

		transformTableThreads.add(new Pair<>(tablePart, rendereUtil));
		final List<MPart> parts = transformTableThreads.stream()
				.map(pair -> pair.getKey().getToolboxPart())
				.toList();

		// Create a loading monitor only when the current table part isn't open
		// or already collect all transform handler of the open table parts
		final IRunnableWithProgress updateTableProgress = !isOpenPart(
				tablePart.getToolboxPart()) || parts.containsAll(openTableParts)
						? createProgressMonitor()
						: null;

		if (updateTableProgress != null) {
			final ProgressMonitorDialog monitor = new ProgressMonitorDialog(
					tablePart.getToolboxShell());
			try {
				logger.info("Start ProgressMonitorDialog..."); //$NON-NLS-1$
				monitor.run(true, true, updateTableProgress);
			} catch (final InvocationTargetException e) {
				logger.error(e.toString(), e);
				throw new RuntimeException(e);
			} catch (final InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
	}

	private IRunnableWithProgress createProgressMonitor() {
		// runnable for the transformation
		return monitor -> {
			// start a single task with unknown time frame
			monitor.beginTask(
					messages.Abstracttableview_transformation_progress,
					transformTableThreads.size() > 1
							? transformTableThreads.size()
							: IProgressMonitor.UNKNOWN);
			// listen to cancel
			Threads.stopCurrentOnCancel(monitor);

			// Wait for table transform
			for (Pair<BasePart, TableRendererUtil> transformThread; (transformThread = transformTableThreads
					.poll()) != null;) {
				final TableInfo tableInfo = getTableInfo(
						transformThread.getKey());
				final TableNameInfo tableNameInfo = tableInfo.nameInfo();
				final BasePart tablePart = transformThread.getKey();
				final Consumer<Table> updateTableUIAction = transformThread
						.getValue()
						.updateTableUIAction();
				monitor.subTask(tableNameInfo.getFullDisplayName());
				final Table transformedTable = transformThread.getValue()
						.transformTableAction()
						.get();
				Display.getDefault()
						.asyncExec(() -> updateTableUIAction
								.accept(transformedTable));
				// Display.getDefault().syncExec(transformThread.getValue());
				monitor.worked(1);
				if (monitor.isCanceled()) {
					MApplicationElementExtensions.setViewState(
							tablePart.getToolboxPart(),
							ToolboxViewState.CANCELED);
					Thread.currentThread().interrupt();
				}
			}

			// stop progress
			monitor.done();
			logger.info("ProgressMonitorDialog done."); //$NON-NLS-1$
		};
	}

	@Override
	public Map<TableInfo, Table> transformTables(final IProgressMonitor monitor,
			final Set<TableInfo> tablesToTransfrom, final TableType tableType,
			final Map<OperationalAreaEnum, Optional<Set<String>>> operationalAreaIds) {
		final Map<TableInfo, Table> result = new HashMap<>();
		monitor.beginTask(messages.TableOverviewPart_CalculateMissingTask,
				tablesToTransfrom.size());

		for (final TableInfo tableInfo : tablesToTransfrom) {
			try {
				final TableNameInfo nameInfo = tableInfo.nameInfo();
				monitor.subTask(nameInfo.getFullDisplayName());

				final Table table = createDiffTable(tableInfo, tableType,
						operationalAreaIds.getOrDefault(
								tableInfo.getOperationalAreaType(),
								Optional.empty()),
						true);
				while (!TableService.isTransformComplete(tableInfo, null)) {
					Thread.sleep(2000);
				}
				result.put(tableInfo, table);
				monitor.worked(1);
			} catch (final Exception e) {
				Thread.interrupted();
			}

		}
		return result;
	}

	@Override
	public Table createDiffTable(final TableInfo tableInfo,
			final TableType tableType,
			final Optional<Set<String>> operationalAreaIds,
			final boolean updateTableStatus) {
		final Table[] mainSessionTable = { null };
		final TableStatus tableStatus = updateTableStatus
				? tablesStatus.computeIfAbsent(tableInfo,
						k -> new TableStatus())
				: new TableStatus();
		final IModelSession mainSession = sessionService
				.getLoadedSession(ToolboxFileRole.SESSION);
		final Consumer<Table> updateTableStatusAfterTransformTable = t -> {
			tableStatus.setContainsStateChanged(TableServiceUtils
					.isTableExistChangedCompareContent(mainSessionTable[0],
							CompareStateCellContent.class));
			tableStatus.setContainsErrors(!TableServiceUtils
					.getCachedTableError(getCacheService(), tableInfo,
							mainSession, getModelService(tableInfo),
							operationalAreaIds)
					.orElse(Collections.emptyList())
					.isEmpty());
		};
		try {
			transformToTable(t -> mainSessionTable[0] = t, tableInfo, tableType,
					mainSession, operationalAreaIds, tableStatus);
			storageFootnotes(ToolboxFileRole.SESSION, tableInfo,
					mainSessionTable[0]);
			// Update table status after transformed
			updateTableStatusAfterTransformTable.accept(mainSessionTable[0]);
			sortTable(mainSessionTable[0], tableInfo, tableType);
			if (sessionService
					.getLoadedSession(ToolboxFileRole.COMPARE_PLANNING) == null
					|| tableInfo.shortcut().equals("ssls")) {
				tableStatus.setEmpty(
						TableExtensions.isTableEmpty(mainSessionTable[0]));
				return mainSessionTable[0];
			}
			// Waiting table compare transform, then create compare table
			// between to plan
			while (!TableService.isTransformComplete(tableInfo, null)) {
				Thread.sleep(2000);
			}
		} catch (final Exception e) {
			logger.error("Transformation Error: {} : {}", //$NON-NLS-1$
					tableInfo.shortcut(), e.getMessage());
			tableStatus.setTransformException(e);
			updateTableStatusAfterTransformTable.accept(mainSessionTable[0]);
			broker.post(Events.TABLEERROR_CHANGED, null);
			// Give last successful transform table back
			return mainSessionTable[0];
		} finally {
			broker.post(Events.TABLEERROR_CHANGED, null);
		}

		if (mainSessionTable[0] == null) {
			return null;
		}
		// When it give Exception by transform second plan, then return the
		// first plan table
		try {
			final IModelSession compareSession = sessionService
					.getLoadedSession(ToolboxFileRole.COMPARE_PLANNING);
			final Table[] compareSessionTable = { null };
			transformToTable(t -> compareSessionTable[0] = t, tableInfo,
					tableType, compareSession, operationalAreaIds, tableStatus);
			storageFootnotes(ToolboxFileRole.COMPARE_PLANNING, tableInfo,
					compareSessionTable[0]);
			final Table compareTable = diffServiceMap
					.get(TableCompareType.PROJECT)
					.createDiffTable(mainSessionTable[0],
							compareSessionTable[0]);
			sortTable(compareTable, tableInfo, tableType);
			tableStatus.setContainsPlanChanged(
					TableServiceUtils.isTableExistChangedCompareContent(
							compareTable, CompareTableCellContent.class));
			tableStatus.setEmpty(TableExtensions.isTableEmpty(compareTable));
			return compareTable;
		} catch (final Exception e) {
			dialogService.error(Display.getCurrent().getActiveShell(),
					messages.TableTransform_Error,
					messages.TableTransform_ComparePlanError_Msg, e);
			tableStatus.setEmpty(
					TableExtensions.isTableEmpty(mainSessionTable[0]));
			return mainSessionTable[0];
		} finally {
			broker.post(Events.TABLEERROR_CHANGED, null);
		}
	}

	@Override
	public void sortTable(final Table table, final TableInfo tableInfo,
			final TableType tableTypes) {
		final TableRowGroupComparator rowGroupComparator = getRowGroupComparator(
				tableInfo, tableTypes);
		ECollections.sort(table.getTablecontent().getRowgroups(),
				rowGroupComparator);
		tablesStatus.get(tableInfo)
				.setSortSuccess(
						rowGroupComparator.getCriterionsException().isEmpty());
	}

	@Override
	public TableRowGroupComparator getRowGroupComparator(
			final TableInfo tableInfo, final TableType tableType) {
		final Comparator<RowGroup> comparator = getModelService(tableInfo)
				.getRowGroupComparator(tableType);
		if (comparator instanceof final TableRowGroupComparator rowGroupComparator) {
			return rowGroupComparator;
		}
		return null;
	}

	@Override
	public Map<TableInfo, TableStatus> getTablesStatus(
			final Pt1TableCategory tableCategory) {
		return tablesStatus.entrySet()
				.stream()
				.filter(entry -> tableCategory == null
						|| entry.getKey().category().equals(tableCategory))
				.collect(Collectors.toMap(Entry::getKey, Entry::getValue));
	}

	void clearInstance() {
		transformTableThreads.clear();
		tableChangedData.clear();
		footnotesPerTable.clear();
		modelServiceMap.values()
				.forEach(transformService -> transformService.getTableErrors()
						.clear());
		tablesStatus.clear();
	}

	@Override
	public void fillDelayCells(final List<TableRow> tableRow,
			final List<Pt1TableChangeProperties> changedDatas,
			final TableType tableType) {
		TableServiceUtils.updateTableContent(tableRow, changedDatas, tableType,
				sessionService);
	}
}
