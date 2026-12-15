package ch.ivyteam.enginecockpit.commons;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;

import org.junit.jupiter.api.Test;

import ch.ivyteam.ivy.application.config.Meta;

class TestProperty {

  public interface DeprecatedFlag {
    boolean deprecated();
  }

  @Test
  void deprecatedMetadataIsExposed() {
    var meta = (Meta) Proxy.newProxyInstance(getClass().getClassLoader(),
        new Class<?>[] {Meta.class, DeprecatedFlag.class},
        (_, method, _) -> method.getName().equals("deprecated") ? true : null);

    var property = new Property("legacy", "value", meta, false);

    assertThat(property.isDeprecated()).isTrue();
  }

  @Test
  void propertyWithoutMetadataIsNotDeprecated() {
    var property = new Property("current", "value");

    assertThat(property.isDeprecated()).isFalse();
  }
}
