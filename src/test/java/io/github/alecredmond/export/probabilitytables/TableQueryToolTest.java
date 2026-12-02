package io.github.alecredmond.export.probabilitytables;

import static io.github.alecredmond.TestConfigs.DOUBLE_EQUALITY;
import static org.junit.jupiter.api.Assertions.*;

import io.github.alecredmond.exceptions.ProbabilityTableRequestException;
import io.github.alecredmond.export.network.BayesianNetwork;
import io.github.alecredmond.export.node.Node;
import io.github.alecredmond.export.node.NodeState;
import io.github.alecredmond.export.probabilitytables.tableentry.CptEntry;
import io.github.alecredmond.export.probabilitytables.tableentry.CptRow;
import io.github.alecredmond.export.probabilitytables.tableentry.TableEntry;
import io.github.alecredmond.export.solver.constraint.ProbabilityConstraint;
import io.github.alecredmond.internal.method.node.NodeUtils;
import io.github.alecredmond.internal.method.probabilitytables.probabilityvector.ProbabilityVectorFactory;
import io.github.alecredmond.internal.method.vectoriterator.misciterators.StateCombinationGenerator;
import io.github.alecredmond.networkscenario.NetworkScenario;
import io.github.alecredmond.networkscenario.NetworkScenarioType;
import java.util.*;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

@Slf4j
class TableQueryToolTest {

  public static Stream<Arguments> provideNormalizeTableArgs() {
    return provideArgs((t, n) -> Stream.of(Arguments.of(t)), t -> true);
  }

  static Stream<Arguments> provideArgs(
      BiFunction<NetworkTable, BayesianNetwork, Stream<Arguments>> function,
      Predicate<? super NetworkTable> tableFilter) {
    return getBayesianNetworkStream()
        .flatMap(
            network ->
                Arrays.stream(network.getNetworkTables())
                    .filter(tableFilter)
                    .map(t -> Optional.ofNullable(function.apply(t, network)))
                    .filter(Optional::isPresent)
                    .flatMap(Optional::get));
  }

  private static Stream<BayesianNetwork> getBayesianNetworkStream() {
    return Arrays.stream(NetworkScenarioType.values())
        .map(NetworkScenarioType::get)
        .map(NetworkScenario::buildNetwork);
  }

  public static Stream<Arguments> provideNetworks() {
    return getBayesianNetworkStream().map(Arguments::of);
  }

  public static Stream<Arguments> provideNetworkTables() {
    return provideTableOnly(NetworkTable.class::isInstance);
  }

  static Stream<Arguments> provideTableOnly(Predicate<? super NetworkTable> tableFilter) {
    return provideArgs((table, network) -> Stream.of(Arguments.of(table)), tableFilter);
  }

  public static Stream<Arguments> provideSafeModeArgs() {
    return provideTableOnly(ConditionalTable.class::isInstance);
  }

  public static Stream<Arguments> provideCopyTableArgs() {
    return provideTableOnly(t -> true);
  }

  public static Stream<Arguments> provideGetConditionProbArgs() {
    return provideArgs(
        TableQueryToolTest::allConditionsForTable, (Predicate<? super NetworkTable>) t -> true);
  }

  private static Stream<Arguments> allConditionsForTable(NetworkTable t, BayesianNetwork n) {
    List<ProbabilityConstraint> eventStateConstraints =
        n.getConstraints().stream()
            .filter(c -> c.getEventNodes().equals(t.getEvents()))
            .filter(c -> c.getEventStates().size() == 1)
            .filter(c -> c.getConditionNodes().equals(t.getConditions()))
            .toList();

    if (eventStateConstraints.isEmpty()) return null;

    List<Collection<NodeState>> conditions =
        new StateCombinationGenerator(t.getVector())
            .generateCombos(t.getConditions(), ArrayList::new);

    if (conditions.isEmpty()) {
      Map<NodeState, ProbabilityConstraint> map = new HashMap<>();
      eventStateConstraints.forEach(
          c -> map.put(c.getEventStates().stream().findFirst().orElseThrow(), c));
      return Stream.of(Arguments.of(t, map, List.of()));
    }
    return conditions.stream()
        .map(
            conditionStates -> {
              Map<NodeState, ProbabilityConstraint> map = new HashMap<>();
              eventStateConstraints.stream()
                  .filter(c -> c.getConditionStates().equals(new HashSet<>(conditionStates)))
                  .forEach(
                      constraint ->
                          map.put(
                              constraint.getEventStates().stream().findFirst().orElseThrow(),
                              constraint));
              return map.isEmpty()
                  ? Optional.empty()
                  : Optional.of(Arguments.of(t, map, conditionStates));
            })
        .filter(Optional::isPresent)
        .map(Optional::get)
        .map(Arguments.class::cast);
  }

