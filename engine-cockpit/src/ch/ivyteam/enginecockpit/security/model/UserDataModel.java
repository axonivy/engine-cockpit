package ch.ivyteam.enginecockpit.security.model;

import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.apache.commons.lang3.StringUtils;
import org.primefaces.model.FilterMeta;
import org.primefaces.model.LazyDataModel;
import org.primefaces.model.SortMeta;
import org.primefaces.model.SortOrder;

import ch.ivyteam.enginecockpit.commons.TableFilter;
import ch.ivyteam.ivy.environment.Ivy;
import ch.ivyteam.ivy.jsf.primefaces.sort.SortMetaConverter;
import ch.ivyteam.ivy.persistence.PersistencyException;
import ch.ivyteam.ivy.security.IRole;
import ch.ivyteam.ivy.security.query.UserQuery;
import jakarta.faces.model.SelectItem;

public class UserDataModel extends LazyDataModel<User> implements TableFilter {

  private static final long serialVersionUID = 1L;

  private static final String MANUAL_FILTER = "manual";
  private static final String DISABLED_FILTER = "disabled";
  private static final int MAXIMUM_ROLE_COUNT = 10_000;

  private SecuritySystem securitySystem;
  private IRole filterRole;
  private String filter;
  private boolean showDisabledUsers;
  private boolean showManualUsers;
  private List<SelectItem> contentFilters;
  private List<String> selectedContentFilters;
  private boolean roleHierarchyTooLarge;
  private Boolean userQueriesShouldBeSkipped;
  private boolean userListLoadFailed;
  private boolean inheritedUserCountFailed;
  private boolean roleHierarchyCheckFailed;

  public UserDataModel(SecuritySystem securitySystem) {
    this.securitySystem = securitySystem;
  }

  public void setSecuritySystem(SecuritySystem securitySystem) {
    this.securitySystem = securitySystem;
  }

  public void setFilterRole(IRole filterRole) {
    this.filterRole = filterRole;
    userQueriesShouldBeSkipped = null;
    roleHierarchyTooLarge = false;
    userListLoadFailed = false;
    inheritedUserCountFailed = false;
    roleHierarchyCheckFailed = false;
  }

  public void setFilter(String filter) {
    this.filter = filter;
  }

  public String getFilter() {
    return filter;
  }

  public boolean isNotAllLoaded() {
    return roleHierarchyTooLarge || userListLoadFailed || inheritedUserCountFailed || roleHierarchyCheckFailed;
  }

  public void markInheritedUserCountFailed() {
    inheritedUserCountFailed = true;
  }

  public void markRoleHierarchyCheckFailed() {
    roleHierarchyCheckFailed = true;
  }

  public void markRoleHierarchyCheckSucceeded() {
    roleHierarchyCheckFailed = false;
  }

  public void invalidateRoleHierarchyStatus() {
    userQueriesShouldBeSkipped = null;
    roleHierarchyTooLarge = false;
    roleHierarchyCheckFailed = false;
  }

  public boolean shouldSkipUserQueries() {
    if (userQueriesShouldBeSkipped != null) {
      return userQueriesShouldBeSkipped;
    }
    try {
      roleHierarchyTooLarge = hasTooManyRoles(filterRole);
      markRoleHierarchyCheckSucceeded();
      userQueriesShouldBeSkipped = roleHierarchyTooLarge;
    } catch (RuntimeException ex) {
      markRoleHierarchyCheckFailed();
      userQueriesShouldBeSkipped = true;
      throw ex;
    }
    return userQueriesShouldBeSkipped;
  }

  public void loadContentFilters(boolean isIvySecSystem) {
    contentFilters = new ArrayList<>();
    contentFilters.add(new SelectItem(DISABLED_FILTER, Ivy.cm().co("/usersTable/ShowDisabledUsers")));
    if (!isIvySecSystem) {
      contentFilters.add(new SelectItem(MANUAL_FILTER, Ivy.cm().co("/usersTable/ShowManualUsers")));
    }
  }

  @Override
  public List<SelectItem> getContentFilters() {
    return contentFilters;
  }

  @Override
  public List<String> getSelectedContentFilters() {
    return selectedContentFilters;
  }

  @Override
  public void setSelectedContentFilters(List<String> selectedContentFilters) {
    this.selectedContentFilters = selectedContentFilters;
    showDisabledUsers = selectedContentFilters.contains(DISABLED_FILTER);
    showManualUsers = selectedContentFilters.contains(MANUAL_FILTER);
  }

  @Override
  public void resetSelectedContentFilters() {
    setSelectedContentFilters(Collections.emptyList());
  }

  @Override
  public String getContentFilterText() {
    String filterText;
    if (showManualUsers && showDisabledUsers) {
      filterText = Ivy.cm().co("/usersTable/ManualDisabledUsersFilter");
    } else if (showManualUsers) {
      filterText = Ivy.cm().co("/usersTable/ManualUsersFilter");
    } else if (showDisabledUsers) {
      filterText = Ivy.cm().co("/usersTable/DisabledUsersFilter");
    } else {
      filterText = Ivy.cm().co("/usersTable/EnabledUsersFilter");
    }
    return filterText;
  }

