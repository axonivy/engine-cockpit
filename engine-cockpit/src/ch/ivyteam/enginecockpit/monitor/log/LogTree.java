package ch.ivyteam.enginecockpit.monitor.log;

import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.apache.commons.io.FileUtils;
import org.primefaces.model.DefaultTreeNode;
import org.primefaces.model.TreeNode;

import ch.ivyteam.ivy.log.provider.LogFile;
import ch.ivyteam.ivy.log.provider.LogFolder;

class LogTree {

  static final String DIRECTORY = "directory";
  static final String FILE = "file";

  static TreeNode<LogNode> of(List<LogFolder> folders) {
    var tree = new DefaultTreeNode<LogNode>(DIRECTORY, null, null);
    for (var folder : folders) {
      var root = directory(tree, folder.name(), folder.name());
      root.setExpanded(true);
      for (var file : folder.files()) {
        var parent = parentOf(root, file.path());
        new DefaultTreeNode<>(FILE, new LogNode(path(folder, file.path()), file.name(), size(file), isEmpty(file)), parent);
      }
    }
    return tree;
  }

  static TreeNode<LogNode> findFile(TreeNode<LogNode> tree, String path) {
    var file = findExact(tree, path);
    if (file != null) {
      return file;
    }
    return tree.getChildren().stream()
        .map(root -> findExact(root, root.getData().path() + "/" + path))
        .filter(Objects::nonNull)
        .findFirst()
        .orElse(null);
  }

  static Optional<LogFile> resolve(List<LogFolder> folders, String path) {
    return folders.stream()
        .filter(folder -> path.startsWith(path(folder, "")))
        .flatMap(folder -> folder.find(path.substring(path(folder, "").length())).stream())
        .findFirst();
  }

  private static String path(LogFolder folder, String filePath) {
    return folder.name() + "/" + filePath;
  }

  private static TreeNode<LogNode> findExact(TreeNode<LogNode> parent, String path) {
    for (var child : parent.getChildren()) {
      if (FILE.equals(child.getType())) {
        if (child.getData().path().equals(path)) {
          return child;
        }
        continue;
      }
      var found = findExact(child, path);
      if (found != null) {
        return found;
      }
    }
    return null;
  }

  private static TreeNode<LogNode> parentOf(TreeNode<LogNode> root, String filePath) {
    var parent = root;
    var names = filePath.split("/");
    for (int i = 0; i < names.length - 1; i++) {
      parent = directory(parent, parent.getData().path() + "/" + names[i], names[i]);
    }
    return parent;
  }

  private static TreeNode<LogNode> directory(TreeNode<LogNode> parent, String path, String name) {
    for (var child : parent.getChildren()) {
      if (DIRECTORY.equals(child.getType()) && child.getData().path().equals(path)) {
        return child;
      }
    }
    var node = new DefaultTreeNode<>(DIRECTORY, new LogNode(path, name, "", false), parent);
    node.setSelectable(false);
    return node;
  }

  private static boolean isEmpty(LogFile file) {
    try {
      return file.size() == 0;
    } catch (IOException _) {
      return false;
    }
  }

  static String size(LogFile file) {
    try {
      return FileUtils.byteCountToDisplaySize(file.size());
    } catch (IOException _) {
      return "";
    }
  }
}
