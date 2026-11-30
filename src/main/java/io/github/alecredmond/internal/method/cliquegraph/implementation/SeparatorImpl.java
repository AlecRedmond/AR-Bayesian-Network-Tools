package io.github.alecredmond.internal.method.cliquegraph.implementation;

import io.github.alecredmond.export.node.Node;
import io.github.alecredmond.export.node.NodeState;
import io.github.alecredmond.export.probabilitytables.Clique;
import io.github.alecredmond.export.probabilitytables.ProbabilityTable;
import io.github.alecredmond.export.probabilitytables.Separator;
import io.github.alecredmond.internal.application.cliquegraph.SeparatorData;
import io.github.alecredmond.internal.application.printer.PrinterPropertyConfigs;
import io.github.alecredmond.internal.application.printer.TableCellMatrix;
import io.github.alecredmond.internal.method.printer.LineGenerator;
import io.github.alecredmond.internal.method.printer.PrintableTable;
import io.github.alecredmond.internal.method.printer.TableMatrixFactory;
import io.github.alecredmond.internal.method.probabilitytables.JunctionTreeTable;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import lombok.experimental.Delegate;

public class SeparatorImpl implements Separator, PrintableTable {
  private final SeparatorData data;

  public SeparatorImpl(SeparatorData separatorData) {
    this.data = separatorData;
  }

  @Override
  public void passMessageFrom(Clique start) {
    data.getMessagePassers().get(start).transfer();
  }

  @Override
  public void resetPotentials() {
    JunctionTreeTable table = data.getTable();
    double marginalised = 1.0 / table.getProbabilities().length;
    Arrays.fill(table.getProbabilities(), marginalised);
  }

  @Override
  public double sumPotentials(Collection<NodeState> states) {
    return data.getTable().sumProbabilities(states);
  }

  @Override
  public Set<Node> getNodes() {
    return data.getNodes();
  }

  @Override
  public List<String> generateLines(PrinterPropertyConfigs configs) {
    return new LineGenerator<>(this, configs).generateLines(buildCellMatrix(configs));
  }

  @Override
  public TableCellMatrix buildCellMatrix(PrinterPropertyConfigs configs) {
    return new TableMatrixFactory(this, configs).buildMatrix();
  }

  @Delegate
  private ProbabilityTable getTable() {
    return data.getTable();
  }
}
