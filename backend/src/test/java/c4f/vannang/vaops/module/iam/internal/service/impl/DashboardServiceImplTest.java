package c4f.vannang.vaops.module.iam.internal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.dto.DashboardSummaryResult;
import c4f.vannang.vaops.module.iam.internal.dto.DashboardSummaryResult.RoleDistribution;
import c4f.vannang.vaops.module.iam.internal.repository.PermissionQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;

@ExtendWith(MockitoExtension.class)
class DashboardServiceImplTest {

  private static final PageRequest RECENT = PageRequest.of(0, 5);

  @Mock
  private UserQueryRepository userQueryRepository;
  @Mock
  private RoleQueryRepository roleQueryRepository;
  @Mock
  private PermissionQueryRepository permissionQueryRepository;

  private DashboardServiceImpl service;

  private UUID userRoleId;
  private UUID adminRoleId;
  private UUID operationsRoleId;
  private Role userRole;
  private Role adminRole;
  private Role operationsRole;
  private User adminUser;
  private User regularUser;
  private UUID adminUserId;
  private UUID regularUserId;

  @BeforeEach
  void setUp() {
    service = new DashboardServiceImpl(userQueryRepository, roleQueryRepository,
        permissionQueryRepository);
    userRoleId = UUID.randomUUID();
    adminRoleId = UUID.randomUUID();
    operationsRoleId = UUID.randomUUID();
    userRole = Role.create(new RoleCode("USER"), "Standard User with basic privileges");
    userRole.setId(userRoleId);
    adminRole = Role.create(new RoleCode("ADMIN"), "System Administrator with management access");
    adminRole.setId(adminRoleId);
    operationsRole = Role.create(new RoleCode("OPERATIONS"), null);
    operationsRole.setId(operationsRoleId);

    adminUserId = UUID.randomUUID();
    regularUserId = UUID.randomUUID();
    adminUser = User.register(new AccountName("admin"), new PasswordHash("encoded"), null, null);
    adminUser.setId(adminUserId);
    adminUser.recordSuccessfulLogin();
    regularUser = User.register(new AccountName("user"), new PasswordHash("encoded"), null, null);
    regularUser.setId(regularUserId);
    regularUser.recordSuccessfulLogin();
  }

  @Test
  @DisplayName("getSummary aggregates counts, role distribution (active users) and recent lists")
  void getSummary_shouldAggregateDashboardData() {
    when(userQueryRepository.countNotDeleted()).thenReturn(20L);
    when(userQueryRepository.countActiveNotDeleted()).thenReturn(18L);
    when(roleQueryRepository.countNotDeleted()).thenReturn(3L);
    when(permissionQueryRepository.countNotDeleted()).thenReturn(27L);
    when(roleQueryRepository.findAllNotDeleted())
        .thenReturn(List.of(userRole, adminRole, operationsRole));
    when(roleQueryRepository.countActiveUsersByRoleId()).thenReturn(List.<Object[]>of(
        new Object[] { userRoleId, 11L },
        new Object[] { adminRoleId, 2L }));
    when(userQueryRepository.findRecentUsers(RECENT)).thenReturn(List.of(regularUser, adminUser));
    when(userQueryRepository.findRecentLogins(RECENT)).thenReturn(List.of(adminUser));
    when(roleQueryRepository.findActiveRoleAssignmentsByUserIds(
        List.of(regularUserId, adminUserId)))
        .thenReturn(List.<Object[]>of(
            new Object[] { regularUserId, userRole },
            new Object[] { adminUserId, adminRole }));

    DashboardSummaryResult result = service.getSummary();

    assertThat(result.totalUsers()).isEqualTo(20L);
    assertThat(result.activeUsers()).isEqualTo(18L);
    assertThat(result.inactiveUsers()).isEqualTo(2L);
    assertThat(result.roleCount()).isEqualTo(3L);
    assertThat(result.permissionCount()).isEqualTo(27L);

    assertThat(result.roleDistribution()).hasSize(3);
    RoleDistribution first = result.roleDistribution().get(0);
    assertThat(first.roleCode()).isEqualTo("USER");
    assertThat(first.userCount()).isEqualTo(11L);
    assertThat(first.percentage()).isEqualTo(61.1);
    assertThat(first.roleName()).isEqualTo("Standard User with basic privileges");

    RoleDistribution second = result.roleDistribution().get(1);
    assertThat(second.roleCode()).isEqualTo("ADMIN");
    assertThat(second.userCount()).isEqualTo(2L);
    assertThat(second.percentage()).isEqualTo(11.1);

    RoleDistribution third = result.roleDistribution().get(2);
    assertThat(third.roleCode()).isEqualTo("OPERATIONS");
    assertThat(third.roleName()).isEqualTo("OPERATIONS");
    assertThat(third.userCount()).isZero();
    assertThat(third.percentage()).isEqualTo(0.0);

    assertThat(result.recentUsers()).hasSize(2);
    assertThat(result.recentUsers().get(0).user().getId()).isEqualTo(regularUserId);
    assertThat(result.recentUsers().get(0).roles()).containsExactly(userRole);
    assertThat(result.recentUsers().get(1).roles()).containsExactly(adminRole);

    assertThat(result.recentLogins()).hasSize(1);
    assertThat(result.recentLogins().get(0).user().getAccountName().value()).isEqualTo("admin");
  }

  @Test
  @DisplayName("getSummary avoids division by zero and handles empty data")
  void getSummary_shouldHandleEmptyData() {
    when(userQueryRepository.countNotDeleted()).thenReturn(0L);
    when(userQueryRepository.countActiveNotDeleted()).thenReturn(0L);
    when(roleQueryRepository.countNotDeleted()).thenReturn(1L);
    when(permissionQueryRepository.countNotDeleted()).thenReturn(0L);
    when(roleQueryRepository.findAllNotDeleted()).thenReturn(List.of(userRole));
    when(roleQueryRepository.countActiveUsersByRoleId()).thenReturn(List.of());
    when(userQueryRepository.findRecentUsers(RECENT)).thenReturn(List.of());
    when(userQueryRepository.findRecentLogins(RECENT)).thenReturn(List.of());

    DashboardSummaryResult result = service.getSummary();

    assertThat(result.totalUsers()).isZero();
    assertThat(result.inactiveUsers()).isZero();
    assertThat(result.roleDistribution().get(0).percentage()).isEqualTo(0.0);
    assertThat(result.recentUsers()).isEmpty();
    assertThat(result.recentLogins()).isEmpty();
  }
}
