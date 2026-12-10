package ch.ivyteam.enginecockpit.security;

import java.io.IOException;
import java.io.Serializable;
import java.util.List;
import java.util.function.LongSupplier;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import org.apache.commons.lang3.Strings;

import ch.ivyteam.enginecockpit.commons.LazyCount;
import ch.ivyteam.enginecockpit.commons.ResponseHelper;
import ch.ivyteam.enginecockpit.security.directory.DirectoryBrowserBean;
import ch.ivyteam.enginecockpit.security.model.MemberProperty;
import ch.ivyteam.enginecockpit.security.model.Role;
import ch.ivyteam.enginecockpit.security.model.RoleDataModel;
import ch.ivyteam.enginecockpit.security.model.RoleProperty;
import ch.ivyteam.enginecockpit.security.model.SecuritySystem;
import ch.ivyteam.enginecockpit.security.model.User;
import ch.ivyteam.enginecockpit.security.model.UserDataModel;
import ch.ivyteam.enginecockpit.system.ManagerBean;
import ch.ivyteam.ivy.environment.Ivy;
import ch.ivyteam.ivy.security.IRole;
import ch.ivyteam.ivy.security.ISecurityConstants;
import ch.ivyteam.ivy.security.ISecurityContext;
import ch.ivyteam.ivy.security.ISecurityContextRepository;
import ch.ivyteam.ivy.security.identity.core.config.IdpConfig;
import ch.ivyteam.ivy.security.internal.context.SecurityContext;
import ch.ivyteam.ivy.security.query.UserQuery;
import ch.ivyteam.ivy.security.restricted.ISecurityContextInternal;
import ch.ivyteam.ivy.security.role.NewRole;
import ch.ivyteam.ivy.workflow.IWorkflowContext;
import ch.ivyteam.ivy.workflow.TaskState;
import ch.ivyteam.ivy.workflow.query.TaskQuery;
import ch.ivyteam.log.Logger;

@Named
@ViewScoped
public class RoleDetailBean implements Serializable {

  private static final Logger LOGGER = Logger.getLogger(RoleDetailBean.class);

  @Inject
  private ManagerBean managerBean;

  private String securitySystemName;
  private ISecurityContext securityContext;

  private String roleName;
  private String newRoleName;
  private String newChildRoleName;
  private String newParentRoleName;
  private User roleUser;
  private String roleMemberName;
  private Role role;

  private UserDataModel usersOfRole;
  private RoleDataModel roleDataModel;
  private List<Role> membersOfRole;
  private List<Role> filteredMembers;
  private String membersFilter;

  private MemberProperty roleProperties;

  private DirectoryBrowserBean directoryBrowser;
  private final LazyCount userCount = new LazyCount();
  private final LazyCount runningTaskCount = new LazyCount();
  private final LazyCount directTaskCount = new LazyCount();
  private final LazyCount userInheritCount = new LazyCount();
  private Boolean inheritedUserQuerySkipped;

  public String getSecuritySystem() {
    return securitySystemName;
  }

  public void setSecuritySystem(String securitySystemName) {
    this.securitySystemName = securitySystemName;
  }

  public String getName() {
    return roleName;
  }

  public void setName(String roleName) {
    this.roleName = roleName;
  }

  public void onload() {
    securityContext = ISecurityContextRepository.instance().get(securitySystemName);
    if (securityContext == null) {
      ResponseHelper.notFound("Security System '" + securitySystemName + "' not found");
      return;
    }
    var securitySystem = new SecuritySystem(securityContext);
    usersOfRole = new UserDataModel(securitySystem);
    inheritedUserQuerySkipped = null;
    directoryBrowser = new DirectoryBrowserBean();

    var iRole = securityContext.roles().find(roleName);
    if (iRole == null) {
      ResponseHelper.notFound("Role '" + roleName + "' not found");
      return;
    }
    roleProperties = new RoleProperty(iRole);

    this.role = new Role(iRole);
    this.usersOfRole.setSecuritySystem(securitySystem);
    this.usersOfRole.setFilterRole(getIRole());
    this.usersOfRole.setFilter("");
    this.usersOfRole.loadContentFilters(SecuritySystem.isIvySecuritySystem(securityContext));
    this.roleDataModel = new RoleDataModel(securitySystem, false);
    loadMembersOfRole();
    this.newRoleName = this.roleName;
    var parentRole = iRole.getParent();
    if (parentRole != null) {
      this.newParentRoleName = parentRole.getName();
    }
  }

