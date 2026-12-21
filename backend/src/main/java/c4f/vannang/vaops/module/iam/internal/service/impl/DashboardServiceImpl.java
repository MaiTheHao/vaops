package c4f.vannang.vaops.module.iam.internal.service.impl;

import c4f.vannang.vaops.module.iam.internal.domain.Role;
import c4f.vannang.vaops.module.iam.internal.domain.User;
import c4f.vannang.vaops.module.iam.internal.dto.DashboardSummaryResult;
import c4f.vannang.vaops.module.iam.internal.dto.DashboardSummaryResult.RoleDistribution;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import c4f.vannang.vaops.module.iam.internal.repository.PermissionQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.RoleQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.UserQueryRepository;
import c4f.vannang.vaops.module.iam.internal.service.DashboardService;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
class DashboardServiceImpl implements DashboardService {

  private static final int RECENT_LIMIT = 5;

  private final UserQueryRepository userQueryRepository;
  private final RoleQueryRepository roleQueryRepository;
  private final PermissionQueryRepository permissionQueryRepository;

  @Override
  public DashboardSummaryResult getSummary() {
    long totalUsers = userQueryRepository.countNotDeleted();
    long activeUsers = userQueryRepository.countActiveNotDeleted();
    long inactiveUsers = Math.max(0, totalUsers - activeUsers);
    long roleCount = roleQueryRepository.countNotDeleted();
    long permissionCount = permissionQueryRepository.countNotDeleted();

    List<Role> roles = roleQueryRepository.findAllNotDeleted();
    Map<UUID, Long> activeUsersByRole = loadActiveUsersByRole();
    long distributionBase = activeUsers;
    List<RoleDistribution> distribution = roles.stream()
        .map(role -> {
          long userCount = activeUsersByRole.getOrDefault(role.getId(), 0L);
          double percentage = distributionBase == 0 ? 0.0
              : BigDecimal.valueOf(userCount * 100.0 / distributionBase)
                  .setScale(1, RoundingMode.HALF_UP)
                  .doubleValue();
          String code = role.getCode() == null ? null : role.getCode().value();
          String name = role.getDescription() != null && !role.getDescription().isBlank()
              ? role.getDescription()
              : code;
          return new RoleDistribution(role.getId(), code, name, userCount, percentage);
        })
        .sorted(Comparator.comparingLong(RoleDistribution::userCount).reversed()
            .thenComparing(d -> d.roleCode() == null ? "" : d.roleCode()))
        .toList();

    PageRequest limit = PageRequest.of(0, RECENT_LIMIT);
    List<UserWithRoles> recentUsers = toUserWithRoles(userQueryRepository.findRecentUsers(limit));
    List<UserWithRoles> recentLogins = toUserWithRoles(userQueryRepository.findRecentLogins(limit));

    return new DashboardSummaryResult(totalUsers, activeUsers, inactiveUsers, roleCount,
        permissionCount, distribution, recentUsers, recentLogins);
  }

  private Map<UUID, Long> loadActiveUsersByRole() {
    Map<UUID, Long> counts = new HashMap<>();
    for (Object[] row : roleQueryRepository.countActiveUsersByRoleId()) {
      counts.put((UUID) row[0], ((Number) row[1]).longValue());
    }
    return counts;
  }

  private List<UserWithRoles> toUserWithRoles(List<User> users) {
    if (users == null || users.isEmpty()) {
      return List.of();
    }
    List<UUID> userIds = users.stream().map(User::getId).toList();
    Map<UUID, List<Role>> rolesByUser = new HashMap<>();
    for (Object[] row : roleQueryRepository.findActiveRoleAssignmentsByUserIds(userIds)) {
      UUID userId = (UUID) row[0];
      Role role = (Role) row[1];
      rolesByUser.computeIfAbsent(userId, key -> new ArrayList<>()).add(role);
    }
    List<UserWithRoles> result = new ArrayList<>(users.size());
    for (User user : users) {
      result.add(new UserWithRoles(user, rolesByUser.getOrDefault(user.getId(), List.of())));
    }
    return result;
  }
}
