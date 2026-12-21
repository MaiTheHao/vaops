package c4f.vannang.vaops.module.iam.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

@Schema(description = "Lightweight role reference used in user responses and selects")
public record RoleSummaryWebResponse(
    @Schema(description = "Unique role ID", example = "a0000000-0000-0000-0000-000000000002")
    UUID id,

    @Schema(description = "Role code identifier", example = "ADMIN")
    String code,

    @Schema(description = "Role description", example = "System Administrator with management access")
    String description
) {}
