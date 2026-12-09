package ch.ivyteam.enginecockpit.system;

import java.io.Serializable;
import java.nio.file.Paths;
import java.text.SimpleDateFormat;
import java.util.Calendar;

import ch.ivyteam.di.restricted.DiCore;
import ch.ivyteam.enginecockpit.commons.Message;
import ch.ivyteam.enginecockpit.util.UrlUtil;
import ch.ivyteam.ivy.Advisor;
import ch.ivyteam.ivy.environment.Ivy;
import ch.ivyteam.ivy.security.ISecurityContextRepository;
import ch.ivyteam.ivy.update.manager.IUpdateManager;
import jakarta.enterprise.context.SessionScoped;
import jakarta.inject.Named;

@Named
@SessionScoped
public class AdvisorBean implements Serializable {

  public String getApplicationName() {
    return Advisor.getAdvisor().getApplicationName();
  }

  public String getVersion() {
    return Advisor.getAdvisor().getVersion().toString();
  }

  public boolean isNewUpdateAvailable() {
    return updateManager().isNewerServiceReleaseAvailable();
  }

  public void checkForUpdates() {
    try {
      var updateManager = updateManager();
      updateManager.checkForUpdates();
      if (!isNewUpdateAvailable()) {
        Message.info().summary(Ivy.cm().co("/axonivy/NoNewVersionAvailable")).show();
      }
    } catch (Exception ex) {
      Message.error().summary(Ivy.cm().co("/axonivy/UpdateCheckFailed")).exception(ex).show();
    }
  }

  private IUpdateManager updateManager() {
    return DiCore.getGlobalInjector().getInstance(IUpdateManager.class);
  }

  public String getBuildDate() {
    SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
    return formatter.format(Advisor.getAdvisor().getBuildDate());
  }

  public String getCopyright() {
    return "&copy; 2001 - " + Calendar.getInstance().get(Calendar.YEAR);
  }

  public String getApiBrowserUrl() {
    return systemPath() + "/api-browser";
  }

  /**
   * only used for deployment rest endpoint
   */
  public String getApiBaseUrl() {
    return systemPath() + "/api";
  }

  private String systemPath() {
    return ISecurityContextRepository.instance().getSystem().contextPath();
  }

  public String getEngineGuideBaseUrl() {
    return UrlUtil.getEngineGuideBaseUrl();
  }

  public String getCockpitEngineGuideUrl() {
    return UrlUtil.getCockpitEngineGuideUrl();
  }

  public String getDesignerGuideBaseUrl() {
    return UrlUtil.getDesignerGuideBaseUrl();
  }

  public String getInstallationDirectory() {
    return Paths.get("").toAbsolutePath().toString();
  }
}