  @Override
  public List<User> load(int first, int pageSize, Map<String, SortMeta> sortBy, Map<String, FilterMeta> filterBy) {
    List<User> users;
    try {
      if (shouldSkipUserQueries()) {
        userListLoadFailed = false;
        setRowCount(0);
        return List.of();
      }
      var userQuery = userQuery();
      filterRole(userQuery);
      applyFilter(userQuery);
      applyOrdering(userQuery, sortBy);

      users = userQuery
          .executor()
          .results(first, pageSize).stream()
          .map(User::new)
          .collect(Collectors.toList());
      setRowCount((int) userQuery.executor().count());
      userListLoadFailed = false;
    } catch (RuntimeException ex) {
      if (!isPersistencyException(ex)) {
        throw ex;
      }
      userListLoadFailed = true;
      setRowCount(0);
      return List.of();
    }

    checkIfUserIsLoggedIn(securitySystem, users);
    return users;
  }

  private static boolean isPersistencyException(RuntimeException exception) {
    for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
      if (cause instanceof SQLException || cause instanceof PersistencyException) {
        return true;
      }
    }
    return false;
  }

  private static boolean hasTooManyRoles(IRole role) {
    if (role == null || role.getParent() == null) {
      return false;
    }
    Set<IRole> discovered = new HashSet<>();
    Deque<IRole> rolesToTraverse = new ArrayDeque<>();
    discovered.add(role);
    rolesToTraverse.addLast(role);
    while (!rolesToTraverse.isEmpty()) {
      var nextRole = rolesToTraverse.removeFirst();
      if (addRoles(nextRole.getChildRoles(), discovered, rolesToTraverse)
          || addRoles(nextRole.getRoleMembers(), discovered, rolesToTraverse)) {
        return true;
      }
    }
    return false;
  }

  private static boolean addRoles(List<IRole> roles, Set<IRole> discovered, Deque<IRole> rolesToTraverse) {
    for (var role : roles) {
      if (discovered.add(role)) {
        if (discovered.size() > MAXIMUM_ROLE_COUNT) {
          return true;
        }
        rolesToTraverse.addLast(role);
      }
    }
    return false;
  }

  private void filterRole(UserQuery userQuery) {
    if (filterRole != null) {
      userQuery.where().hasRole(filterRole);
    }
  }

  private void applyFilter(UserQuery query) {
    if (StringUtils.isNotEmpty(filter)) {
      var dbFilter = "%" + filter + "%";
      query.where().and(userQuery().where()
          .name().isLikeIgnoreCase(dbFilter)
          .or()
          .fullName().isLikeIgnoreCase(dbFilter)
          .or()
          .eMailAddress().isLikeIgnoreCase(dbFilter));
    }

    query.where().and(userQuery().where().enabled().is(!showDisabledUsers));

    if (showManualUsers) {
      query.where().and(userQuery().where().external().isFalse());
    }
  }

  private UserQuery userQuery() {
    return securitySystem.getSecurityContext().users().query();
  }

  private static void applyOrdering(UserQuery query, Map<String, SortMeta> sortBy) {
    var sort = new SortMetaConverter(sortBy);
    var sortOrder = sort.toOrder();
    var sortField = sort.toField();

    if (StringUtils.isEmpty(sortField)) {
      return;
    }
    if ("name".equals(sortField)) {
      applySorting(query.orderBy().name(), sortOrder);
    }
    if ("fullName".equals(sortField)) {
      applySorting(query.orderBy().fullName(), sortOrder);
    }
    if ("email".equals(sortField)) {
      applySorting(query.orderBy().eMailAddress(), sortOrder);
    }
    if ("lastLogin".equals(sortField)) {
      applySorting(query.orderBy().lastLoginTimestamp(), sortOrder);
    }
  }

  private static void applySorting(UserQuery.OrderByColumnQuery query, SortOrder sortOrder) {
    if (SortOrder.ASCENDING.equals(sortOrder)) {
      query.ascending();
    }
    if (SortOrder.DESCENDING.equals(sortOrder)) {
      query.descending();
    }
  }

  private static void checkIfUserIsLoggedIn(SecuritySystem securitySystem, List<User> appUsers) {
    for (var session : securitySystem.getSecurityContext().sessions().clusterSnapshot().getSessionInfos()) {
      var sessionUser = session.getSessionUserName();
      appUsers.stream()
          .filter(u -> u.getName().equals(sessionUser))
          .findAny()
          .ifPresent(user -> user.setLoggedIn(true));
    }
  }

  @Override
  public int count(Map<String, FilterMeta> filterBy) {
    return getRowCount();
  }

}
