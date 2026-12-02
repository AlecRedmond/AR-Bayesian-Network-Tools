package io.github.alecredmond.internal.method.network.validator;

import io.github.alecredmond.exceptions.BayesNetIDException;
import io.github.alecredmond.export.node.Node;
import io.github.alecredmond.export.node.NodeState;
import io.github.alecredmond.internal.application.network.BayesianNetworkData;
import java.io.Serializable;
import java.util.*;
import java.util.function.Function;
import lombok.Data;

@Data
public class NetworkIdValidator implements NetworkValidator {
  private static final String ID = "an identifier";
  private static final String NAME = "a name";

  @Override
  public void validateData(BayesianNetworkData networkData) {
    List<Node> nodes = Arrays.asList(networkData.getNodes());
    Set<Serializable> checkedIds = new HashSet<>();
    validateNodes(nodes, checkedIds);
    validateStates(nodes, checkedIds);
  }

  private void validateStates(List<Node> nodes, Set<Serializable> checkedIds) {
    for (Node node : nodes) {
      List<NodeState> states = node.getStates();
      if (states == null) {
        throw new NullPointerException("Null states list in node: " + node);
      }
      validateNoNullsOrDupes(states, NodeState::getId, checkedIds, ID);
      Set<String> names = new HashSet<>();
      validateNoNullsOrDupes(states, NodeState::getName, names, NAME);
    }
  }

  private void validateNodes(List<Node> nodes, Set<Serializable> checkedIds) {
    validateNoNullsOrDupes(nodes, Node::getId, checkedIds, ID);
    Set<String> checkedNames = new HashSet<>();
    validateNoNullsOrDupes(nodes, Node::getName, checkedNames, NAME);
  }

  private <T, U> void validateNoNullsOrDupes(
      Collection<T> input, Function<T, U> checkGet, Set<U> checked, String typeChecked) {
    for (T t : input) {
      U u = checkGet.apply(t);
      if (u == null) {
        throwNullValueException(t, typeChecked);
      }
      if (!checked.add(u)) {
        throwDuplicateException(t, u, typeChecked);
      }
    }
  }

  private <T> void throwNullValueException(T t, String typeChecked) {
    throw new BayesNetIDException("Input %s contained %s that was null".formatted(t, typeChecked));
  }

  private <T, U> void throwDuplicateException(T t, U u, String typeChecked) {
    throw new BayesNetIDException("Duplicated %s found in %s : %s".formatted(typeChecked, t, u));
  }
}
