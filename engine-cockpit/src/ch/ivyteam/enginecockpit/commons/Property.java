package ch.ivyteam.enginecockpit.commons;

import java.util.regex.Pattern;

import org.apache.commons.lang3.builder.EqualsBuilder;
import org.apache.commons.lang3.builder.HashCodeBuilder;

import ch.ivyteam.ivy.application.config.Meta;
import ch.ivyteam.ivy.configuration.restricted.ConfigValueFormat;

public class Property {
  private static final Pattern IVY_VARIABLE = Pattern.compile("\\$\\{ivy\\.var\\.([^{}]+)}");

  private String name;
  private String value;
  private String variableName;
  private boolean sensitive;
  private boolean isDefault;

  public Property() {}

  public Property(String name, String value) {
    this(name, value, null, false);
  }

  public Property(String name, String value, boolean isDefault) {
    this.name = name;
    this.value = value;
    this.isDefault = isDefault;
  }

  public Property(String name, String value, Meta meta, boolean isDefault) {
    this.name = name;
    this.value = value;
    this.isDefault = isDefault;
    this.sensitive = meta != null ? meta.format() == ConfigValueFormat.PASSWORD : false;
    if (meta != null) {
      var unresolvedValue = meta.unresolvedValue();
      if (unresolvedValue != null) {
        var matcher = IVY_VARIABLE.matcher(unresolvedValue);
        if (matcher.matches()) {
          variableName = matcher.group(1);
        }
      }
    }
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

  public void setSensitive(boolean sensitive) {
    this.sensitive = sensitive;
  }

  public boolean isDefault() {
    return isDefault;
  }

  public String getVariableName() {
    return variableName;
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
