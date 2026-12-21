package c4f.vannang.vaops.module.iam.infrastructure.web.mapper;

import c4f.vannang.vaops.module.iam.infrastructure.web.dto.CreateRoleWebRequestDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.PermissionWebResponseDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.RoleWebResponseDto;
import c4f.vannang.vaops.module.iam.infrastructure.web.mapper.AuthorizationWebMapper;
import c4f.vannang.vaops.module.iam.internal.domain.Permission;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PermissionAction;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.PermissionResource;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.dto.CreateRoleCommand;
import c4f.vannang.vaops.shared.dto.PageResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class AuthorizationWebMapperTest {

  private final AuthorizationWebMapper mapper = Mappers.getMapper(AuthorizationWebMapper.class);

  @Test
  @DisplayName("Should map CreateRoleWebRequestDto to CreateRoleCommand")
  void toCreateRoleCommand_mapsCodeAndDescription() {
    CreateRoleWebRequestDto dto = new CreateRoleWebRequestDto("ADMIN", "Administrator role");

    CreateRoleCommand command = mapper.toCreateRoleCommand(dto);

    assertEquals("ADMIN", command.code());
    assertEquals("Administrator role", command.description());
  }

  @Test
  @DisplayName("Should map Permission to PermissionWebResponseDto with formatted code")
  void toPermissionWebResponseDto_mapsFormattedCode() {
    Permission permission = Permission.create(
        new PermissionResource("USER"),
        new PermissionAction("READ"),
        null);

    PermissionWebResponseDto dto = mapper.toPermissionWebResponseDto(permission);

    assertEquals("USER:READ", dto.code());
    assertEquals("USER", dto.resource());
    assertEquals("READ", dto.action());
  }

  @Test
  @DisplayName("Should map PageResponse<Role> to PageResponse<RoleWebResponseDto> preserving pagination")
  void toRolePageResponse_preservesPaginationMetadata() {
    Role role = Role.create(new RoleCode("ADMIN"), "Administrator role");
    PageResponse<Role> page = new PageResponse<>(
        java.util.List.of(role), 0, 10, 1L, 1, false, false);

    PageResponse<RoleWebResponseDto> result = mapper.toRolePageResponse(page);

    assertEquals(1, result.content().size());
    assertEquals(1L, result.totalElements());
    assertEquals(0, result.page());
    assertEquals(10, result.size());
    assertFalse(result.hasNext());
    assertFalse(result.hasPrevious());
    assertEquals("ADMIN", result.content().get(0).code());
  }

  @Test
  @DisplayName("Should map Role and Permission lists to plain response lists")
  void listMappers_mapAllElements() {
    Role role = Role.create(new RoleCode("ADMIN"), "Administrator role");
    Permission permission = Permission.create(
        new PermissionResource("ROLE"), new PermissionAction("READ"), null);

    var roles = mapper.toRoleWebResponseDtos(java.util.List.of(role));
    var permissions = mapper.toPermissionWebResponseDtos(java.util.List.of(permission));

    assertEquals(1, roles.size());
    assertEquals("ADMIN", roles.get(0).code());
    assertEquals(1, permissions.size());
    assertEquals("ROLE:READ", permissions.get(0).code());
  }
}