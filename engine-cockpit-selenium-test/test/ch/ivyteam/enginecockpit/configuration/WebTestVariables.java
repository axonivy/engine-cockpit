package ch.ivyteam.enginecockpit.configuration;

import static ch.ivyteam.enginecockpit.util.EngineCockpitUtil.login;
import static com.codeborne.selenide.CollectionCondition.itemWithText;
import static com.codeborne.selenide.CollectionCondition.noneMatch;
import static com.codeborne.selenide.CollectionCondition.size;
import static com.codeborne.selenide.CollectionCondition.textsInAnyOrder;
import static com.codeborne.selenide.Condition.cssClass;
import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.exactValue;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import com.axonivy.ivy.webtest.IvyWebTest;

import ch.ivyteam.enginecockpit.configuration.WebTestConfiguration.ConfigAssert;
import ch.ivyteam.enginecockpit.util.Navigation;
import ch.ivyteam.enginecockpit.util.Tab;
import ch.ivyteam.enginecockpit.util.Table;

@IvyWebTest
public class WebTestVariables {

  @BeforeEach
  void beforeEach() {
    login();
    Navigation.toVariables();
    Tab.APP.switchToDefault();
  }

  @Test
  void testInitialVariables() {
    var table = variableTable();
    table.firstColumnShouldBe(textsInAnyOrder("boolean", "daytime", "enum", "globVar", "number", "password",
        "PORTAL_DASHBOARD", "variable"));
    assertVariable("globVar", "data", true);
    assertVariable("variable", "hello", true);
  }

  @Test
  void searchDoesNotMatchPasswordValues() {
    var table = variableTable();
    table.firstColumnShouldBe(itemWithText("password"));
    for (var search : new String[] { "nimda-123", "imda-123" }) {
      table.search(search);
      table.firstColumnShouldBe(noneMatch("Password value must not be searchable", e -> "password".equals(e.getText())));
    }
    table.search("password");
    table.firstColumnShouldBe(itemWithText("password"));
    table.search("hello");
    table.firstColumnShouldBe(itemWithText("variable"));
  }

  @Test
  void editVariable() {
    String variable = "variable";
    assertVariable(variable, "hello", true);
    editVariable(variable, "");
    assertVariable(variable, "", false);

    assertVariable(variable, "", false);
    resetVariable(variable);
    assertVariable(variable, "hello", true);
  }

  @Test
  void testEditConfig_booleanFormat() {
    String config = "boolean";
    variableTable().clickButtonForEntry(config, "editConfigBtn");
    assertThatConfigEditModalIsVisible(config, "true", "test boolean");
  }

  @Test
  void testEditConfig_daytimeFormat() {
    String config = "daytime";
    variableTable().clickButtonForEntry(config, "editConfigBtn");
    assertThatConfigEditModalIsVisible(config, "10:30", "test daytime");
  }

  @Test
  void testEditConfig_enumerationFormat() {
    String config = "enum";
    variableTable().clickButtonForEntry(config, "editConfigBtn");
    assertThatConfigEditModalIsVisible(config, "hi", "test enum");
  }

  @Test
  void testEditConfig_numberFormat() {
    String config = "number";
    variableTable().clickButtonForEntry(config, "editConfigBtn");
    assertThatConfigEditModalIsVisible(config, "123", "test number");
  }

  @Test
  void testEditConfig_passwordFormat() {
    String config = "password";
    assertVariable(config, "******", true);
    variableTable().clickButtonForEntry(config, "editConfigBtn");
    assertThatConfigEditModalIsVisible(config, "", "test password");
  }

  @Test
  void testEditConfig_fileFormat() {
    String config = "PORTAL_DASHBOARD";
    variableTable().clickButtonForEntry(config, "editConfigBtn");
    var editForm = $(By.id(activeTabPanel() + "config:editConfigurationForm"));
    editForm.$(".CodeMirror").shouldBe(visible);
    String onelineJson = "{ \"name\": \"this is a json file\" }";
    String editJson = "{\n"
        + "  \"name\": \"this is a json file\"\n"
        + "}";
    assertConfig()
        .assertKey(config)
        .assertDesc("Default Dashboard")
        .assertValue(editJson)
        .assertDefault(onelineJson);
  }

  @Test
  void testEditConfig_stringFormat() {
    String config = "variable";
    variableTable().clickButtonForEntry(config, "editConfigBtn");
    assertThatConfigEditModalIsVisible(config, "hello", "test variable");
  }

  private void resetVariable(String name) {
    Table table = variableTable();
    table.clickButtonForEntry(name, "tasksButton");
    table.buttonMenuForEntryShouldBeVisible(name, "activityMenu");
    table.clickButtonForEntry(name, "resetConfigBtn");

    $(By.id(activeTabPanel() + "config:resetConfigConfirmForm:resetConfigConfirmYesBtn")).click();
    $("#msgs_container").shouldHave(text(name), text("reset"));
  }

  private void editVariable(String name, String value) {
    editVariable(name, value, null);
  }

  private void editVariable(String name, String value, String oldValue) {
    variableTable().clickButtonForEntry(name, "editConfigBtn");
    $(By.id(activeTabPanel() + "config:editConfigurationModal")).shouldBe(visible);
    assertEditVariableDialog(name, oldValue);
    $(By.id(activeTabPanel() + "config:editConfigurationForm:editConfigurationValue")).clear();
    $(By.id(activeTabPanel() + "config:editConfigurationForm:editConfigurationValue")).sendKeys(value);
    $(By.id(activeTabPanel() + "config:editConfigurationForm:saveEditConfiguration")).click();
    $("#msgs_container").shouldHave(text(name), text("saved"));
  }

  private void assertEditVariableDialog(String name, String oldValue) {
    if (oldValue == null) {
      return;
    }
    $(By.id(activeTabPanel() + "config:editConfigurationForm:editConfigurationKey"))
        .shouldBe(exactText(name));
    $(By.id(activeTabPanel() + "config:editConfigurationForm:editConfigurationValue"))
        .shouldBe(exactValue(oldValue));
  }

  private void assertVariable(String name, String value, boolean isDefault) {
    var table = variableTable();
    table.valueForEntryShould(name, 2, exactText(value));
    if (isDefault) {
      table.row(name).shouldHave(cssClass("default-value"));
    } else {
      table.row(name).shouldNotHave(cssClass("default-value"));
    }
    table.buttonForEntryShouldBeDisabled(name, "tasksButton", isDefault);
  }

  private void assertThatConfigEditModalIsVisible(String config, String value, String desc) {
    assertConfig()
        .assertKey(config)
        .assertDesc(desc)
        .assertValue(value)
        .assertDefault(value);
  }

  private ConfigAssert assertConfig() {
    return new ConfigAssert(activeTabPanel() + "config");
  }

  private Table variableTable() {
    return new Table(By.id(activeTabPanel() + "config:form:configTable"), "span");
  }

  private String activeTabPanel() {
    return "apps:applicationTabView:" + Tab.APP.getSelectedTabIndex() + ":";
  }
}
