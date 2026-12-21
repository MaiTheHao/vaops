package c4f.vannang.vaops.module.iam.internal.dto;

import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import java.util.List;

public record UserWithRoles(User user, List<Role> roles) {

  public UserWithRoles {
    roles = roles == null ? List.of() : List.copyOf(roles);
  }
}
