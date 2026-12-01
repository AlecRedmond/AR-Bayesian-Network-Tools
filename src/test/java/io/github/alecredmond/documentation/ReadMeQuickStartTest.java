package io.github.alecredmond.documentation;

import static org.junit.jupiter.api.Assertions.*;

import io.github.alecredmond.export.inference.direct.InferenceEngine;
import io.github.alecredmond.export.inference.direct.JunctionTreeAlgorithm;
import io.github.alecredmond.export.inference.indirect.LikelihoodWeightingSampler;
import io.github.alecredmond.export.inference.indirect.MonteCarloSampler;
import io.github.alecredmond.export.inference.indirect.SampleCollection;
import io.github.alecredmond.export.network.BayesianNetwork;
import io.github.alecredmond.export.network.BayesianNetworkBuilder;
import io.github.alecredmond.export.network.cptdefinition.OrderedCptDefinition;
import io.github.alecredmond.export.node.BinaryNode;
import io.github.alecredmond.export.node.BinaryStateOrder;
import io.github.alecredmond.export.node.DefaultBinaryNode;
import io.github.alecredmond.export.probabilitytables.NetworkTable;
import io.github.alecredmond.export.solver.DirectCptWriter;
import io.github.alecredmond.export.solver.IPFPJunctionTreeSolver;
import io.github.alecredmond.export.solver.MultiStageSolver;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ReadMeQuickStartTest {

  public static Stream<Arguments> buildPackageConsumers() {
    Consumer<ConstraintPackage> c1 = ReadMeQuickStartTest::buildCptDefs;
    Consumer<ConstraintPackage> c2 = ReadMeQuickStartTest::buildManualConstraints;
    return Stream.of(c1, c2).map(Arguments::of);
  }

  private static void buildCptDefs(ConstraintPackage constraintPackage) {
    BinaryNode rain = constraintPackage.rain;
    BinaryNode sprinkler = constraintPackage.sprinkler;
    BinaryNode wetGrass = constraintPackage.wetGrass;
    BayesianNetworkBuilder builder = constraintPackage.builder;

    double[] rainCptValues = new double[] {0.2, 0.8};
    double[] sprinklerCptValues = new double[] {0.01, 0.99, 0.4, 0.6};
    double[] wetGrassCptValues = new double[] {0.99, 0.01, 0.8, 0.2, 0.9, 0.1, 0.0, 1.0};
    builder
        .defineCPT(new OrderedCptDefinition(rainCptValues, rain))
        .defineCPT(new OrderedCptDefinition(sprinklerCptValues, rain, sprinkler))
        .defineCPT(new OrderedCptDefinition(wetGrassCptValues, rain, sprinkler, wetGrass));
  }

  private static void buildManualConstraints(ConstraintPackage constraintPackage) {
    BinaryNode rain = constraintPackage.rain;
    BinaryNode sprinkler = constraintPackage.sprinkler;
    BinaryNode wetGrass = constraintPackage.wetGrass;
    BayesianNetworkBuilder builder = constraintPackage.builder;

    builder
        .addConstraint(rain.trueState(), 0.2)
        .addConstraint(sprinkler.trueState(), rain.trueState(), 0.01)
        .addConstraint(sprinkler.trueState(), rain.falseState(), 0.4)
        .addConstraint(wetGrass.trueState(), List.of(rain.trueState(), sprinkler.trueState()), 0.99)
        .addConstraint(wetGrass.trueState(), List.of(rain.trueState(), sprinkler.falseState()), 0.8)
        .addConstraint(wetGrass.trueState(), List.of(rain.falseState(), sprinkler.trueState()), 0.9)
        .addConstraint(wetGrass.trueState(), List.of(rain.falseState(), sprinkler.falseState()), 0);
  }

  @ParameterizedTest
  @MethodSource("buildPackageConsumers")
  void commonTest(Consumer<ConstraintPackage> packageConsumer) {
    // ----- Create the nodes / Define the structure
    BinaryStateOrder stateOrder = BinaryStateOrder.TRUE_FIRST;
    BinaryNode rain = new DefaultBinaryNode("RAIN", stateOrder);
    BinaryNode sprinkler = new DefaultBinaryNode("SPRINKLER", List.of(rain), stateOrder);
    BinaryNode wetGrass = new DefaultBinaryNode("WET GRASS", List.of(rain, sprinkler), stateOrder);

    // ----- Create a network builder
    BayesianNetworkBuilder builder =
        BayesianNetwork.builder()
            .setNetworkName("RAIN, SPRINKLER, WET GRASS")
            .setNodes(rain, sprinkler, wetGrass);

    // ----- Constrain the network
    packageConsumer.accept(new ConstraintPackage(builder, rain, sprinkler, wetGrass));

    // ----- Solve the network
    // Directly infer the CPT entries
    Optional<BayesianNetwork> optNetwork = builder.build(new DirectCptWriter());

    assertTrue(optNetwork.isPresent());

    // Perform an IPFP run
    optNetwork = builder.build(new IPFPJunctionTreeSolver());

    assertTrue(optNetwork.isPresent());

    // Attempt direct inference, or run an IPFP solver if that fails
    optNetwork = builder.build(new MultiStageSolver());

    assertTrue(optNetwork.isPresent());

    BayesianNetwork network = optNetwork.get();

    // ----- Analyse the CPTs
    NetworkTable sprinklerCPT = network.getNetworkTableByNodeName("SPRINKLER");
    double pSprinklerFalseGivenRain =
        sprinklerCPT.getProbability(sprinkler.falseState(), rain.trueState());
    System.out.printf("P(!S|R) = %.2f%n", pSprinklerFalseGivenRain);

    assertEquals(0.99, pSprinklerFalseGivenRain, 1e-3);

    network.printNetwork();

    // ----- Perform direct inference
    InferenceEngine engine = new JunctionTreeAlgorithm(network);
    engine.setObserved(wetGrass.trueState());
    double posteriorRainTrue = engine.getPosteriorProbability(rain.trueState());
    System.out.printf("P(R|W) = %.3f%n", posteriorRainTrue);

    assertEquals(0.358, posteriorRainTrue, 1e-3);

    engine.printObserved();

    // ----- Create random samples
    MonteCarloSampler sampler = new LikelihoodWeightingSampler(network);
    sampler.setObserved(engine.getCurrentObservations());
    SampleCollection sc = sampler.generateSamples(1000);
    int samplesWithRainTrue = sc.countSamplesIncludingStates(rain.trueState());
    System.out.println(samplesWithRainTrue);

    assertEquals(0.358, samplesWithRainTrue / 1000.0, 1e-1);
  }

  record ConstraintPackage(
      BayesianNetworkBuilder builder, BinaryNode rain, BinaryNode sprinkler, BinaryNode wetGrass) {}
}
