package c4f.vannang.vaops.module.iam.infrastructure.web.mapper;

import c4f.vannang.vaops.module.iam.infrastructure.web.dto.DashboardSummaryWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.RoleDistributionWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UserStatsWebResponse;
import c4f.vannang.vaops.module.iam.infrastructure.web.dto.UserWebResponseDto;
import c4f.vannang.vaops.module.iam.internal.dto.DashboardSummaryResult;
import c4f.vannang.vaops.module.iam.internal.dto.UserWithRoles;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DashboardWebMapper {

  private final IdentityWebMapper identityWebMapper;

  public DashboardSummaryWebResponse toWebResponse(DashboardSummaryResult result) {
    if (result == null) {
      return null;
    }
    UserStatsWebResponse userStats = new UserStatsWebResponse(
        result.totalUsers(), result.activeUsers(), result.inactiveUsers());
    List<RoleDistributionWebResponse> distribution = result.roleDistribution().stream()
        .map(item -> new RoleDistributionWebResponse(
            item.roleId(),
            item.roleCode(),
            item.roleName(),
            item.userCount(),
            item.percentage()))
        .toList();
    List<UserWebResponseDto> recentUsers = result.recentUsers().stream()
        .map(identityWebMapper::toUserWebResponseDto)
        .toList();
    List<UserWebResponseDto> recentLogins = result.recentLogins().stream()
        .map(identityWebMapper::toUserWebResponseDto)
        .toList();
    return new DashboardSummaryWebResponse(
        userStats,
        result.roleCount(),
        result.permissionCount(),
        distribution,
        recentUsers,
        recentLogins);
  }
}
