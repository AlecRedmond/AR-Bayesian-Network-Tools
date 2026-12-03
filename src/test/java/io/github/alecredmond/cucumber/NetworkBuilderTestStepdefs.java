package io.github.alecredmond.cucumber;

import static org.junit.jupiter.api.Assertions.*;

import io.cucumber.java.en.*;
import io.github.alecredmond.exceptions.NetworkStructureException;
import io.github.alecredmond.export.network.BayesianNetwork;
import io.github.alecredmond.export.network.BayesianNetworkBuilder;
import io.github.alecredmond.export.node.DefaultNode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class NetworkBuilderTestStepdefs {
  private BayesianNetworkBuilder builder;
  private Map<String, DefaultNode> nodeNameMap;

  @Given("an empty network builder")
  public void newEmptyNetworkBuilder() {
    this.builder = BayesianNetwork.builder();
    this.nodeNameMap = new HashMap<>();
  }

  @Then("building the network will fail with a network structure exception")
  public void buildingTheNetworkWillFailWithANetworkStructureException() {
    assertThrows(NetworkStructureException.class, () -> builder.build());
  }

  @Then("building the network will succeed")
  public void buildingTheNetworkWillSucceed() {
    assertTrue(builder.build().isPresent());
  }

  @Given("I add the following node with states:")
  public void addingNodeWithTheFollowingStates(Map<String, List<String>> nodeInput) {
    nodeInput.forEach(
        (nodeName, stateNames) -> nodeNameMap.put(nodeName, new DefaultNode(nodeName, stateNames)));
  }

  @Then("I add the following nodes:")
  public void iAddTheFollowingNodes(Map<String, List<String>> nodeInput) {
    nodeInput.forEach(
        (nodeName, stateNames) -> nodeNameMap.put(nodeName, new DefaultNode(nodeName, stateNames)));
  }

  @Then("And define each node's parent structure:")
  public void andDefineEachNodeSParentStructure(Map<String, String> parentMap) {
    parentMap.forEach(
        (childNodeName, parentNodeName) -> {
          DefaultNode child = nodeNameMap.get(childNodeName);
          DefaultNode parent = nodeNameMap.get(parentNodeName);
          child.setParents(List.of(parent));
        });
  }

  @Then("connecting {string} to its parent {string}")
  public void connectChildToParent(String childName, String parentName) {
    nodeNameMap.get(childName).setParents(List.of(nodeNameMap.get(parentName)));
  }

  @When("adding a stateless node {string} with parent {string}")
  public void addingAStatelessNodeWithParent(String newNodeName, String parentName) {
    DefaultNode node = new DefaultNode(newNodeName, List.of(), nodeNameMap.get(parentName));
    nodeNameMap.put(newNodeName, node);
  }

  @Then("ensuring all nodes are set in the builder")
  public void ensuringAllNodesAreSetInTheBuilder() {
    builder.setNodes(new ArrayList<>(nodeNameMap.values()));
  }
}
