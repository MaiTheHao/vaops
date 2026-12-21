package c4f.vannang.vaops.module.iam.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "Home dashboard summary response")
public record DashboardSummaryWebResponse(
    @Schema(description = "User totals")
    UserStatsWebResponse userStats,

    @Schema(description = "Total non-deleted roles", example = "4")
    long roleCount,

    @Schema(description = "Total non-deleted permissions", example = "27")
    long permissionCount,

    @Schema(description = "Active user distribution per role")
    List<RoleDistributionWebResponse> roleDistribution,

    @Schema(description = "Five most recently created users")
    List<UserWebResponseDto> recentUsers,

    @Schema(description = "Five users with the most recent login")
    List<UserWebResponseDto> recentLogins
) {

  public DashboardSummaryWebResponse {
    roleDistribution = roleDistribution == null ? List.of() : List.copyOf(roleDistribution);
    recentUsers = recentUsers == null ? List.of() : List.copyOf(recentUsers);
    recentLogins = recentLogins == null ? List.of() : List.copyOf(recentLogins);
  }
}
