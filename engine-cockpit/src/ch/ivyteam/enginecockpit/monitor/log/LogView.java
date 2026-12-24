package ch.ivyteam.enginecockpit.monitor.log;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import org.primefaces.model.DefaultStreamedContent;
import org.primefaces.model.StreamedContent;

import ch.ivyteam.ivy.log.provider.LogFile;

public class LogView {

  static final int LINES = 1000;
  static final String MORE = "... open or download the log file to see more";

  private final String path;
  private final LogFile file;
  private final String content;
  private final String size;

  LogView(String path, LogFile file) {
    this.path = path;
    this.file = file;
    this.content = readContent();
    this.size = LogTree.size(file);
  }

  public String getFileName() {
    return path;
  }

  private String readContent() {
    try {
      var lines = file.lastLines(LINES + 1);
      if (lines.isEmpty()) {
        return path + " is empty";
      }
      if (lines.size() > LINES) {
        return MORE + "\n \n" + String.join("\n", lines.subList(1, lines.size()));
      }
      return String.join("\n", lines);
    } catch (IOException ex) {
      return "Could not read " + path + ": " + ex.getMessage();
    }
  }

  public String getContent() {
    return content;
  }

  public String getSize() {
    return size;
  }

  public StreamedContent getFile() {
    return DefaultStreamedContent.builder()
        .stream(() -> {
          try {
            return file.newInputStream();
          } catch (IOException ex) {
            throw new RuntimeException(ex);
          }
        })
        .contentType(file.compressed() ? "application/gzip" : "text/plain")
        .name(file.name())
        .build();
  }

  public static String uri(String fileName) {
    return "logs.xhtml?fileName=" + URLEncoder.encode(fileName, StandardCharsets.UTF_8);
  }
}
