package ch.ivyteam.enginecockpit.services;

import ch.ivyteam.enginecockpit.commons.Property;
import ch.ivyteam.ivy.application.app.Application;
import ch.ivyteam.ivy.variables.application.ApplicationVariables;

public final class VariablePropertyUpdater {

  private VariablePropertyUpdater() {}

  public static boolean update(Application app, Property property) {
    var variableName = property.getVariableName();
    if (variableName == null) {
      return false;
    }
    ApplicationVariables.of(app).set(variableName, property.getValue());
    return true;
  }
}
