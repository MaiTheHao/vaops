package c4f.vannang.vaops.modules.iam.port.service;

import java.util.List;
import java.util.UUID;

import c4f.vannang.vaops.modules.iam.port.dto.PermissionDto;
import c4f.vannang.vaops.modules.iam.port.dto.RoleDto;

public interface AuthorizationAPIService {
  List<RoleDto> getRolesByUserId(UUID userId);
  List<PermissionDto> getPermissionsByUserId(UUID userId);
  void assignDefaultRoleToUser(UUID userId);
}
