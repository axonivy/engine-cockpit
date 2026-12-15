package ch.ivyteam.enginecockpit.services.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.ws.rs.core.UriBuilder;

import org.apache.commons.lang3.StringUtils;

import ch.ivyteam.enginecockpit.application.model.Application;
import ch.ivyteam.enginecockpit.commons.Feature;
import ch.ivyteam.enginecockpit.commons.Property;
import ch.ivyteam.ivy.rest.client.RestClient;
import ch.ivyteam.ivy.rest.client.config.restricted.ClientProperties;

@SuppressWarnings("restriction")
public class RestClientDto implements IService {
  private final String name;
  private String url;
  private final String description;
  private final List<Property> properties;
  private String password;
  private String username;
  private final String originalUsername;
  private final List<Feature> features;
  private final UUID uniqueId;
  private boolean usernameChanged;
  private boolean passwordChanged;
  private final Map<String, Object> connectionProps;

  public RestClientDto(RestClient client) {
    this(client, null);
  }

  public RestClientDto(RestClient client, Application app) {
    name = client.name();
    url = client.uri();
    description = client.description();
    uniqueId = client.uniqueId();
    var metas = client.metas();
    properties = client.properties().stream()
        .map(p -> new Property(p.key(), p.value(), metas.get(p.key()), p.isDefault(), app))
        .collect(Collectors.toList());
    var passwordProperty = properties.stream().filter(p -> "password".equalsIgnoreCase(p.getName()))
        .findFirst();
    password = passwordProperty
        .map(property -> property.isDynamic() ? property.getVariableReference() : property.getValue())
        .orElse("");
    username = properties.stream().filter(p -> "username".equalsIgnoreCase(p.getName()))
        .map(Property::getValue).findFirst().orElse("");
    originalUsername = username;
    features = client.features().stream()
        .map(f -> new Feature(f.clazz(), f.isDefault()))
        .collect(Collectors.toList());
    passwordChanged = false;
    usernameChanged = false;
    var propMap = new HashMap<String, String>();
    for (ch.ivyteam.ivy.rest.client.RestClientProperty prop : client.properties()) {
      propMap.put(prop.key(), prop.value());
    }
    connectionProps = ClientProperties.clientProps(propMap);
  }

  public UUID getUniqueId() {
    return uniqueId;
  }

  public String getName() {
    return name;
  }

  public String getViewUrl(String app) {
    return UriBuilder.fromPath("restclientdetail.xhtml")
        .queryParam("app", app)
        .queryParam("name", name)
        .build()
        .toString();
  }

  public String getUrl() {
    return url;
  }

  public String getConnectionUrl() {
    try {
      return UriBuilder.fromUri(url).resolveTemplates(connectionProps).build().toASCIIString();
    } catch (Exception ex) {
      return url;
    }
  }

  public String getDescription() {
    return description;
  }

  public String getAuthType() {
    return new RestClientAuthTypeCalculator(features).get();
  }

  public String getUsername() {
    return username;
  }

  public boolean isUsernameDynamic() {
    return isDynamicProperty("username");
  }

  @Override
  public String getPassword() {
    return password;
  }

  public boolean isPasswordDynamic() {
    return isDynamicProperty("password");
  }

  private boolean isDynamicProperty(String name) {
    return properties.stream()
        .filter(property -> name.equalsIgnoreCase(property.getName()))
        .findFirst()
        .map(Property::isDynamic)
        .orElse(false);
  }

  @Override
  public boolean passwordChanged() {
    return passwordChanged;
  }

  public boolean usernameChanged() {
    return usernameChanged;
  }

  public List<Property> getProperties() {
    return properties;
  }

  public List<Feature> getFeatures() {
    return features;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public void setPassword(String password) {
    if (StringUtils.isNotBlank(password)) {
      this.password = password;
      passwordChanged = true;
    }
  }

  public void setUsername(String username) {
    this.username = username;
    usernameChanged = !Objects.equals(originalUsername, username);
  }
}
