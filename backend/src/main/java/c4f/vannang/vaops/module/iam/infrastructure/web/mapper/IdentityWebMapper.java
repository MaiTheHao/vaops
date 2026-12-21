package c4f.vannang.vaops.module.iam.infrastructure.web.mapper;

import c4f.vannang.vaops.module.iam.infrastructure.web.dto.CreateUserWebRequestDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.ProfileWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.RoleSummaryWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UpdateUserWebRequestDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UserWebResponseDto;
import c4f.vannang.vaops.module.iam.internal.domain.Permission;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.dto.CreateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.ProfileDetails;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateUserCommand;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import c4f.vannang.vaops.module.iam.internal.util.PermissionUtils;
import c4f.vannang.vaops.shared.dto.PageResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

@Component
public class IdentityWebMapper {

  public UserWebResponseDto toUserWebResponseDto(UserWithRoles details) {
    if (details == null) {
      return null;
    }
    User user = details.user();
    return new UserWebResponseDto(
        user.getId(),
        user.getAccountName() == null ? null : user.getAccountName().value(),
        user.getDisplayName() == null ? null : user.getDisplayName().value(),
        user.getAvatarUrl() == null ? null : user.getAvatarUrl().value(),
        user.isActive(),
        toRoleSummaryWebResponses(details.roles()),
        user.getLastLoginAt(),
        user.getCreatedAt(),
        user.getUpdatedAt());
  }

  public PageResponse<UserWebResponseDto> toUserPageResponse(Page<UserWithRoles> page) {
    return PageResponse.from(page, this::toUserWebResponseDto);
  }

  public ProfileWebResponse toProfileWebResponse(ProfileDetails details) {
    if (details == null) {
      return null;
    }
    User user = details.user();
    List<String> roles = details.roles().stream()
        .map(Role::getCode)
        .filter(code -> code != null)
        .map(code -> code.value())
        .sorted()
        .toList();
    List<String> permissions = details.permissions().stream()
        .map(permission -> PermissionUtils.format(
            permission.getResource().value(), permission.getAction().value()))
        .sorted()
        .toList();
    return new ProfileWebResponse(
        user.getId(),
        user.getAccountName() == null ? null : user.getAccountName().value(),
        user.getDisplayName() == null ? null : user.getDisplayName().value(),
        user.getAvatarUrl() == null ? null : user.getAvatarUrl().value(),
        user.isActive(),
        roles,
        permissions,
        user.getLastLoginAt(),
        user.getCreatedAt(),
        user.getUpdatedAt());
  }

  public List<RoleSummaryWebResponse> toRoleSummaryWebResponses(List<Role> roles) {
    if (roles == null) {
      return List.of();
    }
    return roles.stream().map(this::toRoleSummaryWebResponse).toList();
  }

  public RoleSummaryWebResponse toRoleSummaryWebResponse(Role role) {
    if (role == null) {
      return null;
    }
    return new RoleSummaryWebResponse(
        role.getId(),
        role.getCode() == null ? null : role.getCode().value(),
        role.getDescription());
  }

  public CreateUserCommand toCreateUserCommand(CreateUserWebRequestDto dto, UUID actorId) {
    if (dto == null) {
      return null;
    }
    return new CreateUserCommand(
        dto.accountName(),
        dto.password(),
        dto.displayName(),
        dto.avatarUrl(),
        dto.roleIds(),
        dto.active(),
        actorId);
  }

  public UpdateUserCommand toUpdateUserCommand(UUID userId, UpdateUserWebRequestDto dto, UUID actorId) {
    if (dto == null) {
      return null;
    }
    return new UpdateUserCommand(
        userId,
        dto.displayName(),
        dto.avatarUrl(),
        dto.active(),
        dto.roleIds(),
        actorId);
  }
}