  public String getUsersOfRoleFilter() {
    return usersOfRole.getFilter();
  }

  public void setUsersOfRoleFilter(String filter) {
    this.usersOfRole.setFilter(filter);
  }

  public String getNewChildRoleName() {
    return newChildRoleName;
  }

  public void setNewChildRoleName(String name) {
    this.newChildRoleName = name;
  }

  public String getNewRoleName() {
    return newRoleName;
  }

  public void setNewRoleName(String newRoleName) {
    this.newRoleName = newRoleName;
  }

  public String getNewParentRoleName() {
    return newParentRoleName;
  }

  public void setNewParentRoleName(String newParentRoleName) {
    this.newParentRoleName = newParentRoleName;
  }

  public List<Role> searchParentRoleName(String query) {
    return searchRoles(query, _ -> true);
  }

  public void renameRole() {
    var iRole = getIRole();
    iRole.setName(newRoleName);
    try {
      var url = new Role(iRole).getViewUrl();
      FacesContext.getCurrentInstance().getExternalContext().redirect(url);
    } catch (IOException e) {
      throw new RuntimeException(e);
    }
  }

  public void updateRoleParent() {
    var iRole = getIRole();
    var parentRole = iRole.getSecurityContext().roles().find(newParentRoleName);
    try {
      iRole.move(parentRole);
      role.setParentRoleName(newParentRoleName);
      invalidateInheritedUserQueryState();
    } catch (Exception ex) {
      var msg = new FacesMessage(FacesMessage.SEVERITY_ERROR, "Role Parent not saved", ex.getMessage());
      FacesContext.getCurrentInstance().addMessage("msgs", msg);
      return;
    }
    var msg = new FacesMessage("Role Parent saved");
    FacesContext.getCurrentInstance().addMessage("informationSaveSuccess", msg);
  }

  public Role getRole() {
    return role;
  }

  public void setRole(Role role) {
    this.role = role;
  }

  public boolean canRenameRole() {
    return !isTopLevelRole();
  }

  public boolean canUpdateRoleParent() {
    return !isTopLevelRole();
  }

  public boolean canDeleteRole() {
    return !isTopLevelRole();
  }

  private boolean isTopLevelRole() {
    return getIRole().getParent() == null;
  }

  public void createNewChildRole() throws IOException {
    var existingRole = getIRole().findChildRole(newChildRoleName);
    if (existingRole != null) {
      var u = new Role(securitySystemName, newChildRoleName).getViewUrl();
      FacesContext.getCurrentInstance().getExternalContext().redirect(u);
      return;
    }

    var faces = FacesContext.getCurrentInstance();
    faces.getExternalContext().getFlash().setKeepMessages(true);
    try {
      var newRole = NewRole.create(newChildRoleName)
          .parentRole(getIRole())
          .toNewRole();
      securityContext.roles().create(newRole);
      var msg = new FacesMessage("Role '" + newChildRoleName + "' created successfully", "");
      faces.addMessage("msgs", msg);
      var u = new Role(securitySystemName, newChildRoleName).getViewUrl();
      faces.getExternalContext().redirect(u);
    } catch (Exception ex) {
      var msg = new FacesMessage(FacesMessage.SEVERITY_ERROR, "Role '" + newChildRoleName + "' couldn't be created", ex.getMessage());
      faces.addMessage("msgs", msg);
      newChildRoleName = roleName;
    }
  }

