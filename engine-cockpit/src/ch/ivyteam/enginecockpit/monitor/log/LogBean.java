package ch.ivyteam.enginecockpit.monitor.log;

import java.io.Serializable;

import org.apache.commons.lang3.StringUtils;
import org.primefaces.PrimeFaces;
import org.primefaces.event.NodeSelectEvent;
import org.primefaces.model.TreeNode;

import ch.ivyteam.ivy.environment.Ivy;
import ch.ivyteam.ivy.log.provider.LogFolder;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;

@Named
@ViewScoped
public class LogBean implements Serializable {

  private static final String DEFAULT_LOG = "ivy.log";

  private String fileName;
  private TreeNode<LogNode> tree;
  private LogView log;

  public void setFileName(String fileName) {
    this.fileName = fileName;
  }

  public String getFileName() {
    return fileName;
  }

  public void onload() {
    tree = LogTree.of(LogFolder.all());
    if (StringUtils.isBlank(fileName)) {
      fileName = DEFAULT_LOG;
    }
    var node = LogTree.findFile(tree, fileName);
    if (node == null) {
      return;
    }
    node.setSelected(true);
    for (var parent = node.getParent(); parent != null; parent = parent.getParent()) {
      parent.setExpanded(true);
    }
    show(node.getData());
  }

  public void onSelect(NodeSelectEvent event) {
    show((LogNode) event.getTreeNode().getData());
    PrimeFaces.current().executeScript("history.replaceState(null, '', '" + LogView.uri(fileName) + "')");
  }

  private void show(LogNode node) {
    fileName = node.path();
    log = LogTree.resolve(LogFolder.all(), fileName)
        .map(file -> new LogView(fileName, file))
        .orElse(null);
  }

  public TreeNode<LogNode> getTree() {
    return tree;
  }

  public LogView getLog() {
    return log;
  }

  public String getNotFoundMessage() {
    return Ivy.cm().content("/logs/LogNotFoundMessage").replace("file", fileName).get();
  }
}
