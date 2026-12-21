package c4f.vannang.vaops.module.iam.infrastructure.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ChangePasswordWebRequest;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ProfileWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.PutUpdateProfileWebRequest;
import c4f.vannang.vaops.module.iam.infrastructure.web.mapper.IdentityWebMapper;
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
import c4f.vannang.vaops.module.iam.internal.service.UserProfileService;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.feature.security.AuthenticatedPrincipal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@ExtendWith(MockitoExtension.class)
class ProfileControllerTest {

  @Mock
  private UserProfileService userProfileService;

  @Mock
  private UserService userService;

  @Mock
  private IdentityWebMapper identityWebMapper;

  @InjectMocks
  private ProfileController profileController;

  private UUID userId;
  private AuthenticatedPrincipal principal;
  private User user;
  private Role role;
  private Permission permission;
  private ProfileDetails profileDetails;
  private ProfileWebResponse profileResponse;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    principal = new AuthenticatedPrincipal(userId, "test.user");

    user = User.register(
        new AccountName("test.user"),
        new PasswordHash("encoded"),
        new DisplayName("Test User"),
        new AvatarUrl("https://example.com/avatar.png"));
    user.setId(userId);

    role = Role.create(new RoleCode("USER"), "Standard user");
    role.setId(UUID.randomUUID());
    permission = Permission.create(
        new PermissionResource("PROFILE"), new PermissionAction("READ"), null);

    profileDetails = new ProfileDetails(user, List.of(role), List.of(permission));
    profileResponse = new ProfileWebResponse(
        userId, "test.user", "Test User", "https://example.com/avatar.png", true,
        List.of("USER"), List.of("PROFILE:READ"), null, null, null);
  }

  @Test
  void getMyProfile_ShouldReturnProfileWithRolesAndPermissions_WhenUserExists() {
    // given
    when(userProfileService.getProfile(new FindByIdCommand(userId))).thenReturn(profileDetails);
    when(identityWebMapper.toProfileWebResponse(profileDetails)).thenReturn(profileResponse);

    // when
    ResponseEntity<ProfileWebResponse> response = profileController.getMyProfile(principal);

    // then
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().id()).isEqualTo(userId);
    assertThat(response.getBody().accountName()).isEqualTo("test.user");
    assertThat(response.getBody().displayName()).isEqualTo("Test User");
    assertThat(response.getBody().avatarUrl()).isEqualTo("https://example.com/avatar.png");
    assertThat(response.getBody().active()).isTrue();
    assertThat(response.getBody().roles()).containsExactly("USER");
    assertThat(response.getBody().permissions()).containsExactly("PROFILE:READ");

    verify(userProfileService).getProfile(new FindByIdCommand(userId));
    verify(identityWebMapper).toProfileWebResponse(profileDetails);
  }

  @Test
  void getMyProfile_ShouldPropagateResourceNotFoundException_WhenUserNotFound() {
    // given
    when(userProfileService.getProfile(new FindByIdCommand(userId)))
        .thenThrow(new ResourceNotFoundException("User not found"));

    // when / then
    assertThatThrownBy(() -> profileController.getMyProfile(principal))
        .isInstanceOf(ResourceNotFoundException.class)
        .hasMessage("User not found");
  }

  @Test
  void putUpdateProfile_ShouldExecuteUpdateAndReturnUpdatedProfile_WhenRequestValid() {
    // given
    PutUpdateProfileWebRequest request =
        new PutUpdateProfileWebRequest("New Display Name", "https://example.com/new-avatar.png");

    User updated = User.register(
        new AccountName("test.user"),
        new PasswordHash("encoded"),
        new DisplayName("New Display Name"),
        new AvatarUrl("https://example.com/new-avatar.png"));
    updated.setId(userId);
    ProfileDetails updatedDetails = new ProfileDetails(updated, List.of(role), List.of(permission));
    ProfileWebResponse updatedResponse = new ProfileWebResponse(
        userId, "test.user", "New Display Name", "https://example.com/new-avatar.png", true,
        List.of("USER"), List.of("PROFILE:READ"), null, null, null);

    when(userProfileService.updateProfile(new UpdateProfileCommand(
            userId, "New Display Name", "https://example.com/new-avatar.png")))
        .thenReturn(updatedDetails);
    when(identityWebMapper.toProfileWebResponse(updatedDetails)).thenReturn(updatedResponse);

    // when
    ResponseEntity<ProfileWebResponse> response =
        profileController.putUpdateProfile(request, principal);

    // then
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().displayName()).isEqualTo("New Display Name");
    assertThat(response.getBody().avatarUrl()).isEqualTo("https://example.com/new-avatar.png");

    verify(userProfileService)
        .updateProfile(new UpdateProfileCommand(
            userId, "New Display Name", "https://example.com/new-avatar.png"));
    verify(identityWebMapper).toProfileWebResponse(updatedDetails);
  }

  @Test
  void changePassword_ShouldExecuteChangeAndReturnOk_WhenRequestValid() {
    // given
    ChangePasswordWebRequest request = new ChangePasswordWebRequest("OldPass123!", "NewPass123!");

    // when
    ResponseEntity<Void> response = profileController.changePassword(request, principal);

    // then
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNull();

    verify(userProfileService)
        .changePassword(new ChangePasswordCommand(userId, "OldPass123!", "NewPass123!"));
  }

  @Test
  void deleteAccount_ShouldSoftDeleteOwnAccountAndReturnNoContent() {
    // when
    ResponseEntity<Void> response = profileController.deleteAccount(principal);

    // then
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(response.getBody()).isNull();

    verify(userService).deleteOwnAccount(userId);
    verify(userService, never()).hardDeleteUser(any());
  }
}