  static Stream<Arguments> provideGetProbArgs() {
    return provideArgs(
        TableQueryToolTest::buildGetProbArgs, (Predicate<? super NetworkTable>) t -> true);
  }

  static Stream<Arguments> buildGetProbArgs(NetworkTable table, BayesianNetwork network) {
    Set<Node> eventNodes = table.getEvents();
    Set<Node> conditionNodes = table.getConditions();
    return network.getConstraints().stream()
        .filter(c -> c.getEventNodes().equals(eventNodes))
        .filter(c -> c.getEventStates().size() == 1)
        .filter(c -> c.getConditionNodes().equals(conditionNodes))
        .map(c -> Arguments.of(table, c));
  }

  @ParameterizedTest
  @MethodSource("provideGetProbArgs")
  void getProbability_shouldSucceed(NetworkTable table, ProbabilityConstraint constraint) {
    Set<NodeState> allStates = constraint.getAllStates();
    assertEquals(constraint.getProbability(), table.getProbability(allStates), DOUBLE_EQUALITY);
  }

  @ParameterizedTest
  @MethodSource("provideCopyTableArgs")
  void copyTable(NetworkTable networkTable) {
    NetworkTable copied = networkTable.copyTable();
    assertNotSame(copied, networkTable);
    assertEquals(copied, networkTable);
  }

  @ParameterizedTest
  @MethodSource("provideNormalizeTableArgs")
  void normalizeTable(NetworkTable networkTable) {
    double[] probs = networkTable.getProbabilities();
    Arrays.fill(probs, 1.0);
    networkTable.normalizeTable();
    int numOfConditionCombos =
        networkTable.getConditions().stream()
            .mapToInt(c -> c.getStates().size())
            .reduce((x, y) -> x * y)
            .orElse(1);
    assertEquals(numOfConditionCombos, Arrays.stream(probs).sum(), DOUBLE_EQUALITY);
  }

  @ParameterizedTest
  @MethodSource("provideGetConditionProbArgs")
  void getConditionalProb(
      NetworkTable networkTable,
      Map<NodeState, ProbabilityConstraint> constraintMap,
      Collection<NodeState> conditionStates) {
    Map<NodeState, Double> probs = networkTable.getConditionalProb(conditionStates);
    constraintMap.forEach(
        (event, constraint) ->
            assertEquals(constraint.getProbability(), probs.get(event), DOUBLE_EQUALITY));
  }

  @ParameterizedTest
  @MethodSource("provideSafeModeArgs")
  void setSafeMode(NetworkTable networkTable) {
    Node networkNode = networkTable.getNetworkNode();
    double[] probs = networkTable.getProbabilities();
    List<NodeState> eventStates = networkNode.getStates();
    eventStates.forEach(
        state -> {
          assertTrue(networkTable.getConditionalProb(List.of(state)).isEmpty());
          assertThrows(
              ProbabilityTableRequestException.class,
              () -> networkTable.getProbability(List.of(state)));
        });
    networkTable.setSafeMode(false);
    IntStream.range(0, eventStates.size())
        .forEach(
            i -> {
              NodeState state = eventStates.get(i);
              assertEquals(probs[i], networkTable.getProbability(List.of(state)), DOUBLE_EQUALITY);
            });
  }

  @ParameterizedTest
  @MethodSource("provideNetworkTables")
  void testListCptEntries(NetworkTable networkTable) {
    double[] probabilities = networkTable.getProbabilities();
    CptEntry[] entries = networkTable.getEntries();
    for (int i = 0; i < probabilities.length; i++) {
      CptEntry entry = entries[i];
      Set<NodeState> allStates = new HashSet<>(entry.conditionStates());
      allStates.add(entry.eventState());
      assertEquals(entry.probability(), probabilities[i], DOUBLE_EQUALITY);
      assertEquals(entry.probability(), networkTable.getProbability(allStates), DOUBLE_EQUALITY);
    }
  }

  @ParameterizedTest
  @MethodSource("provideNetworkTables")
  void testIterateOverConditions(NetworkTable networkTable) {
    for (CptRow cptRow : networkTable.getRows()) {
      Set<NodeState> conditions = cptRow.conditionStates();
      Map<NodeState, Double> conditionalProbMap = networkTable.getConditionalProb(conditions);
      cptRow
          .rowEntries()
          .forEach(
              cptEntry -> {
                NodeState eventState = cptEntry.eventState();
                double probability = cptEntry.probability();
                assertEquals(conditionalProbMap.get(eventState), probability, DOUBLE_EQUALITY);
              });
    }
  }

