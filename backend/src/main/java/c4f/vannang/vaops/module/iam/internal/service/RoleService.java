package c4f.vannang.vaops.module.iam.internal.service;

import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.dto.AssignPermissionsToRoleCommand;
import c4f.vannang.vaops.module.iam.internal.dto.CreateRoleCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RevokePermissionFromRoleCommand;
import c4f.vannang.vaops.module.iam.internal.dto.RoleSearchCriteria;
import c4f.vannang.vaops.module.iam.internal.dto.UpdateRoleCommand;
import c4f.vannang.vaops.shared.dto.PageResponse;
import java.util.List;
import java.util.UUID;

public interface RoleService {
  Role createRole(CreateRoleCommand command);
  Role updateRole(UpdateRoleCommand command);
  void softDeleteRole(UUID id, UUID deletedBy);
  void hardDeleteRole(UUID id);
  Role getRoleById(UUID id);
  List<Role> getRolesByUserId(UUID userId);
  List<Role> getAllRoles();
  PageResponse<Role> searchRoles(RoleSearchCriteria criteria);
  void assignPermissionsToRole(AssignPermissionsToRoleCommand command);
  void unassignPermissionsFromRole(RevokePermissionFromRoleCommand command);
}
