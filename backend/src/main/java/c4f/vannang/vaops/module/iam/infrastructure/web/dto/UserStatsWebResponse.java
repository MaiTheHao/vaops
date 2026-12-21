package c4f.vannang.vaops.module.iam.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "User count statistics for dashboard cards")
public record UserStatsWebResponse(
    @Schema(description = "Total non-deleted users", example = "20")
    long total,

    @Schema(description = "Active users", example = "18")
    long active,

    @Schema(description = "Inactive users", example = "2")
    long inactive
) {}
