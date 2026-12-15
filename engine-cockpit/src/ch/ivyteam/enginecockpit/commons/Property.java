package ch.ivyteam.enginecockpit.commons;

import java.util.function.Function;
import java.util.regex.Pattern;

import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

import ch.ivyteam.ivy.application.app.Application;
import ch.ivyteam.ivy.application.config.Config;
import ch.ivyteam.ivy.application.config.Meta;
import ch.ivyteam.ivy.configuration.restricted.ConfigValueFormat;

public class Property {
  private static final Pattern IVY_VARIABLE = Pattern.compile("\\$\\{ivy\\.var\\.([^{}]+)}");

  private String name;
  private String value;
  private String variableName = null;
  private boolean sensitive = false;
  private boolean deprecated = false;
  private boolean isDefault;

  public Property() {
  }

  public Property(String name, String value) {
    this(name, value, (Meta) null, false);
  }

  public Property(String name, String value, boolean isDefault) {
    this.name = name;
    this.value = value;
    this.isDefault = isDefault;
  }

  public Property(String name, String value, Meta meta, boolean isDefault) {
    this(name, value, meta, isDefault, (Application) null);
  }

  public Property(String name, String value, Meta meta, boolean isDefault, Application app) {
    this(name, value, meta, isDefault,
        app == null ? null : variableName -> variableMeta(app, variableName));
  }

  Property(String name, String value, Meta meta, boolean isDefault, Function<String, Meta> variableMeta) {
    this.name = name;
    this.value = value;
    this.isDefault = isDefault;

    if (meta != null) {
      this.sensitive = meta.format() == ConfigValueFormat.PASSWORD;
      this.deprecated = isDeprecated(meta);
      if (meta.format() == ConfigValueFormat.EXPRESSION) {
        var matcher = IVY_VARIABLE.matcher(meta.defaultValue());
        if (matcher.matches()) {
          variableName = matcher.group(1);
        }
      }
      if (isDynamic() && variableMeta != null) {
        var variable = variableMeta.apply(variableName);
        sensitive |= variable != null && variable.format() == ConfigValueFormat.PASSWORD;
      }
    }
  }

  private static boolean isDeprecated(Meta meta) {
    try {
      // The deprecated metadata flag is being introduced in the core API. Keep the cockpit
      // compatible with engines that do not yet expose it.
      var deprecated = metadataFlagMethod(meta);
      return deprecated == null ? false : (boolean) deprecated.invoke(meta);
    } catch (ReflectiveOperationException e) {
      throw new IllegalStateException("Could not read deprecated metadata", e);
    }
  }

  private static java.lang.reflect.Method metadataFlagMethod(Meta meta) {
    try {
      return Meta.class.getMethod("deprecated");
    } catch (NoSuchMethodException _) {
      try {
        return meta.getClass().getMethod("deprecated");
      } catch (NoSuchMethodException _) {
        return null;
      }
    }
  }

  private static Meta variableMeta(Application app, String variableName) {
    var variable = Config.of(app).get("Variables." + variableName);
    return variable == null ? null : variable.meta();
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getValue() {
    return value;
  }

  public void setValue(String value) {
    this.value = value;
  }

  public boolean isSensitive() {
    return sensitive;
  }

  public boolean isDeprecated() {
    return deprecated;
  }

  public void setSensitive(boolean sensitive) {
    this.sensitive = sensitive;
  }

  public boolean isDefault() {
    return isDefault;
  }

  public boolean isDynamic() {
    return variableName != null;
  }

  public String getVariableName() {
    return variableName;
  }

  public String getVariableReference() {
    return isDynamic() ? "${ivy.var." + variableName + "}" : "";
  }

  public String getDisplayValue() {
    if (isDynamic()) {
      return getVariableReference();
    }
    return sensitive ? "*****" : value;
  }

  public String getResolvedValue() {
    if (!isDynamic()) {
      return null;
    }
    return sensitive ? "*****" : value;
  }

  @Override
  public boolean equals(Object obj) {
    if (!(obj instanceof Property)) {
      return false;
    }
    if (obj == this) {
      return true;
    }
    Property other = (Property) obj;
    return new EqualsBuilder()
        .append(name, other.getName())
        .append(value, other.getValue())
        .append(sensitive, other.isSensitive())
        .isEquals();
  }

  @Override
  public int hashCode() {
    return new HashCodeBuilder()
        .append(name)
        .append(value)
        .append(sensitive)
        .toHashCode();
  }
}
