package ch.ivyteam.enginecockpit.monitor.log;

import java.io.Serializable;

public record LogNode(String path, String name, String size, boolean emptyFile) implements Serializable {

}
