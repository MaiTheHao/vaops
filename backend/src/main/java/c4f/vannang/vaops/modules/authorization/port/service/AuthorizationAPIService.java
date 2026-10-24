package c4f.vannang.vaops.modules.authorization.port.service;

import java.util.List;
import java.util.UUID;

import c4f.vannang.vaops.modules.authorization.port.dto.PermissionDto;
import c4f.vannang.vaops.modules.authorization.port.dto.RoleDto;

public interface AuthorizationAPIService {
  List<RoleDto> getRolesByUserId(UUID userId);
  List<PermissionDto> getPermissionsByUserId(UUID userId);
  void assignDefaultRoleToUser(UUID userId);
}
