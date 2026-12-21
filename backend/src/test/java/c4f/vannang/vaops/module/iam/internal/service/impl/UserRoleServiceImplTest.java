package c4f.vannang.vaops.module.iam.internal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.UserRole;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.dto.AssignRolesToUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RevokeRoleFromUserCommand;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserRoleWriteRepository;
import c4f.vannang.vaops.shared.exception.BusinessRuleViolationException;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.exception.ValidationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class UserRoleServiceImplTest {

  private static final String DEFAULT_ROLE_CODE = "USER";

  @Mock
  private RoleQueryRepository roleQueryRepository;

  @Mock
  private UserRoleWriteRepository userRoleWriteRepository;

  @Mock
  private AuthProperties authProperties;

  @Mock
  private UserQueryRepository userQueryRepository;

  @Mock
  private SuperAdminGuard superAdminGuard;

  private UserRoleServiceImpl service;

  @BeforeEach
  void setUp() {
    service = new UserRoleServiceImpl(roleQueryRepository, userRoleWriteRepository,
        authProperties, userQueryRepository, superAdminGuard);
  }

  private User existingUser(UUID userId) {
    User user = User.register(new AccountName("u_" + userId.toString().substring(0, 8)),
        new PasswordHash("encoded"), null, null);
    user.setId(userId);
    return user;
  }

  @Test
  @DisplayName("Should assign the configured default role to the user")
  void assignDefaultRoleToUser_ShouldAssignDefaultRole() {
    UUID userId = UUID.randomUUID();
    Role defaultRole = Role.create(new RoleCode(DEFAULT_ROLE_CODE), "Default role");
    defaultRole.setId(UUID.randomUUID());
    when(authProperties.getDefaultRoleCode()).thenReturn(DEFAULT_ROLE_CODE);
    when(roleQueryRepository.findActiveByCode(new RoleCode(DEFAULT_ROLE_CODE)))
        .thenReturn(Optional.of(defaultRole));
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(existingUser(userId)));
    when(roleQueryRepository.findAllActiveByIdIn(List.of(defaultRole.getId())))
        .thenReturn(List.of(defaultRole));

    service.assignDefaultRoleToUser(userId);

    @SuppressWarnings("unchecked")
    ArgumentCaptor<Iterable<UserRole>> captor = ArgumentCaptor.forClass(Iterable.class);
    verify(userRoleWriteRepository).saveAll(captor.capture());

    List<UserRole> saved = new ArrayList<>();
    captor.getValue().forEach(saved::add);
    assertThat(saved).hasSize(1);
    UserRole userRole = saved.get(0);
    assertThat(userRole.getId().getUserId()).isEqualTo(userId);
    assertThat(userRole.getId().getRoleId()).isEqualTo(defaultRole.getId());
    assertThat(userRole.getRole()).isSameAs(defaultRole);
    assertThat(userRole.getAssignedBy()).isNull();
  }

  @Test
  @DisplayName("Should throw ResourceNotFoundException when the default role is missing")
  void assignDefaultRoleToUser_ShouldThrow_WhenDefaultRoleMissing() {
    UUID userId = UUID.randomUUID();
    when(authProperties.getDefaultRoleCode()).thenReturn(DEFAULT_ROLE_CODE);
    when(roleQueryRepository.findActiveByCode(new RoleCode(DEFAULT_ROLE_CODE)))
        .thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.assignDefaultRoleToUser(userId))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessageContaining(DEFAULT_ROLE_CODE);
    verifyNoInteractions(userRoleWriteRepository);
  }

  @Test
  @DisplayName("Should reject a null user id")
  void assignDefaultRoleToUser_ShouldThrow_WhenUserIdIsNull() {
    assertThatThrownBy(() -> service.assignDefaultRoleToUser(null))
        .isInstanceOf(ValidationException.class);
    verify(roleQueryRepository, never()).findActiveByCode(any());
  }

  @Test
  @DisplayName("Should skip roles already assigned to the user (idempotent assign)")
  void assignRolesToUser_ShouldSkipAlreadyAssignedRoles() {
    UUID userId = UUID.randomUUID();
    Role role = Role.create(new RoleCode("ADMIN"), "Administrator");
    role.setId(UUID.randomUUID());
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(existingUser(userId)));
    when(roleQueryRepository.findAllActiveByIdIn(List.of(role.getId()))).thenReturn(List.of(role));
    when(roleQueryRepository.findAllActiveRoleIdsByUserId(userId)).thenReturn(List.of(role.getId()));

    service.assignRolesToUser(new AssignRolesToUserCommand(userId, Set.of(role.getId()), null));

    verifyNoInteractions(userRoleWriteRepository);
  }

  @Test
  @DisplayName("Should throw ResourceNotFoundException when assigning unknown roles")
  void assignRolesToUser_ShouldThrow_WhenRoleNotFound() {
    UUID userId = UUID.randomUUID();
    UUID roleId = UUID.randomUUID();
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(existingUser(userId)));
    when(roleQueryRepository.findAllActiveByIdIn(List.of(roleId))).thenReturn(List.of());

    assertThatThrownBy(() -> service.assignRolesToUser(
        new AssignRolesToUserCommand(userId, Set.of(roleId), null)))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("One or more roles were not found");
    verifyNoInteractions(userRoleWriteRepository);
  }

  @Test
  @DisplayName("Should throw ResourceNotFoundException when assigning roles to unknown user")
  void assignRolesToUser_ShouldThrow_WhenUserNotFound() {
    UUID userId = UUID.randomUUID();
    UUID roleId = UUID.randomUUID();
    when(userQueryRepository.findById(userId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> service.assignRolesToUser(
        new AssignRolesToUserCommand(userId, Set.of(roleId), null)))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("User not found");
    verifyNoInteractions(userRoleWriteRepository);
  }

  @Test
  @DisplayName("Should revoke roles after guard passes")
  void unAssignRolesFromUser_ShouldDeleteAssignments() {
    UUID userId = UUID.randomUUID();
    UUID roleId = UUID.randomUUID();
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(existingUser(userId)));

    service.unAssignRolesFromUser(new RevokeRoleFromUserCommand(userId, Set.of(roleId), null));

    verify(superAdminGuard).assertNotLastSuperAdminAfterRemovingRoles(userId, Set.of(roleId));
    verify(userRoleWriteRepository).deleteByUserIdAndRoleIdIn(userId, Set.of(roleId));
  }

  @Test
  @DisplayName("Should block revoking the last SUPER_ADMIN role")
  void unAssignRolesFromUser_ShouldPropagateGuardViolation() {
    UUID userId = UUID.randomUUID();
    UUID roleId = UUID.randomUUID();
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(existingUser(userId)));
    org.mockito.Mockito.doThrow(new BusinessRuleViolationException("Cannot remove the last SUPER_ADMIN role"))
        .when(superAdminGuard).assertNotLastSuperAdminAfterRemovingRoles(userId, Set.of(roleId));

    assertThatThrownBy(() -> service.unAssignRolesFromUser(
        new RevokeRoleFromUserCommand(userId, Set.of(roleId), null)))
        .isInstanceOf(BusinessRuleViolationException.class)
        .hasMessage("Cannot remove the last SUPER_ADMIN role");
    verify(userRoleWriteRepository, never()).deleteByUserIdAndRoleIdIn(any(), any());
  }
}
