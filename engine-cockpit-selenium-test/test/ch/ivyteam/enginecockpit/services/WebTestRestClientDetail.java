package ch.ivyteam.enginecockpit.services;

import static ch.ivyteam.enginecockpit.util.EngineCockpitUtil.assertCurrentUrlContains;
import static ch.ivyteam.enginecockpit.util.EngineCockpitUtil.login;
import static com.codeborne.selenide.CollectionCondition.size;
import static com.codeborne.selenide.CollectionCondition.textsInAnyOrder;
import static com.codeborne.selenide.Condition.attribute;
import static com.codeborne.selenide.Condition.attributeMatching;
import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.exactValue;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.value;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import com.axonivy.ivy.webtest.IvyWebTest;
import com.codeborne.selenide.Selenide;

import ch.ivyteam.enginecockpit.util.FeatureEditor;
import ch.ivyteam.enginecockpit.util.Navigation;
import ch.ivyteam.enginecockpit.util.PropertyEditor;
import ch.ivyteam.enginecockpit.util.Tab;
import ch.ivyteam.enginecockpit.util.Table;

@IvyWebTest
class WebTestRestClientDetail {
  private static final String RESTCLIENT_NAME = "test-rest";

  @BeforeEach
  void beforeEach() {
    login();
    Navigation.toRestClients();
    Tab.APP.switchToDefault();
    Navigation.toRestClientDetail(RESTCLIENT_NAME);
  }

  @Test
  void detailOpen() {
    assertCurrentUrlContains("restclientdetail.xhtml?app=" + Tab.DEFAULT_APP + "&key=" + RESTCLIENT_NAME);
    $$(".card").shouldHave(size(3));
    $("#restClientConfiguration\\:restClientConfigurationForm\\:name").shouldBe(exactText(RESTCLIENT_NAME));

    $(".layout-topbar-actions .help-dialog").shouldBe(visible).click();
    $(By.id("helpRestClientDialog:helpServicesModal")).shouldBe(visible);
    $(By.id("helpRestClientDialog:helpServicesForm:codeBlock")).shouldBe(value(RESTCLIENT_NAME), value("sensitive: \"${encrypt:*****}\""));
  }

  @Test
  void restTestConnection() {
    setUrl("http://localhost");
    setUserName("");
    testAndAssertConnection("Error", "Invalid Url");

    setUrl("http://test-webservices.ivyteam.io:8080/testnotfound");
    testAndAssertConnection("Error", "Status 404 Not Found");

    setUrl("http://test-webservices.ivyteam.io:8080/test-rest-service/webapi/status/400");
    testAndAssertConnection("Warning", "Status 400 Bad Request");

    setUrl("http://test-webservices.ivyteam.io:91/");
    testAndAssertConnection("Warning", "Status 401 Unauthorized");

    setUserName("admin");
    setPassword("nimda");
    testAndAssertConnection("Success", "Status 200 OK");

    setUrl("http://{host}:{port}/");
    testAndAssertConnection("Success", "Status 200 OK");

    resetConfiguration();
  }

  @Test
  void restTestSecondRestConnection() {
    Navigation.toRestClientDetail("second-rest");
    $(By.id("restClientProperties:restClientAdditionalConfigForm:restClientFeaturesTable")).shouldHave(text("MyFakeOAuthFeature"));
    testAndAssertConnection("Error", "Invalid Url");
    Navigation.toRestClientDetail(RESTCLIENT_NAME);
  }

  private void testAndAssertConnection(String title, String msg) {
    $(By.id("restClientConfiguration:connResult:connectionTestModel")).shouldNotBe(visible);
    $("#restClientConfiguration\\:restClientConfigurationForm\\:testRestBtn").shouldBe(visible).click();
    $(By.id("restClientConfiguration:connResult:connectionTestModel")).shouldBe(visible);
    $(By.id("restClientConfiguration:connResult:connTestForm:testConnectionBtn")).click();
    $(By.id("restClientConfiguration:connResult:connTestForm:resultConnect")).shouldBe(text(title));
    $(By.id("restClientConfiguration:connResult:connTestForm:resultConnect")).shouldBe(text(msg));
    $(By.id("restClientConfiguration:connResult:connTestForm:closeConTesterDialog")).click();
    $(By.id("restClientConfiguration:connResult:connectionTestModel")).shouldNotBe(visible);
  }

  @Test
  void saveAndResetChanges() {
    setConfiguration("url", "testUser");
    Selenide.refresh();
    checkConfiguration("url", "testUser");
    resetConfiguration();
    Selenide.refresh();
    checkConfiguration("http://test-webservices.ivyteam.io:8090/api/v3", "admin");
  }

  @Test
  void properties() {
    var table = new Table(By.id("restClientProperties:restClientAdditionalConfigForm:restClientPropertiesTable"));
    table.row("PATH.host").shouldHave(text("test-webservices.ivyteam.io"));
    table.row("password").shouldHave(text("*****"));
    table.row("JSON.Deserialization.FAIL_ON_UNKNOWN_PROPERTIES").shouldHave(text("false"));
    table.row("sensitive").shouldHave(text("*****"));
    table.row("PATH.port").shouldHave(text("91"));
    table.row("username").shouldHave(text("admin"));
  }

  @Test
  void addProperty() {
    var editor = new PropertyEditor("restClientProperties:restClientAdditionalConfigForm:restClientPropertiesTable");
    editor.addProperty("testProperty", "testValue");
    editor.deleteProperty("testProperty");
  }