  public void saveRoleInfos() {
    var iRole = getIRole();
    iRole.setDescription(role.getDescription());
    iRole.setDisplayName(role.getDisplayName());
    iRole.setExternalName(role.getExternalName());
    var msg = new FacesMessage(Ivy.cm().co("/roleDetailInformation/RoleInformationChangesSavedMessage"));
    FacesContext.getCurrentInstance().addMessage("informationSaveSuccess", msg);
  }

  public String deleteRole() {
    getIRole().delete();
    return "roles.xhtml?faces-redirect=true";
  }

  public UserDataModel getUsersOfRole() {
    return usersOfRole;
  }

  public void removeUser(String userName) {
    var user = securityContext.users().find(userName);
    user.removeRole(getIRole());
  }

  public void addUser() {
    if (roleUser == null) {
      return;
    }
    securityContext.users()
        .findById(roleUser.getSecurityMemberId())
        .addRole(getIRole());
    roleUser = null;
  }

  public User getRoleUser() {
    return roleUser;
  }

  public void setRoleUser(User roleUser) {
    this.roleUser = roleUser;
  }

  public boolean hasRoleAssigned(User user) {
    var iRole = getIRole();
    if (iRole == null) {
      throw new IllegalStateException("IRole not found: " + roleName);
    }
    return user.getIUser().getRoles().contains(iRole);
  }

  public List<User> searchUser(String query) {
    var hasRole = UserQuery.create().where().hasRoleAssigned(getIRole());
    var dbQuery = "%" + query + "%";
    var searchFilter = UserQuery.create().where()
        .name().isLikeIgnoreCase(dbQuery)
        .or()
        .fullName().isLikeIgnoreCase(dbQuery)
        .or()
        .eMailAddress().isLikeIgnoreCase(dbQuery);

    return securityContext.users().query()
        .where()
        .not(hasRole)
        .and(searchFilter)
        .executor()
        .resultsPaged(10)
        .map(User::new)
        .page(1);
  }

  private IRole getIRole() {
    return getIRole(roleName);
  }

  private IRole getIRole(String name) {
    return securityContext.roles().find(name);
  }

  private void loadMembersOfRole() {
    membersOfRole = getIRole().getRoleMembers().stream()
        .map(Role::new)
        .collect(Collectors.toList());
  }

  public List<Role> getMembersOfRole() {
    return membersOfRole;
  }

  public boolean isRoleMemberOfRole(String name) {
    return name.equals(roleName) || membersOfRole.stream().anyMatch(r -> r.getName().equals(name));
  }

  public List<Role> getFilteredMembers() {
    return filteredMembers;
  }

  public void setFilteredMembers(List<Role> filteredMembers) {
    this.filteredMembers = filteredMembers;
  }

  public String getMembersFitler() {
    return membersFilter;
  }

  public void setMembersFitler(String membersFilter) {
    this.membersFilter = membersFilter;
  }

  public void addMember() {
    if (roleMemberName.isEmpty()) {
      return;
    }
    getIRole().addRoleMember(getIRole(roleMemberName));
    invalidateInheritedUserQueryState();
    roleMemberName = "";
    loadMembersOfRole();
  }

  public void removeMember(String member) {
    getIRole().removeRoleMember(getIRole(member));
    invalidateInheritedUserQueryState();
    loadMembersOfRole();
  }

  public String getRoleMemberName() {
    return roleMemberName;
  }

  public void setRoleMemberName(String roleMemberName) {
    this.roleMemberName = roleMemberName;
  }

  public List<Role> searchMember(String query) {
    return searchRoles(query, r -> !isRoleMemberOfRole(r.getName()));
  }

  public MemberProperty getMemberProperty() {
    return roleProperties;
  }

  public boolean isManaged() {
    return ISecurityConstants.TOP_LEVEL_ROLE_NAME.equals(getName()) || (!SecuritySystem.isIvySecuritySystem(securityContext) && getRole().isManaged());
  }

  public void browseDirectory() {
    var identityProvider = ((ISecurityContextInternal) securityContext).identityProvider();
    var browser = identityProvider.directoryBrowser(getIdpConfig());
    directoryBrowser.browse(browser, role.getExternalName());
  }

