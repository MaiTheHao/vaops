package c4f.vannang.vaops.module.iam.internal.service.impl;

import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.valueobject.RoleCode;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.shared.exception.BusinessRuleViolationException;
import java.util.Collection;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Guards the system against losing every active SUPER_ADMIN account.
 */
@Component
@RequiredArgsConstructor
class SuperAdminGuard {

  static final RoleCode SUPER_ADMIN = new RoleCode("SUPER_ADMIN");

  private final RoleQueryRepository roleQueryRepository;
  private final UserQueryRepository userQueryRepository;

  void assertNotLastSuperAdminUser(UUID userId) {
    if (userId == null || !roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SUPER_ADMIN)) {
      return;
    }
    assertTargetActiveAndNotLastSuperAdmin(userId,
        "Cannot delete or disable the last SUPER_ADMIN account");
  }

  void assertNotLastSuperAdminAfterRemovingRoles(UUID userId, Collection<UUID> roleIdsToRemove) {
    if (userId == null || roleIdsToRemove == null || roleIdsToRemove.isEmpty()) {
      return;
    }
    Role superAdminRole = roleQueryRepository.findByCode(SUPER_ADMIN).orElse(null);
    if (superAdminRole == null || !roleIdsToRemove.contains(superAdminRole.getId())) {
      return;
    }
    if (!roleQueryRepository.existsActiveRoleByUserIdAndCode(userId, SUPER_ADMIN)) {
      return;
    }
    assertTargetActiveAndNotLastSuperAdmin(userId, "Cannot remove the last SUPER_ADMIN role");
  }

  private void assertTargetActiveAndNotLastSuperAdmin(UUID userId, String message) {
    // Inactive or deleted targets do not reduce the number of active super admins.
    if (userQueryRepository.findActiveById(userId).isEmpty()) {
      return;
    }
    if (roleQueryRepository.countActiveUsersByRoleCode(SUPER_ADMIN) <= 1) {
      throw new BusinessRuleViolationException(message);
    }
  }
}
