package ch.ivyteam.enginecockpit.services.rest;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ch.ivyteam.ivy.configuration.restricted.ConfigKey;
import ch.ivyteam.ivy.configuration.restricted.IConfiguration;

class VariableProperties {

  private static final Pattern DYNAMIC_VARIABLE_EXPRESSION = Pattern.compile("\\$\\{ivy\\.var\\.([^{}]+)}");

  private IConfiguration config;
  private String restClientKey;

  public VariableProperties(IConfiguration config, String restClientKey) {
    this.config = config;
    this.restClientKey = restClientKey;
  }

  List<VariableProperty> forProperties(List<String> propertyNames) {
    return propertyNames.stream().flatMap(p -> findDynamicVariable(p).stream()).toList();
  }

  Optional<VariableProperty> findDynamicVariable(String propertyName) {
    var key = ConfigKey.create("RestClients")
        .append(restClientKey)
        .append("Properties")
        .append(propertyName);
    var configProperty = config.getProperty(key);
    if (configProperty.isEmpty()) {
      return Optional.empty();
    }

    var rawValue = configProperty.get().raw();
    Matcher matcher = DYNAMIC_VARIABLE_EXPRESSION.matcher(rawValue);
    if (!matcher.matches()) {
      return Optional.empty();
    }
    return Optional.of(new VariableProperty(propertyName, matcher.group(1), rawValue));
  }

  static record VariableProperty(String propertyName, String varName, String rawValue) {
  }

}