  private IdpConfig getIdpConfig() {
    return ((SecurityContext) securityContext).config().identity();
  }

  public DirectoryBrowserBean getDirectoryBrowser() {
    return directoryBrowser;
  }

  public void chooseDirectoryName() {
    role.setExternalName(directoryBrowser.getSelectedNameString());
  }

  public String getUserCount() {
    return getCount(userCount, "direct user count",
        () -> securityContext.users().query().where().hasRoleAssigned(getIRole()).executor().count());
  }

  public String getUserInheritCount() {
    if (shouldSkipInheritedUserQuery()) {
      return "-";
    }
    return getCount(userInheritCount, "inherited user count",
        () -> {
          try {
            return securityContext.users().query().where().hasRole(getIRole()).executor().count();
          } catch (RuntimeException ex) {
            usersOfRole.markInheritedUserCountFailed();
            throw ex;
          }
        });
  }

  private boolean shouldSkipInheritedUserQuery() {
    if (inheritedUserQuerySkipped == null) {
      try {
        var skip = usersOfRole.shouldSkipUserQueries();
        usersOfRole.markRoleHierarchyCheckSucceeded();
        inheritedUserQuerySkipped = skip;
      } catch (RuntimeException ex) {
        usersOfRole.markRoleHierarchyCheckFailed();
        LOGGER.error("Could not inspect role hierarchy for inherited user query for role '" + roleName + "'", ex);
        return true;
      }
    }
    return inheritedUserQuerySkipped;
  }

  private void invalidateInheritedUserQueryState() {
    inheritedUserQuerySkipped = null;
    usersOfRole.invalidateRoleHierarchyStatus();
  }

  public String getRunningTaskCount() {
    return getCount(runningTaskCount, "running task count", () -> {
      var taskQueryExecutor = IWorkflowContext.of(securityContext).getTaskQueryExecutor();
      return TaskQuery.create(taskQueryExecutor).where().state().isEqual(TaskState.CREATED)
          .or().state().isEqual(TaskState.RESUMED)
          .or().state().isEqual(TaskState.PARKED)
          .andOverall().responsibleId().isEqual(getIRole().getSecurityMemberId()).executor().count();
    });
  }

  public String getDirectTaskCount() {
    return getCount(directTaskCount, "direct open task count", () -> {
      var taskQueryExecutor = IWorkflowContext.of(securityContext).getTaskQueryExecutor();
      return TaskQuery.create(taskQueryExecutor).where().state().isEqual(TaskState.CREATED)
          .or().state().isEqual(TaskState.SUSPENDED)
          .or().state().isEqual(TaskState.RESUMED)
          .or().state().isEqual(TaskState.PARKED)
          .andOverall().responsibleId().isEqual(getIRole().getSecurityMemberId()).executor().count();
    });
  }

  private String getCount(LazyCount count, String description, LongSupplier query) {
    var value = count.getCount(description + " for role '" + roleName + "'", query);
    return value == null ? "-" : managerBean.formatNumber(value);
  }

  public boolean isDirectoryBrowserDisabled() {
    var identityProvider = ((ISecurityContextInternal) securityContext).identityProvider();
    return isRootRole() || identityProvider.directoryBrowser(getIdpConfig()) == null;
  }

  private boolean isRootRole() {
    return getIRole().getParent() == null;
  }

  public List<String> getRoles() {
    return securityContext.roles().all().stream()
        .map(IRole::getName)
        .filter(name -> !roleName.equals(name))
        .collect(Collectors.toList());
  }

  private List<Role> searchRoles(String query, Predicate<Role> filter) {
    var directMatch = roleDataModel.getList().stream()
        .filter(m -> Strings.CI.equals(m.getName(), query))
        .filter(filter)
        .findAny();
    var result = roleDataModel.getList().stream()
        .filter(m -> Strings.CI.contains(m.getName(), query))
        .filter(filter)
        .limit(10).collect(Collectors.toList());
    if (directMatch.isPresent() && !result.contains(directMatch.get())) {
      result.addFirst(directMatch.get());
    }
    return result;
  }
}
