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
import c4f.vannang.vaops.module.iam.internal.domain.UserRole;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserRoleWriteRepository;
import c4f.vannang.vaops.module.iam.internal.service.impl.UserRoleServiceImpl;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.exception.ValidationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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

  private UserRoleServiceImpl service;

  @BeforeEach
  void setUp() {
    service = new UserRoleServiceImpl(roleQueryRepository, userRoleWriteRepository, authProperties);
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
}
