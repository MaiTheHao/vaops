package c4f.vannang.vaops.module.iam.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

@Schema(description = "Request body for updating a user account; omitted fields stay unchanged")
public record UpdateUserWebRequestDto(
    @Schema(description = "Display name; null keeps current value, empty string clears it", example = "Nguyễn Văn A")
    @Size(max = 256, message = "displayName must not exceed 256 characters")
    String displayName,

    @Schema(description = "Avatar image URL; null keeps current value, empty string clears it", example = "https://example.com/avatar.jpg")
    @Size(max = 1024, message = "avatarUrl must not exceed 1024 characters")
    String avatarUrl,

    @Schema(description = "Active status; null keeps current value", example = "true")
    Boolean active,

    @Schema(description = "Full replacement set of role IDs; null keeps current roles, empty array removes all roles")
    Set<UUID> roleIds
) {}