  @ParameterizedTest
  @MethodSource("provideNetworks")
  void testOverloadedCptQueries(BayesianNetwork network) {
    List<Node> nodes = network.getNodes(ArrayList::new);
    ProbabilityVector vector = new ProbabilityVectorFactory().build(nodes);
    StateCombinationGenerator generator = new StateCombinationGenerator(vector);

    List<Set<NodeState>> allStates =
        generator.generateCombos(new LinkedHashSet<>(nodes), LinkedHashSet::new);
    List<NetworkTable> networkTables = network.getNetworkTables(ArrayList::new);

    for (Set<NodeState> stateSet : allStates) {
      Map<Node, NodeState> request = NodeUtils.generateRequest(stateSet);
      for (NetworkTable networkTable : networkTables) {
        List<NodeState> allInTable = limitToOverlapOnly(request, networkTable.getNodes());
        List<NodeState> conditionsOnly = limitToOverlapOnly(request, networkTable.getConditions());

        networkTable.setSafeMode(false);
        double probabilityA = networkTable.getProbability(stateSet);
        double probabilityB = networkTable.getProbability(allInTable);
        assertEquals(probabilityA, probabilityB, DOUBLE_EQUALITY);
        assertDoesNotThrow(() -> networkTable.getProbability(conditionsOnly));

        networkTable.setSafeMode(true);
        double probabilityC = networkTable.getProbability(stateSet);
        assertEquals(probabilityA, probabilityC, DOUBLE_EQUALITY);
        assertThrows(
            ProbabilityTableRequestException.class,
            () -> networkTable.getProbability(conditionsOnly));
      }
    }
  }

  private List<NodeState> limitToOverlapOnly(Map<Node, NodeState> request, Collection<Node> nodes) {
    return nodes.stream().map(request::get).toList();
  }

  @ParameterizedTest
  @MethodSource("provideNetworkTables")
  void testGetIndex_withValidStates_shouldSucceed(NetworkTable networkTable) {
    CptEntry[] cptEntries = networkTable.getEntries();
    for (TableEntry entry : cptEntries) {
      assertEquals(entry.index(), networkTable.getIndex(entry.states()));
      assertEquals(
          entry.probability(), networkTable.getProbability(entry.states()), DOUBLE_EQUALITY);
    }
  }

  @ParameterizedTest
  @MethodSource("provideNetworkTables")
  void testGetStatesFromIndex_withValidStates_shouldSucceed(NetworkTable networkTable) {
    CptEntry[] cptEntries = networkTable.getEntries();
    final int bound = cptEntries.length;
    for (int i = 0; i < bound; i++) {
      CptEntry entry = cptEntries[i];
      assertEquals(i, entry.index());
      NodeState[] arrayExpected = entry.states();
      NodeState[] arrayActual = networkTable.getStatesFromIndex(i);
      assertEquals(arrayExpected.length, arrayActual.length);
      Set<NodeState> setExpected = new LinkedHashSet<>();
      for (int s = 0; s < arrayExpected.length; s++) {
        assertEquals(arrayExpected[s], arrayActual[s]);
        setExpected.add(arrayExpected[s]);
      }
      Set<NodeState> setActual = networkTable.getStatesFromIndex(i, LinkedHashSet::new);
      assertEquals(setExpected, setActual);
    }
  }

  @ParameterizedTest
  @MethodSource("provideNetworkTables")
  void testGetIndex_withInvalidStates_shouldThrowErrorInSafeMode(NetworkTable networkTable) {
    CptEntry[] cptEntries = networkTable.getEntries();
    for (CptEntry entry : cptEntries) {
      List<NodeState> duplicated = new ArrayList<>(Arrays.asList(entry.states()));
      duplicated.addAll(Arrays.asList(entry.states()));
      assertThrows(ProbabilityTableRequestException.class, () -> networkTable.getIndex(duplicated));
    }
    networkTable.setSafeMode(false);
    for (CptEntry entry : cptEntries) {
      List<NodeState> duplicated = new ArrayList<>(Arrays.asList(entry.states()));
      duplicated.addAll(Arrays.asList(entry.states()));
      assertDoesNotThrow(() -> networkTable.getIndex(duplicated));
    }
  }
}