  @Test
  void editProperty() {
    var editor = new PropertyEditor("restClientProperties:restClientAdditionalConfigForm:restClientPropertiesTable");
    editor.editProperty("username", "editValue");
    editor.editProperty("username", "admin");
  }

  @Test
  void dynamicVariableProperty() {
    Navigation.toRestClientDetail("second-rest");
    var propertyTable = new Table(By.id("restClientProperties:restClientAdditionalConfigForm:restClientPropertiesTable"));
    var appKeyRow = propertyTable.row("appKey");
    appKeyRow.shouldHave(text("${ivy.var.password}"));
    appKeyRow.$(".restclient-property-value").shouldHave(attribute("title", "*****"));

    var appKeyRowNumber = propertyTable.getRowNumber("appKey");
    propertyTable.clickButtonForEntry("appKey", "editPropertyEditor:editPropertyBtn");
    var propertyModalId = "restClientProperties:restClientAdditionalConfigForm:restClientPropertiesTable:"
        + appKeyRowNumber + ":editPropertyEditor:propertyModal";
    var propertyModal = $(By.id(propertyModalId)).shouldBe(visible);
    propertyModal.shouldHave(text("${ivy.var.password}"));
    propertyModal.shouldHave(text("(*****)"));
    propertyModal.shouldNotHave(text("(test)"));
    var editVariableLink = propertyModal.$("a[href*='variables.xhtml']").shouldBe(visible);
    editVariableLink.shouldHave(attributeMatching("href", ".*variables\\.xhtml.*variable=password.*"));
    editVariableLink.click();

    assertCurrentUrlContains("variables.xhtml");
    Tab.APP.switchToDefault();
    var appTab = "apps:applicationTabView:" + Tab.APP.getSelectedTabIndex() + ":";
    var variableTable = new Table(By.id(appTab + "config:form:configTable"), "span");
    variableTable.firstColumnShouldBe(textsInAnyOrder("password"));
    variableTable.clickButtonForEntry("password", "editConfigBtn");
    $(By.id(appTab + "config:editConfigurationModal")).shouldBe(visible);
    $(By.id(appTab + "config:editConfigurationForm:editConfigurationKey")).shouldBe(exactText("password"));
  }

  @Test
  void addFeature() {
    var editor = new FeatureEditor("restClientProperties:restClientAdditionalConfigForm:restClientFeaturesTable");
    editor.addFeature("TestFeature");
    editor.deleteFeature("TestFeature");
  }

  @Test
  void editFeature() {
    var editor = new FeatureEditor("restClientProperties:restClientAdditionalConfigForm:restClientFeaturesTable");
    editor.addFeature("TestFeature");
    editor.editFeatureSave("TestFeature", "EditFeature");
    editor.deleteFeature("EditFeature");
  }

  @Test
  void addExistingFeature() {
    var editor = new FeatureEditor("restClientProperties:restClientAdditionalConfigForm:restClientFeaturesTable");
    editor.addFeature("TestFeature");
    editor.addFeature("TestFeature");
    $(By.id("restClientProperties:restClientAdditionalConfigForm:msg_container")).shouldHave(text("TestFeature couldn't be created"));
    editor.deleteFeature("TestFeature");
  }

  @Test
  void editFeatureCancel() {
    var editor = new FeatureEditor("restClientProperties:restClientAdditionalConfigForm:restClientFeaturesTable");
    editor.addFeature("TestFeature");
    editor.editFeatureCancel("TestFeature");
    editor.deleteFeature("TestFeature");
  }

  private void setConfiguration(String url, String username) {
    setUrl(url);
    setUserName(username);
    $("#restClientConfiguration\\:restClientConfigurationForm\\:saveRestConfig").click();
    $("#restClientConfiguration\\:restClientConfigurationForm\\:restConfigMsg_container").shouldBe(text("Rest configuration saved"));
  }

  private void setUrl(String url) {
    $("#restClientConfiguration\\:restClientConfigurationForm\\:url").shouldBe(visible).clear();
    $("#restClientConfiguration\\:restClientConfigurationForm\\:url").sendKeys(url);
  }

  private void setUserName(String username) {
    $("#restClientConfiguration\\:restClientConfigurationForm\\:username").clear();
    $("#restClientConfiguration\\:restClientConfigurationForm\\:username").sendKeys(username);
  }

  private void setPassword(String password) {
    $("#restClientConfiguration\\:restClientConfigurationForm\\:password").shouldBe(visible).sendKeys(password);
  }

  private void checkConfiguration(String url, String username) {
    $("#restClientConfiguration\\:restClientConfigurationForm\\:url").shouldBe(exactValue(url));
    $("#restClientConfiguration\\:restClientConfigurationForm\\:username").shouldBe(exactValue(username));
  }

  private void resetConfiguration() {
    $("#restClientConfiguration\\:restClientConfigurationForm\\:resetConfig").click();
    $("#restClientConfiguration\\:restClientConfigurationForm\\:resetRestConfirmDialog").shouldBe(visible);
    $("#restClientConfiguration\\:restClientConfigurationForm\\:resetRestConfirmYesBtn").click();
    $("#restClientConfiguration\\:restClientConfigurationForm\\:restConfigMsg_container").shouldBe(text("Rest configuration reset"));
  }
}
