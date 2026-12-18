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
package org.eclipse.set.feature.table.pt1.test.tabledata;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.eclipse.set.basis.Pair;
import org.eclipse.set.basis.constants.ContainerType;
import org.eclipse.set.basis.constants.TableType;
import org.eclipse.set.feature.table.pt1.test.Activator;
import org.eclipse.set.feature.table.pt1.test.utils.PtTable;
import org.eclipse.set.model.planpro.Ansteuerung_Element.Stell_Bereich;
import org.eclipse.set.osgi.test.utils.TestFailHandle;
import org.eclipse.set.ppmodel.extensions.PlanProSchnittstelleExtensions;
import org.eclipse.set.ppmodel.extensions.StellBereichExtensions;
import org.eclipse.set.ppmodel.extensions.container.MultiContainer_AttributeGroup;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.FieldSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.osgi.test.junit5.service.ServiceExtension;

import com.google.common.collect.Streams;

/**
 * 
 */
@TestInstance(Lifecycle.PER_CLASS)
@ExtendWith(ServiceExtension.class)
@ExtendWith(TestFailHandle.class)
public class Pt1TableOperationalAreaDataTest extends AbstractPt1TableDataTest {
	private PtTable tableToTest;

	private String testArea;

	List<Arguments.ArgumentSet> operationalAreasAndPtTable;

	@Override
	public String getReferenceDir() {
		return super.getReferenceDir() + testArea + "/";
	}

	@Override
	public String getTestTableReferenceName() {
		if (tableToTest != null) {
			return tableToTest.shortcut();
		}
		return null;
	}

	private String getOperationalAreaDesignation(final String areaId) {
		final MultiContainer_AttributeGroup finalContainer = PlanProSchnittstelleExtensions
				.getContainer(planProSchnittstelle, ContainerType.FINAL);
		final List<Stell_Bereich> finalAreas = Streams
				.stream(finalContainer.getStellBereich())
				.toList();

		final MultiContainer_AttributeGroup initalContainer = PlanProSchnittstelleExtensions
				.getContainer(planProSchnittstelle, ContainerType.INITIAL);
		final List<Stell_Bereich> initalAreas = Streams
				.stream(initalContainer.getStellBereich())
				.toList();

		return Stream.of(finalAreas, initalAreas)
				.flatMap(List::stream)
				.filter(area -> area.getIdentitaet()
						.getWert()
						.equalsIgnoreCase(areaId))
				.map(StellBereichExtensions::getStellBeteichBezeichnung)
				.findFirst()
				.orElse("");
	}

	private void givenOperationalArea() {
		final MultiContainer_AttributeGroup finalContainer = PlanProSchnittstelleExtensions
				.getContainer(planProSchnittstelle, ContainerType.FINAL);
		final List<Stell_Bereich> finalAreas = Streams
				.stream(finalContainer.getStellBereich())
				.toList();

		final MultiContainer_AttributeGroup initalContainer = PlanProSchnittstelleExtensions
				.getContainer(planProSchnittstelle, ContainerType.INITIAL);
		final List<Stell_Bereich> initalAreas = Streams
				.stream(initalContainer.getStellBereich())
				.toList();
		final Set<String> areasId = Stream.of(initalAreas, finalAreas)
				.flatMap(List::stream)
				.filter(Objects::nonNull)
				.map(area -> area.getIdentitaet().getWert())
				.collect(Collectors.toSet());

		operationalAreasAndPtTable = areasId.stream()
				.flatMap(areaId -> PtTable.tablesToTest.stream()
						.filter(table -> table.category().endsWith("estw"))
						.map(table -> new Pair<>(areaId, table)))
				.map(pair -> Arguments.argumentSet(
						getOperationalAreaDesignation(pair.getFirst()) + " - "
								+ pair.getSecond().shortcut(),
						pair.getFirst(), pair.getSecond()))
				.toList();
	}

	private Executable testExecute(final PtTable table,
			final Set<String> areaIds) {
		return () -> {
			givenTableService();
			assertNotNull(tableService);

			givenTestTable(table, TableType.DIFF, areaIds);
			whenTableTransformComplete();
			thenExpectTableStatusRelevant();
			givenReferenceCSV(table);
			if (isTableEmpty) {
				thenExpectNotExistReference();
				return;
			}

			whenExistReferenceCSV();
			thenExpectRowAndColumnCountEqualReferenceCSV();
			thenExpectTableDataEqualReferenceCSV();
		};
	}

	@BeforeAll
	@Override
	protected void beforeAll() throws Exception {
		super.beforeEach();
		givenOperationalArea();
	}

	@Override
	protected PtTable getTableToTest() {
		return tableToTest;
	}

	@Override
	protected void setupModelSession() {
		super.setupModelSession();
		Mockito.when(modelSession.getContainer(ArgumentMatchers.any()))
				.thenAnswer(invocation -> {
					if (invocation.getArgument(
							0) instanceof final ContainerType containerType) {
						return PlanProSchnittstelleExtensions.getContainer(
								planProSchnittstelle, containerType);
					}
					throw new IllegalAccessException();
				});
	}

	@Test
	void testExistTableTransformService() throws Exception {
		givenTableService();
		assertDoesNotThrow(
				() -> Activator.assertInjectedAllTransformationService(
						modelServiceMap.values()));
	}

	/**
	 * Compare table data with reference file
	 * 
	 * @throws Throwable
	 */
	@ParameterizedTest(name = "{argumentSetName}")
	@FieldSource("operationalAreasAndPtTable")
	@ExtendWith(TestFailHandle.class)
	void testTableOperationalAreaData(final String areaId, final PtTable table)
			throws Throwable {
		testArea = getOperationalAreaDesignation(areaId);
		tableToTest = table;

		doTestInMockEnvironment(testExecute(table, Set.of(areaId)));
	}

	@ParameterizedTest
	@MethodSource("providesPtTable")
	@ExtendWith(TestFailHandle.class)
	void testTablePlaningAreaData(final PtTable table) throws Throwable {
		tableToTest = table;
		testArea = "planingArea";
		doTestInMockEnvironment(testExecute(table, Collections.emptySet()));
	}
}
