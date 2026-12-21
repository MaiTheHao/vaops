package c4f.vannang.vaops.module.iam.internal.service.impl;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.shared.exception.BusinessRuleViolationException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class SuperAdminGuardTest {

  @Mock
  private RoleQueryRepository roleQueryRepository;

  @Mock
  private UserQueryRepository userQueryRepository;

  private SuperAdminGuard guard;
  private UUID userId;
  private UUID otherRoleId;
  private Role superAdminRole;
  private User activeSuperAdmin;

  @BeforeEach
  void setUp() {
    guard = new SuperAdminGuard(roleQueryRepository, userQueryRepository);
    userId = UUID.randomUUID();
    otherRoleId = UUID.randomUUID();
    superAdminRole = Role.create(new RoleCode("SUPER_ADMIN"), "Super Administrator");
    superAdminRole.setId(UUID.randomUUID());
    activeSuperAdmin = User.register(
        new AccountName("admin"), new PasswordHash("encoded"), null, null);
    activeSuperAdmin.setId(userId);
  }

  @Test
  @DisplayName("ignores users that do not hold the active SUPER_ADMIN role")
  void assertNotLastSuperAdminUser_ignoresNonSuperAdminTarget() {
    when(roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(false);

    assertThatCode(() -> guard.assertNotLastSuperAdminUser(userId)).doesNotThrowAnyException();
    verify(userQueryRepository, never()).findActiveById(any());
  }

  @Test
  @DisplayName("blocks disabling or deleting the only active SUPER_ADMIN")
  void assertNotLastSuperAdminUser_throwsForLastActiveSuperAdmin() {
    when(roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(true);
    when(userQueryRepository.findActiveById(userId)).thenReturn(Optional.of(activeSuperAdmin));
    when(roleQueryRepository.countActiveUsersByRoleCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(1L);

    assertThatThrownBy(() -> guard.assertNotLastSuperAdminUser(userId))
        .isInstanceOf(BusinessRuleViolationException.class)
        .hasMessage("Cannot delete or disable the last SUPER_ADMIN account");
  }

  @Test
  @DisplayName("allows disabling or deleting when another active SUPER_ADMIN exists")
  void assertNotLastSuperAdminUser_allowsWhenAnotherActiveSuperAdminExists() {
    when(roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(true);
    when(userQueryRepository.findActiveById(userId)).thenReturn(Optional.of(activeSuperAdmin));
    when(roleQueryRepository.countActiveUsersByRoleCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(2L);

    assertThatCode(() -> guard.assertNotLastSuperAdminUser(userId)).doesNotThrowAnyException();
  }

  @Test
  @DisplayName("allows deleting or disabling an inactive SUPER_ADMIN target")
  void assertNotLastSuperAdminUser_allowsInactiveTarget() {
    when(roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(true);
    when(userQueryRepository.findActiveById(userId)).thenReturn(Optional.empty());

    assertThatCode(() -> guard.assertNotLastSuperAdminUser(userId)).doesNotThrowAnyException();
    verify(roleQueryRepository, never()).countActiveUsersByRoleCode(any());
  }

  @Test
  @DisplayName("ignores null, empty and unrelated role removals")
  void assertNotLastSuperAdminAfterRemovingRoles_ignoresIrrelevantRemovals() {
    assertThatCode(() -> guard.assertNotLastSuperAdminAfterRemovingRoles(null, List.of(otherRoleId)))
        .doesNotThrowAnyException();
    assertThatCode(() -> guard.assertNotLastSuperAdminAfterRemovingRoles(userId, null))
        .doesNotThrowAnyException();
    assertThatCode(() -> guard.assertNotLastSuperAdminAfterRemovingRoles(userId, List.of()))
        .doesNotThrowAnyException();

    when(roleQueryRepository.findByCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(Optional.of(superAdminRole));
    assertThatCode(
        () -> guard.assertNotLastSuperAdminAfterRemovingRoles(userId, List.of(otherRoleId)))
        .doesNotThrowAnyException();
    verify(userQueryRepository, never()).findActiveById(any());
  }

  @Test
  @DisplayName("ignores role removal when SUPER_ADMIN role is missing")
  void assertNotLastSuperAdminAfterRemovingRoles_ignoresMissingSuperAdminRole() {
    when(roleQueryRepository.findByCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(Optional.empty());

    assertThatCode(
        () -> guard.assertNotLastSuperAdminAfterRemovingRoles(userId, List.of(otherRoleId)))
        .doesNotThrowAnyException();
    verify(userQueryRepository, never()).findActiveById(any());
  }

  @Test
  @DisplayName("blocks removing SUPER_ADMIN role from the last active SUPER_ADMIN")
  void assertNotLastSuperAdminAfterRemovingRoles_throwsForLastActiveSuperAdmin() {
    when(roleQueryRepository.findByCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(Optional.of(superAdminRole));
    when(roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(true);
    when(userQueryRepository.findActiveById(userId)).thenReturn(Optional.of(activeSuperAdmin));
    when(roleQueryRepository.countActiveUsersByRoleCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(1L);

    assertThatThrownBy(() -> guard.assertNotLastSuperAdminAfterRemovingRoles(
        userId, List.of(superAdminRole.getId())))
        .isInstanceOf(BusinessRuleViolationException.class)
        .hasMessage("Cannot remove the last SUPER_ADMIN role");
  }

  @Test
  @DisplayName("allows removing SUPER_ADMIN role when another active SUPER_ADMIN exists")
  void assertNotLastSuperAdminAfterRemovingRoles_allowsWhenAnotherActiveExists() {
    when(roleQueryRepository.findByCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(Optional.of(superAdminRole));
    when(roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(true);
    when(userQueryRepository.findActiveById(userId)).thenReturn(Optional.of(activeSuperAdmin));
    when(roleQueryRepository.countActiveUsersByRoleCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(2L);

    assertThatCode(() -> guard.assertNotLastSuperAdminAfterRemovingRoles(
        userId, List.of(superAdminRole.getId())))
        .doesNotThrowAnyException();
  }

  @Test
  @DisplayName("allows removing SUPER_ADMIN role from an inactive target")
  void assertNotLastSuperAdminAfterRemovingRoles_allowsInactiveTarget() {
    when(roleQueryRepository.findByCode(SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(Optional.of(superAdminRole));
    when(roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SuperAdminGuard.SUPER_ADMIN))
        .thenReturn(true);
    when(userQueryRepository.findActiveById(userId)).thenReturn(Optional.empty());

    assertThatCode(() -> guard.assertNotLastSuperAdminAfterRemovingRoles(
        userId, List.of(superAdminRole.getId())))
        .doesNotThrowAnyException();
    verify(roleQueryRepository, never()).countActiveUsersByRoleCode(any());
  }
}
