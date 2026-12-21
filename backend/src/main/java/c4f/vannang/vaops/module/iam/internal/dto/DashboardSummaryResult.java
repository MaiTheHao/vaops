package c4f.vannang.vaops.module.iam.internal.dto;

import java.util.List;
import java.util.UUID;

public record DashboardSummaryResult(
    long totalUsers,
    long activeUsers,
    long inactiveUsers,
    long roleCount,
    long permissionCount,
    List<RoleDistribution> roleDistribution,
    List<UserWithRoles> recentUsers,
    List<UserWithRoles> recentLogins
) {

  public DashboardSummaryResult {
    roleDistribution = roleDistribution == null ? List.of() : List.copyOf(roleDistribution);
    recentUsers = recentUsers == null ? List.of() : List.copyOf(recentUsers);
    recentLogins = recentLogins == null ? List.of() : List.copyOf(recentLogins);
  }

  public record RoleDistribution(
      UUID roleId,
      String roleCode,
      String roleName,
      long userCount,
      double percentage
  ) {}
}
