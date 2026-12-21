package c4f.vannang.vaops.module.iam.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Role distribution item for dashboard chart")
public record RoleDistributionWebResponse(
    @Schema(description = "Role ID", example = "a0000000-0000-0000-0000-000000000003")
    UUID roleId,

    @Schema(description = "Role code", example = "USER")
    String roleCode,

    @Schema(description = "Role display name (description, fallback code)", example = "Standard User with basic privileges")
    String roleName,

    @Schema(description = "Number of active users holding this role", example = "9")
    long userCount,

    @Schema(description = "Percentage of active users holding this role (1 decimal)", example = "50.0")
    double percentage
) {}
