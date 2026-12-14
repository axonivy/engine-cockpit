package ch.ivyteam.enginecockpit.configuration;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;

import ch.ivyteam.enginecockpit.configuration.model.ConfigProperty;
import ch.ivyteam.enginecockpit.configuration.model.ConfigView;
import ch.ivyteam.enginecockpit.system.ManagerBean;
import ch.ivyteam.ivy.application.app.Application;
import ch.ivyteam.ivy.environment.Ivy;
import ch.ivyteam.ivy.variables.application.ApplicationVariables;
import ch.ivyteam.ivy.vars.Variables;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

@Named
@ViewScoped
public class VariableBean implements ConfigView, Serializable {

  private List<ConfigProperty> variables;
  private List<ConfigProperty> filteredVariables;
  private String filter;
  private ConfigProperty activeVariable;
  private Application app;
  @Inject
  private ManagerBean managerBean;

  @PostConstruct
  public void init() {
    reloadVariables();
  }

  public void reloadVariables() {
    activeVariable = new ConfigProperty();
    filteredVariables = null;
    app = managerBean.getSelectedApplication();
    if (app == null) {
      variables = new ArrayList<>();
      return;
    }
    variables = variables().all().stream()
        .filter(Objects::nonNull)
        .map(ConfigProperty::new)
        .collect(Collectors.toList());
  }

  @Override
  public List<ConfigProperty> getConfigs() {
    return variables;
  }

  @Override
  public List<ConfigProperty> getFilteredConfigs() {
    return filteredVariables;
  }

  @Override
  public void setFilteredConfigs(List<ConfigProperty> filteredConfigs) {
    this.filteredVariables = filteredConfigs;
  }

  @Override
  public String getFilter() {
    return filter;
  }

  @Override
  public void setFilter(String filter) {
    this.filter = filter;
  }

  public void setApplicationName(String applicationName) {
    if (StringUtils.isBlank(applicationName)) {
      return;
    }
    managerBean.selectApplication(applicationName);
    reloadVariables();
  }

  public String getApplicationName() {
    return managerBean.getSelectedApplicationName();
  }

  public void setVariableName(String variableName) {
    if (StringUtils.isBlank(variableName)) {
      return;
    }
    filter = variableName;
    filteredVariables = variables.stream()
        .filter(variable -> variable.getKey().contains(variableName))
        .collect(Collectors.toList());
  }

  public String getVariableName() {
    return filter;
  }

  @Override
  public void setActiveConfig(String configKey) {
    if (StringUtils.isNotBlank(configKey)) {
      var variable = variables().variable(configKey);
      if (variable != null) {
        activeVariable = new ConfigProperty(variable);
        return;
      }
    }
    activeVariable = new ConfigProperty();
  }

  @Override
  public ConfigProperty getActiveConfig() {
    return activeVariable;
  }

  @Override
  public void resetConfig() {
    variables().reset(activeVariable.getKey());
    String message =
        Ivy.cm().content("/configuration/ConfigResetToDefault").replace("config", activeVariable.getKey()).get();
    reloadAndUiMessage(message);
  }

  @Override
  public void saveConfig() {
    variables().set(activeVariable.getKey(), activeVariable.getValue());
    String message = Ivy.cm().content("/configuration/ConfigSaved").replace("config", activeVariable.getKey()).get();
    reloadAndUiMessage(message);
  }

  private void reloadAndUiMessage(String message) {
    FacesContext.getCurrentInstance().addMessage("msgs", new FacesMessage(message));
    reloadVariables();
  }

  private Variables variables() {
    return ApplicationVariables.of(app);
  }
}
