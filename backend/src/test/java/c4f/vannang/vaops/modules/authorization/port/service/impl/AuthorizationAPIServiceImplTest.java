package c4f.vannang.vaops.modules.authorization.port.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.modules.authorization.internal.domain.Permission;
import c4f.vannang.vaops.modules.authorization.internal.domain.Role;
import c4f.vannang.vaops.modules.authorization.internal.domain.valueobject.PermissionAction;
import c4f.vannang.vaops.modules.authorization.internal.domain.valueobject.PermissionResource;
import c4f.vannang.vaops.modules.authorization.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.modules.authorization.internal.dto.AssignRolesToUserCommand;
import c4f.vannang.vaops.modules.authorization.internal.repository.PermissionQueryRepository;
import c4f.vannang.vaops.modules.authorization.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.modules.authorization.internal.service.UserRoleService;
import c4f.vannang.vaops.modules.authorization.port.dto.PermissionDto;
import c4f.vannang.vaops.modules.authorization.port.dto.RoleDto;
import c4f.vannang.vaops.modules.authorization.port.mapper.AuthorizationApiMapper;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AuthorizationAPIServiceImplTest {

  private static final String DEFAULT_ROLE_CODE = "USER";

  @Mock
  private RoleQueryRepository roleQueryRepository;

  @Mock
  private PermissionQueryRepository permissionQueryRepository;

  @Mock
  private AuthProperties authProperties;

  @Mock
  private UserRoleService userRoleService;

  private AuthorizationApiMapper authorizationApiMapper;
  private AuthorizationAPIServiceImpl service;

  @BeforeEach
  void setUp() {
    authorizationApiMapper = Mappers.getMapper(AuthorizationApiMapper.class);
    service = new AuthorizationAPIServiceImpl(roleQueryRepository, permissionQueryRepository,
        authorizationApiMapper, authProperties, userRoleService);
  }

  @Test
  @DisplayName("Should return active roles by user id")
  void getRolesByUserId_ShouldReturnActiveRoles() {
    UUID userId = UUID.randomUUID();
    Role role = Role.create(new RoleCode("ADMIN"), "Administrator");
    when(roleQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(role));

    List<RoleDto> roles = service.getRolesByUserId(userId);

    assertThat(roles).hasSize(1);
    assertThat(roles.get(0).code()).isEqualTo("ADMIN");
    assertThat(roles.get(0).description()).isEqualTo("Administrator");
    verify(roleQueryRepository).findAllActiveByUserId(userId);
  }

  @Test
  @DisplayName("Should return active permissions by user id")
  void getPermissionsByUserId_ShouldReturnActivePermissions() {
    UUID userId = UUID.randomUUID();
    Permission permission = Permission.create(
        new PermissionResource("USER"), new PermissionAction("READ"), null);
    when(permissionQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(permission));

    List<PermissionDto> permissions = service.getPermissionsByUserId(userId);

    assertThat(permissions).hasSize(1);
    assertThat(permissions.get(0).resource()).isEqualTo("USER");
    assertThat(permissions.get(0).action()).isEqualTo("READ");
    verify(permissionQueryRepository).findAllActiveByUserId(userId);
  }

  @Test
  @DisplayName("Should assign the configured default role to the user")
  void assignDefaultRoleToUser_ShouldAssignDefaultRole() {
    UUID userId = UUID.randomUUID();
    UUID roleId = UUID.randomUUID();
    Role defaultRole = Role.create(new RoleCode(DEFAULT_ROLE_CODE), "Default role");
    defaultRole.setId(roleId);
    when(authProperties.getDefaultRoleCode()).thenReturn(DEFAULT_ROLE_CODE);
    when(roleQueryRepository.findActiveByCode(new RoleCode(DEFAULT_ROLE_CODE)))
        .thenReturn(Optional.of(defaultRole));

    service.assignDefaultRoleToUser(userId);

    verify(userRoleService).assignRolesToUser(
        new AssignRolesToUserCommand(userId, Set.of(roleId), null));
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
    verifyNoInteractions(userRoleService);
  }
}
