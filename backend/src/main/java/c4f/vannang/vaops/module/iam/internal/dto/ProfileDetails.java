package c4f.vannang.vaops.module.iam.internal.dto;

import c4f.vannang.vaops.module.iam.internal.domain.Permission;
import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import java.util.List;

public record ProfileDetails(User user, List<Role> roles, List<Permission> permissions) {

  public ProfileDetails {
    roles = roles == null ? List.of() : List.copyOf(roles);
    permissions = permissions == null ? List.of() : List.copyOf(permissions);
  }
}
