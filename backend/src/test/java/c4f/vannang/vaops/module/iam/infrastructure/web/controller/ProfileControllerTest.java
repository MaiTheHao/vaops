package c4f.vannang.vaops.module.iam.infrastructure.web.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import c4f.vannang.vaops.module.iam.infrastructure.web.controller.ProfileController;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ChangePasswordWebRequest;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ProfileWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.PutUpdateProfileWebRequest;
import c4f.vannang.vaops.module.iam.infrastructure.web.mapper.IdentityWebMapper;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AccountName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.AvatarUrl;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.DisplayName;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PasswordHash;
import c4f.vannang.vaops.module.iam.internal.dto.ChangePasswordCommand;
import c4f.vannang.vaops.module.iam.internal.dto.FindByIdCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateProfileCommand;
import c4f.vannang.vaops.module.iam.internal.service.UserProfileService;
import c4f.vannang.vaops.module.iam.internal.service.UserService;
import c4f.vannang.vaops.shared.exception.ResourceNotFoundException;
import c4f.vannang.vaops.shared.feature.security.AuthenticatedPrincipal;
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

    profileResponse = new ProfileWebResponse(
        userId, "test.user", "Test User", "https://example.com/avatar.png", null, null, null);
  }

  @Test
  void getMyProfile_ShouldReturnProfile_WhenUserExists() {
    // given
    when(userProfileService.getProfile(new FindByIdCommand(userId))).thenReturn(user);
    when(identityWebMapper.toProfileWebResponse(user)).thenReturn(profileResponse);

    // when
    ResponseEntity<ProfileWebResponse> response = profileController.getMyProfile(principal);

    // then
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().id()).isEqualTo(userId);
    assertThat(response.getBody().accountName()).isEqualTo("test.user");
    assertThat(response.getBody().displayName()).isEqualTo("Test User");
    assertThat(response.getBody().avatarUrl()).isEqualTo("https://example.com/avatar.png");

    verify(userProfileService).getProfile(new FindByIdCommand(userId));
    verify(identityWebMapper).toProfileWebResponse(user);
  }

  @Test
  void getMyProfile_ShouldHandleNullValueObjects_WhenUserHasNullFields() {
    // given
    User userWithNulls = User.register(
        null, new PasswordHash("encoded"), null, null);
    userWithNulls.setId(userId);
    ProfileWebResponse responseWithNulls = new ProfileWebResponse(
        userId, null, null, null, null, null, null);
    when(userProfileService.getProfile(new FindByIdCommand(userId))).thenReturn(userWithNulls);
    when(identityWebMapper.toProfileWebResponse(userWithNulls)).thenReturn(responseWithNulls);

    // when
    ResponseEntity<ProfileWebResponse> response = profileController.getMyProfile(principal);

    // then
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(response.getBody()).isNotNull();
    assertThat(response.getBody().id()).isEqualTo(userId);
    assertThat(response.getBody().accountName()).isNull();
    assertThat(response.getBody().displayName()).isNull();
    assertThat(response.getBody().avatarUrl()).isNull();

    verify(identityWebMapper).toProfileWebResponse(userWithNulls);
  }

  @Test
  void getMyProfile_ShouldThrowResourceNotFoundException_WhenUserNotFound() {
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
    ProfileWebResponse updatedResponse = new ProfileWebResponse(
        userId,
        "test.user",
        "New Display Name",
        "https://example.com/new-avatar.png",
        null,
        null,
        null);

    when(userProfileService.updateProfile(new UpdateProfileCommand(
            userId, "New Display Name", "https://example.com/new-avatar.png")))
        .thenReturn(updated);
    when(identityWebMapper.toProfileWebResponse(updated)).thenReturn(updatedResponse);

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
    verify(identityWebMapper).toProfileWebResponse(updated);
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
  void deleteAccount_ShouldExecuteCorrectDeleteTypeAndReturnNoContent() {
    // when
    ResponseEntity<Void> response = profileController.deleteAccount(principal);

    // then
    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
    assertThat(response.getBody()).isNull();

    verify(userService).softDeleteUser(userId, userId);
    verify(userService, never()).hardDeleteUser(any());
  }
}
