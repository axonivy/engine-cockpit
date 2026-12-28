package ch.ivyteam.enginecockpit.monitor;

import static ch.ivyteam.enginecockpit.util.EngineCockpitUtil.login;
import static ch.ivyteam.enginecockpit.util.EngineCockpitUtil.open;
import static ch.ivyteam.enginecockpit.util.EngineCockpitUtil.viewUrl;
import static com.codeborne.selenide.Condition.exactText;
import static com.codeborne.selenide.Condition.exist;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.$$;
import static com.codeborne.selenide.Selenide.webdriver;
import static com.codeborne.selenide.WebDriverConditions.urlContaining;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;

import com.axonivy.ivy.webtest.IvyWebTest;
import com.codeborne.selenide.Selenide;

import ch.ivyteam.enginecockpit.util.Navigation;

@IvyWebTest
class WebTestLogs {

  @BeforeAll
  static void beforeAll() {
    login();
  }

  @BeforeEach
  void beforeEach() {
    Navigation.toLogs();
  }

  @Test
  void view() {
    $(By.id("logView:logPanel")).shouldHave(text("ivy.log"));
    $(".log-tree .ui-state-highlight").shouldHave(text("ivy.log"));
    $(By.id("scrollLog")).shouldBe(visible);
  }

  @Test
  void noPageScrollbar() {
    var overflow = Selenide.<Long>executeJavaScript(
        "return document.documentElement.scrollHeight - document.documentElement.clientHeight;");
    assertThat(overflow).isZero();
  }

  @Test
  void selectFile() {
    selectFile("config.log");
    $(By.id("logView:logPanel")).shouldHave(text("config.log"));
    webdriver().shouldHave(urlContaining("logs.xhtml?fileName=logs%2Fconfig.log"));

    Selenide.refresh();
    $(By.id("logView:logPanel")).shouldHave(text("config.log"));
    $(".log-tree .ui-state-highlight").shouldHave(text("config.log"));
  }

  @Test
  void openByNameWithoutFolder() {
    open(viewUrl("logs.xhtml", Map.of("fileName", "config.log")));
    $(By.id("logView:logPanel")).shouldHave(text("logs/config.log"));
    $(".log-tree .ui-state-highlight").shouldHave(text("config.log"));
  }

  @Test
  void fileNotFound() {
    open(viewUrl("logs.xhtml", Map.of("fileName", "../configuration/ivy.yaml")));
    $(By.id("noLogsMessage")).shouldHave(text("Log file '../configuration/ivy.yaml' not found"));
    $(By.id("logView:logPanel")).shouldNot(exist);

    selectFile("ivy.log");
    $(By.id("logView:logPanel")).shouldHave(text("ivy.log"));
    $(By.id("noLogsMessage")).shouldNot(exist);
  }

  private static void selectFile(String name) {
    $$(".log-tree .log-file-name").findBy(exactText(name)).shouldBe(visible).click();
  }
}
