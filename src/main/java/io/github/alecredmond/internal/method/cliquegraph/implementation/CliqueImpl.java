package io.github.alecredmond.internal.method.cliquegraph.implementation;

import static io.github.alecredmond.export.inference.ObservationStatus.UNOBSERVED;

import io.github.alecredmond.export.inference.NodeObservation;
import io.github.alecredmond.export.node.Node;
import io.github.alecredmond.export.node.NodeState;
import io.github.alecredmond.export.probabilitytables.Clique;
import io.github.alecredmond.export.probabilitytables.ProbabilityTable;
import io.github.alecredmond.export.probabilitytables.Separator;
import io.github.alecredmond.internal.application.cliquegraph.CliqueData;
import io.github.alecredmond.internal.application.printer.PrinterPropertyConfigs;
import io.github.alecredmond.internal.application.printer.TableCellMatrix;
import io.github.alecredmond.internal.method.printer.LineGenerator;
import io.github.alecredmond.internal.method.printer.PrintableTable;
import io.github.alecredmond.internal.method.printer.TableMatrixFactory;
import io.github.alecredmond.internal.method.probabilitytables.tabletransfer.TableTransfer;
import java.util.*;
import lombok.experimental.Delegate;

public class CliqueImpl implements Clique, PrintableTable {
  private final CliqueData data;

  public CliqueImpl(CliqueData data) {
    this.data = data;
  }

  @Override
  public void applyPotentials(Map<Node, NodeObservation> observationMap) {
    data.getTable().setObserved(filterContains(observationMap));
  }

  private List<NodeObservation> filterContains(Map<Node, NodeObservation> observationMap) {
    return getNodes().stream()
        .map(observationMap::get)
        .filter(obs -> !obs.status().equals(UNOBSERVED))
        .toList();
  }

  @Override
  public Set<Node> getNodes() {
    return data.getNodes();
  }

  @Override
  public Map<Clique, Separator> getSeparatorMap() {
    return data.getSeparatorMap();
  }

  @Override
  public void writePotentialsFromNetwork() {
    Arrays.fill(data.getTable().getProbabilities(), 1.0);
    data.getWriteFromCPTs().forEach(TableTransfer::transfer);
    normalizeTable();
    copyWeightsToBackup();
  }

  private void copyWeightsToBackup() {
    double[] solvedProbabilities = data.getTable().getVector().getProbabilities();
    double[] backup = data.getTable().getBackupVector().getProbabilities();
    System.arraycopy(solvedProbabilities, 0, backup, 0, backup.length);
  }

  @Override
  public void exportPotentialsToTables() {
    data.getWriteToExternal().forEach(TableTransfer::transfer);
  }

  @Override
  public int getCliqueIndex() {
    return data.getCliqueIndex();
  }

  @Override
  public List<String> generateLines(PrinterPropertyConfigs configs) {
    return new LineGenerator<>(this, configs).generateLines(buildCellMatrix(configs));
  }

  @Override
  public TableCellMatrix buildCellMatrix(PrinterPropertyConfigs configs) {
    return new TableMatrixFactory(this, configs).buildMatrix();
  }

  @Override
  public void resetPotentials() {
    data.getTable().resetObservations();
  }

  @Override
  public double sumPotentials(Collection<NodeState> states) {
    return data.getTable().sumProbabilities(states);
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder("Clique : ");
    getNodes().forEach(node -> sb.append(node.toString()).append(" "));
    return sb.toString();
  }

  @Delegate
  private ProbabilityTable getTable() {
    return data.getTable();
  }
}
