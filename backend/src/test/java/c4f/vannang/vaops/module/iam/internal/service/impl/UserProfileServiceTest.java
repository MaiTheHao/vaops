package c4f.vannang.vaops.module.iam.internal.service.impl;

import c4f.vannang.vaops.module.iam.internal.domain.Permission;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AvatarUrl;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.DisplayName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PermissionAction;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PermissionResource;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.dto.ChangePasswordCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ProfileDetails;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateProfileCommand;
import c4f.vannang.vaops.module.iam.internal.repository.PermissionQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserWriteRepository;
import c4f.vannang.vaops.shared.exception.BusinessRuleViolationException;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.feature.token.RefreshTokenRevocationPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserProfileServiceTest {

  @Mock
  private UserQueryRepository userQueryRepository;
  @Mock
  private UserWriteRepository userWriteRepository;
  @Mock
  private PasswordEncoder passwordEncoder;
  @Mock
  private RefreshTokenRevocationPort refreshTokenRevocationPort;
  @Mock
  private RoleQueryRepository roleQueryRepository;
  @Mock
  private PermissionQueryRepository permissionQueryRepository;

  @InjectMocks
  private UserProfileServiceImpl userProfileService;

  private UUID userId;
  private User user;
  private Role role;
  private Permission permission;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    user = User.register(
        new AccountName("john_doe"),
        new PasswordHash("encoded_pass"),
        new DisplayName("John Doe"),
        new AvatarUrl("http://avatar.com/john.png")
    );
    user.setId(userId);
    role = Role.create(new RoleCode("USER"), "Standard user");
    role.setId(UUID.randomUUID());
    permission = Permission.create(
        new PermissionResource("PROFILE"), new PermissionAction("READ"), null);
  }

  @Test
  @org.junit.jupiter.api.DisplayName("getProfile should return user with roles and permissions when user exists")
  void getProfile_ShouldReturnDetails_WhenUserExists() {
    // given
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
    when(roleQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(role));
    when(permissionQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(permission));

    // when
    ProfileDetails result = userProfileService.getProfile(new FindByIdCommand(userId));

    // then
    assertThat(result.user().getAccountName().value()).isEqualTo("john_doe");
    assertThat(result.user().getDisplayName().value()).isEqualTo("John Doe");
    assertThat(result.roles()).containsExactly(role);
    assertThat(result.permissions()).containsExactly(permission);
  }

  @Test
  @org.junit.jupiter.api.DisplayName("getProfile should throw ResourceNotFoundException when user does not exist")
  void getProfile_ShouldThrowResourceNotFound_WhenUserDoesNotExist() {
    // given
    when(userQueryRepository.findById(userId)).thenReturn(Optional.empty());

    // when / then
    assertThatThrownBy(() -> userProfileService.getProfile(new FindByIdCommand(userId)))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("User not found");
  }

  @Test
  @org.junit.jupiter.api.DisplayName("updateProfile should update display name and avatar url and return details")
  void updateProfile_ShouldUpdateDisplayNameAndAvatarUrl_WhenUserExists() {
    // given
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
    when(userWriteRepository.save(argThat(u -> u == user))).thenAnswer(inv -> inv.getArgument(0));
    when(roleQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(role));
    when(permissionQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(permission));

    // when
    ProfileDetails updated = userProfileService.updateProfile(
        new UpdateProfileCommand(userId, "Jane Doe", "http://avatar.com/jane.png"));

    // then
    assertThat(updated.user().getDisplayName().value()).isEqualTo("Jane Doe");
    assertThat(updated.user().getAvatarUrl().value()).isEqualTo("http://avatar.com/jane.png");
    assertThat(updated.roles()).containsExactly(role);
  }

  @Test
  @org.junit.jupiter.api.DisplayName("updateProfile with blank avatarUrl clears avatar to null")
  void updateProfile_ShouldClearAvatar_WhenAvatarUrlBlank() {
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
    when(userWriteRepository.save(argThat(u -> u == user))).thenAnswer(inv -> inv.getArgument(0));
    when(roleQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(role));
    when(permissionQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(permission));

    ProfileDetails updated = userProfileService.updateProfile(
        new UpdateProfileCommand(userId, "Jane Doe", ""));

    assertThat(updated.user().getDisplayName().value()).isEqualTo("Jane Doe");
    assertThat(updated.user().getAvatarUrl()).isNull();
    assertThat(updated.permissions()).containsExactly(permission);
  }

  @Test
  @org.junit.jupiter.api.DisplayName("updateProfile with null avatarUrl clears avatar to null")
  void updateProfile_ShouldClearAvatar_WhenAvatarUrlNull() {
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
    when(userWriteRepository.save(argThat(u -> u == user))).thenAnswer(inv -> inv.getArgument(0));
    when(roleQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(role));
    when(permissionQueryRepository.findAllActiveByUserId(userId)).thenReturn(List.of(permission));

    ProfileDetails updated = userProfileService.updateProfile(
        new UpdateProfileCommand(userId, "Jane Doe", null));

    assertThat(updated.user().getDisplayName().value()).isEqualTo("Jane Doe");
    assertThat(updated.user().getAvatarUrl()).isNull();
  }

  @Test
  @org.junit.jupiter.api.DisplayName("changePassword should update password hash when old password matches")
  void changePassword_ShouldUpdatePasswordHash_WhenOldPasswordMatches() {
    // given
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("OldPass123!", "encoded_pass")).thenReturn(true);
    when(passwordEncoder.encode("NewPass123!")).thenReturn("new_encoded_pass");

    // when
    userProfileService.changePassword(new ChangePasswordCommand(userId, "OldPass123!", "NewPass123!"));

    // then
    verify(userWriteRepository).save(user);
    assertThat(user.getPasswordHash().value()).isEqualTo("new_encoded_pass");
    verify(refreshTokenRevocationPort).revokeAllForUser(userId);
  }

  @Test
  @org.junit.jupiter.api.DisplayName("changePassword should throw BusinessRuleViolationException when old password is invalid")
  void changePassword_ShouldThrowBusinessRuleViolation_WhenOldPasswordIsInvalid() {
    // given
    when(userQueryRepository.findById(userId)).thenReturn(Optional.of(user));
    when(passwordEncoder.matches("WrongPass!", "encoded_pass")).thenReturn(false);

    // when / then
    assertThatThrownBy(() -> userProfileService.changePassword(
        new ChangePasswordCommand(userId, "WrongPass!", "NewPass123!")))
        .isInstanceOf(BusinessRuleViolationException.class)
        .hasMessage("Invalid old password");
    verify(refreshTokenRevocationPort, never()).revokeAllForUser(userId);
  }
}
