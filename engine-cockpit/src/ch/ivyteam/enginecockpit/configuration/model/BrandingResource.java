package ch.ivyteam.enginecockpit.configuration.model;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.primefaces.model.DefaultStreamedContent;
import org.primefaces.model.StreamedContent;

import ch.ivyteam.util.mime.MimeTypeEvaluator;

public class BrandingResource {

  private final String label;
  private final String name;
  private final Path path;
  private final String description;

  public BrandingResource(String label, String resourceName, Path path, String description) {
    this.label = label;
    this.name = resourceName;
    this.path = path;
    this.description = description;
  }

  public String getLabel() {
    return label;
  }

  public String getName() {
    return name;
  }

  public StreamedContent getImage() {
    return DefaultStreamedContent.builder()
        .contentType(MimeTypeEvaluator.ofFilename(path.getFileName().toString()))
        .stream(() -> {
          try {
            return Files.newInputStream(path);
          } catch (IOException ex) {
            throw new UncheckedIOException(ex);
          }
        })
        .build();
  }

  public String getDescription() {
    return description;
  }

}
