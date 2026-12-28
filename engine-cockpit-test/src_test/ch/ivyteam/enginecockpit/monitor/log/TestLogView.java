package ch.ivyteam.enginecockpit.monitor.log;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.primefaces.model.TreeNode;

import ch.ivyteam.ivy.log.provider.LogFile;
import ch.ivyteam.ivy.log.provider.LogFolder;

class TestLogView {

  @TempDir
  Path logs;

  private LogFolder folder;

  @BeforeEach
  void beforeEach() {
    folder = new LogFolder(logs);
  }

  @Test
  void tree() throws IOException {
    write("ivy.log", "ivy");
    write("sub/a.log", "a");
    write("sub/nested/deep.log", "deep");

    var tree = LogTree.of(List.of(folder));
    assertThat(tree.getChildren()).extracting(n -> n.getData().name()).containsExactly(folder.name());

    var root = tree.getChildren().getFirst();
    assertThat(root.isExpanded()).isTrue();
    assertThat(root.isSelectable()).isFalse();
    assertThat(root.getChildren()).extracting(n -> n.getData().name()).containsExactly("sub", "ivy.log");
    assertThat(root.getChildren()).extracting(TreeNode::getType).containsExactly(LogTree.DIRECTORY, LogTree.FILE);

    var sub = root.getChildren().getFirst();
    assertThat(sub.isSelectable()).isFalse();
    assertThat(sub.getChildren()).extracting(n -> n.getData().path())
        .containsExactly(folder.name() + "/sub/nested", folder.name() + "/sub/a.log");
  }

  @Test
  void tree_empty() {
    assertThat(LogTree.of(List.of()).getChildren()).isEmpty();
    assertThat(LogTree.of(List.of(folder)).getChildren().getFirst().getChildren()).isEmpty();
  }

  @Test
  void tree_emptyFile() throws IOException {
    write("empty.log", "");
    write("ivy.log", "ivy");
    var tree = LogTree.of(List.of(folder));
    assertThat(LogTree.findFile(tree, "empty.log").getData().emptyFile()).isTrue();
    assertThat(LogTree.findFile(tree, "ivy.log").getData().emptyFile()).isFalse();
    assertThat(tree.getChildren().getFirst().getData().emptyFile()).isFalse();
  }

  @Test
  void findFile() throws IOException {
    write("sub/nested/deep.log", "deep");
    var tree = LogTree.of(List.of(folder));
    var path = folder.name() + "/sub/nested/deep.log";
    var node = new LogNode(path, "deep.log", "4 bytes", false);
    assertThat(LogTree.findFile(tree, path).getData()).isEqualTo(node);
    assertThat(LogTree.findFile(tree, "sub/nested/deep.log").getData()).isEqualTo(node);
    assertThat(LogTree.findFile(tree, "sub")).isNull();
    assertThat(LogTree.findFile(tree, "missing.log")).isNull();
  }

  @Test
  void multipleFolders_sameFileName(@TempDir Path otherLogs) throws IOException {
    write("ivy.log", "ivy");
    Files.writeString(otherLogs.resolve("ivy.log"), "other");
    var other = new LogFolder(otherLogs);
    var folders = List.of(folder, other);

    var tree = LogTree.of(folders);
    assertThat(tree.getChildren()).hasSize(2);
    assertThat(LogTree.findFile(tree, "ivy.log").getData().path()).isEqualTo(folder.name() + "/ivy.log");

    var otherPath = other.name() + "/ivy.log";
    assertThat(LogTree.findFile(tree, otherPath).getData().path()).isEqualTo(otherPath);
    assertThat(LogTree.resolve(folders, otherPath).orElseThrow().file()).hasContent("other");
  }

  @Test
  void resolve_onlyFilesOfLogFolders() throws IOException {
    write("ivy.log", "ivy");
    var folders = List.of(folder);
    assertThat(LogTree.resolve(folders, folder.name() + "/ivy.log")).isPresent();
    assertThat(LogTree.resolve(folders, folder.name() + "/../ivy.log")).isEmpty();
    assertThat(LogTree.resolve(folders, "ivy.log")).isEmpty();
  }

  @Test
  void content() throws IOException {
    assertThat(view(write("ivy.log", "one\ntwo\n")).getContent()).isEqualTo("one\ntwo");
    assertThat(view(write("empty.log", "")).getContent()).isEqualTo("empty.log is empty");
    assertThat(view(write("broken.log.gz", "no gzip")).getContent()).startsWith("Could not read broken.log.gz");
  }

  @Test
  void content_onlyLastLines() throws IOException {
    var exact = lines(1, LogView.LINES);
    assertThat(view(write("exact.log", exact)).getContent()).isEqualTo(exact);

    var tooMany = lines(1, LogView.LINES + 5);
    assertThat(view(write("many.log", tooMany)).getContent())
        .isEqualTo(LogView.MORE + "\n \n" + lines(6, LogView.LINES + 5));
  }

  @Test
  void uri() {
    assertThat(LogView.uri("sub/it's & more.log")).isEqualTo("logs.xhtml?fileName=sub%2Fit%27s+%26+more.log");
  }

  private static String lines(int from, int to) {
    return IntStream.rangeClosed(from, to).mapToObj(i -> "line " + i).collect(Collectors.joining("\n"));
  }

  private static LogView view(LogFile file) {
    return new LogView(file.path(), file);
  }

  private LogFile write(String name, String content) throws IOException {
    var file = logs.resolve(name);
    Files.createDirectories(file.getParent());
    Files.writeString(file, content);
    return folder.find(name).orElseThrow();
  }
}
