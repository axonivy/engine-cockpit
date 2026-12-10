package ch.ivyteam.enginecockpit.commons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import ch.ivyteam.ivy.application.config.Meta;
import ch.ivyteam.ivy.configuration.restricted.ConfigValueFormat;

class TestProperty {

  @Test
  void variableName() {
    var property = new Property("apiKey", "resolved", expression("${ivy.var.apiSecret}"), false);

    assertThat(property.getVariableName()).isEqualTo("apiSecret");
  }

  @Test
  void compositeExpressionIsNotVariable() {
    var property = new Property("uri", "resolved", expression("https://${ivy.var.host}/api"), false);

    assertThat(property.getVariableName()).isNull();
  }

  private static Meta expression(String value) {
    return new Meta() {

      @Override
      public String defaultValue() {
        return "";
      }

      @Override
      public String unresolvedValue() {
        return value;
      }

      @Override
      public String description() {
        return "";
      }

      @Override
      public ConfigValueFormat format() {
        return ConfigValueFormat.EXPRESSION;
      }

      @Override
      public List<String> enumerationValues() {
        return List.of();
      }
    };
  }
}
