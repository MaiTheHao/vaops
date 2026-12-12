package c4f.vannang.vaops.modules.iam.internal.service;

import c4f.vannang.vaops.modules.iam.internal.dto.AssignRolesToUserCommand;
import c4f.vannang.vaops.modules.iam.internal.dto.RevokeRoleFromUserCommand;

public interface UserRoleService {
  void assignRolesToUser(AssignRolesToUserCommand command);
  void unAssignRolesFromUser(RevokeRoleFromUserCommand command);
}
