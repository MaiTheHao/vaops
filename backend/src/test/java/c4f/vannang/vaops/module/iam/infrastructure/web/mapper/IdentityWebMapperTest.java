package c4f.vannang.vaops.module.iam.infrastructure.web.mapper;

import static org.assertj.core.api.Assertions.assertThat;

import c4f.vannang.vaops.module.iam.infrastructure.web.dto.CreateUserWebRequestDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ProfileWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.RoleSummaryWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UpdateUserWebRequestDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UserWebResponseDto;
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
import c4f.vannang.vaops.module.iam.internal.dto.CreateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ProfileDetails;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import c4f.vannang.vaops.shared.dto.PageResponse;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class IdentityWebMapperTest {

  private final IdentityWebMapper mapper = new IdentityWebMapper();

  private UUID userId;
  private UUID adminRoleId;
  private UUID userRoleId;
  private User user;
  private Role adminRole;
  private Role userRole;
  private Permission readProfile;
  private Permission readUsers;

  @BeforeEach
  void setUp() {
    userId = UUID.randomUUID();
    adminRoleId = UUID.randomUUID();
    userRoleId = UUID.randomUUID();
    user = User.register(
        new AccountName("ngoc.tran"),
        new PasswordHash("encoded"),
        new DisplayName("Trần Thị Bích Ngọc"),
        new AvatarUrl("https://example.com/avatar.png"));
    user.setId(userId);
    user.recordSuccessfulLogin();
    adminRole = Role.create(new RoleCode("ADMIN"), "System Administrator with management access");
    adminRole.setId(adminRoleId);
    userRole = Role.create(new RoleCode("USER"), "Standard User with basic privileges");
    userRole.setId(userRoleId);
    readUsers = Permission.create(
        new PermissionResource("USER"), new PermissionAction("READ"), null);
    readProfile = Permission.create(
        new PermissionResource("PROFILE"), new PermissionAction("READ"), null);
  }

  @Test
  void toProfileWebResponse_mapsRolesPermissionsAndFields() {
    ProfileDetails details = new ProfileDetails(user, List.of(userRole, adminRole),
        List.of(readUsers, readProfile));

    ProfileWebResponse response = mapper.toProfileWebResponse(details);

    assertThat(response.id()).isEqualTo(userId);
    assertThat(response.accountName()).isEqualTo("ngoc.tran");
    assertThat(response.displayName()).isEqualTo("Trần Thị Bích Ngọc");
    assertThat(response.avatarUrl()).isEqualTo("https://example.com/avatar.png");
    assertThat(response.active()).isTrue();
    assertThat(response.roles()).containsExactly("ADMIN", "USER");
    assertThat(response.permissions()).containsExactly("PROFILE:READ", "USER:READ");
    assertThat(response.lastLoginAt()).isNotNull();
  }

  @Test
  void toProfileWebResponse_handlesNullFields() {
    User sparse = User.register(null, new PasswordHash("encoded"), null, null);
    sparse.setId(userId);

    ProfileWebResponse response = mapper.toProfileWebResponse(
        new ProfileDetails(sparse, null, null));

    assertThat(response.accountName()).isNull();
    assertThat(response.displayName()).isNull();
    assertThat(response.avatarUrl()).isNull();
    assertThat(response.roles()).isEmpty();
    assertThat(response.permissions()).isEmpty();
  }

  @Test
  void toUserWebResponseDto_mapsRolesAsSummaries() {
    UserWithRoles details = new UserWithRoles(user, List.of(userRole, adminRole));

    UserWebResponseDto dto = mapper.toUserWebResponseDto(details);

    assertThat(dto.id()).isEqualTo(userId);
    assertThat(dto.accountName()).isEqualTo("ngoc.tran");
    assertThat(dto.active()).isTrue();
    assertThat(dto.roles()).extracting(RoleSummaryWebResponse::code).containsExactly("USER", "ADMIN");
    assertThat(dto.roles()).extracting(RoleSummaryWebResponse::id).containsExactly(userRoleId, adminRoleId);
    assertThat(dto.roles()).extracting(RoleSummaryWebResponse::description)
        .containsExactly("Standard User with basic privileges",
            "System Administrator with management access");
  }

  @Test
  void toUserPageResponse_preservesPaginationAndRoles() {
    UserWithRoles details = new UserWithRoles(user, List.of(userRole));
    var page = new PageImpl<>(List.of(details), PageRequest.of(1, 10), 11);

    PageResponse<UserWebResponseDto> response = mapper.toUserPageResponse(page);

    assertThat(response.content()).hasSize(1);
    assertThat(response.content().get(0).roles()).extracting(RoleSummaryWebResponse::code)
        .containsExactly("USER");
    assertThat(response.page()).isEqualTo(1);
    assertThat(response.size()).isEqualTo(10);
    assertThat(response.totalElements()).isEqualTo(11L);
    assertThat(response.hasNext()).isFalse();
    assertThat(response.hasPrevious()).isTrue();
  }

  @Test
  void toCreateUserCommand_mapsAllFieldsAndActor() {
    UUID roleId = UUID.randomUUID();
    CreateUserWebRequestDto dto = new CreateUserWebRequestDto(
        "new.user", "Password@123", "New User", "https://example.com/a.png",
        Set.of(roleId), false);

    CreateUserCommand command = mapper.toCreateUserCommand(dto, userId);

    assertThat(command.accountName()).isEqualTo("new.user");
    assertThat(command.rawPassword()).isEqualTo("Password@123");
    assertThat(command.displayName()).isEqualTo("New User");
    assertThat(command.avatarUrl()).isEqualTo("https://example.com/a.png");
    assertThat(command.roleIds()).containsExactly(roleId);
    assertThat(command.active()).isFalse();
    assertThat(command.actorId()).isEqualTo(userId);
  }

  @Test
  void toUpdateUserCommand_mapsAllFieldsAndActor() {
    UUID roleId = UUID.randomUUID();
    UpdateUserWebRequestDto dto = new UpdateUserWebRequestDto(
        "Updated", "", true, Set.of(roleId));

    UpdateUserCommand command = mapper.toUpdateUserCommand(userId, dto, adminRoleId);

    assertThat(command.userId()).isEqualTo(userId);
    assertThat(command.displayName()).isEqualTo("Updated");
    assertThat(command.avatarUrl()).isEmpty();
    assertThat(command.active()).isTrue();
    assertThat(command.roleIds()).containsExactly(roleId);
    assertThat(command.actorId()).isEqualTo(adminRoleId);
  }
}
