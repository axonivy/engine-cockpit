package ch.ivyteam.enginecockpit.monitor;

import static ch.ivyteam.enginecockpit.util.Conditions.NOT_NEGATIVE_INTEGER_TEXT;
import static ch.ivyteam.enginecockpit.util.Conditions.matchText;
import static ch.ivyteam.enginecockpit.util.EngineCockpitUtil.login;
import static com.codeborne.selenide.Condition.empty;
import static com.codeborne.selenide.Condition.enabled;
import static com.codeborne.selenide.Condition.not;
import static com.codeborne.selenide.Condition.text;
import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$;
import static com.codeborne.selenide.Selenide.Wait;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.openqa.selenium.By;

import com.axonivy.ivy.webtest.IvyWebTest;
import com.codeborne.selenide.CollectionCondition;
import com.codeborne.selenide.Selenide;
import com.codeborne.selenide.junit5.ScreenShooterExtension;

import ch.ivyteam.enginecockpit.util.EngineCockpitUtil;
import ch.ivyteam.enginecockpit.util.Navigation;
import ch.ivyteam.enginecockpit.util.Table;

@IvyWebTest
@ExtendWith(ScreenShooterExtension.class)
class WebTestJobs {

  private static final String DURATION_STR = "[0-9][0-9]* (ms|s|m|h|d)";
  private static final String DATE_TIME_STR = "[0-9]{4}-[0-9]{2}-[0-9]{2} [0-9]{2}:[0-9]{2}";
  private static final String CRON = "(([0-9][0-9]?|\\*|\\?)\\s){5}";
  // n.a. is shown if the job is already due when the page is rendered
  private static final Pattern NEXT_EXECUTION = Pattern.compile("(" + DURATION_STR + "|n\\.a\\.)\\s" + "\\(" + DATE_TIME_STR + "\\)");
  private static final Pattern CONFIGURATION = Pattern.compile("(" + DURATION_STR + "\\s|" + CRON + ")\\(.*\\)");

  private static final By TABLE_ID = By.id("form:jobTable");
  private Table table;

  @BeforeAll
  static void beforeAll() {
    login();
  }

  @BeforeEach
  void beforeEach() {
    Navigation.toJobs();
    table = new Table(TABLE_ID, true);
  }

  @Test
  void view() {
    $("h2").shouldHave(text("Jobs"));
    table.rows().shouldHave(CollectionCondition.sizeGreaterThan(20));
    for (int row = 1; row < table.rows().size(); row++) {
      table.tableEntry(row, 1).shouldBe(not(empty));
      table.tableEntry(row, 3).shouldBe(matchText(CONFIGURATION));
      table.tableEntry(row, 4).shouldBe(matchText(NEXT_EXECUTION));
      table.tableEntry(row, 5).shouldBe(NOT_NEGATIVE_INTEGER_TEXT);
      table.tableEntry(row, 6).shouldBe(NOT_NEGATIVE_INTEGER_TEXT);
    }
  }

  @Test
  void filter() {
    table.rows().shouldHave(CollectionCondition.sizeGreaterThan(20));
    $(By.id("form:jobTable:globalFilter")).sendKeys("Search system task");
    table.rows().shouldHave(CollectionCondition.size(1));

    $(By.id("form:jobTable:globalFilter")).clear();
    $(By.id("form:jobTable:globalFilter")).sendKeys("\n");
    table.rows().shouldHave(CollectionCondition.sizeGreaterThan(20));
    $(By.id("form:jobTable:globalFilter")).sendKeys("Searches for system tasks");
    table.rows().shouldHave(CollectionCondition.size(1));
  }

  @Test
  void refresh() {
    var row = table.row("Invalidate UserData cache");
    var rowContent = row.shouldBe(visible).text();
    Selenide.sleep(1000); // Sleep to make sure next execution differs
    $(By.id("refresh")).click();
    row.shouldBe(visible, not(text(rowContent)));
  }

  @Test
  void schedule() {
    var initialExecutions = Long.parseLong(table.tableEntry(1, 5).text());
    $(By.id("form:jobTable:0:schedule")).click();
    $(By.id("scheduleJob:schedule")).click();

    Wait()
        .withTimeout(Duration.ofSeconds(10))
        .ignoring(AssertionError.class)
        .until(webDriver -> {
          webDriver.navigate().refresh();
          var executions = Long.parseLong(table.tableEntry(1, 5).text());
          assertThat(executions).isGreaterThan(initialExecutions);
          return true;
        });
  }

  @Test
  void liveStats() {
    EngineCockpitUtil.assertLiveStats(List.of("Jobs Executed", "Job Execution Time"));
  }

  @Test
  void openDetails() {
    table.tableEntry(1, 1).shouldBe(visible, enabled).click();
    $("#jobDialog").shouldBe(visible);
    $("#job\\:close").shouldBe(visible, enabled).click();
    $("#jobDialog").shouldNotBe(visible);
  }

  @Test
  void copyLastError() {
    table.tableEntry(1, 1).shouldBe(visible, enabled).click();
    $("#jobDialog").shouldBe(visible);
    var stackTrace = $("#job\\:lastError").text();
    if (!"n.a.".equals(stackTrace)) {
      stackTrace = stackTrace.replace("\n ", "\n\t") + "\n";
    }
    $("#job\\:copyError").shouldBe(visible, enabled).click();
    Selenide.confirm(stackTrace);
  }
}
