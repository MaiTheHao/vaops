package c4f.vannang.vaops.module.iam.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Schema(description = "User profile response details")
public record ProfileWebResponse(
    @Schema(description = "Unique user ID", example = "123e4567-e89b-12d3-a456-426614174000")
    UUID id,

    @Schema(description = "Account username", example = "john_doe")
    String accountName,

    @Schema(description = "User display name", example = "John Doe")
    String displayName,

    @Schema(description = "Avatar image URL", example = "https://example.com/avatar.jpg")
    String avatarUrl,

    @Schema(description = "Whether the user account is active", example = "true")
    boolean active,

    @Schema(description = "Role codes assigned to the user", example = "[\"ADMIN\"]")
    List<String> roles,

    @Schema(description = "Effective permission codes assigned to the user", example = "[\"USER:READ\",\"PROFILE:UPDATE\"]")
    List<String> permissions,

    @Schema(description = "Timestamp of last successful login", example = "2026-08-09T10:00:00Z")
    Instant lastLoginAt,

    @Schema(description = "Account creation timestamp", example = "2026-01-01T00:00:00Z")
    Instant createdAt,

    @Schema(description = "Account last updated timestamp", example = "2026-08-09T12:00:00Z")
    Instant updatedAt
) {

  public ProfileWebResponse {
    roles = roles == null ? List.of() : List.copyOf(roles);
    permissions = permissions == null ? List.of() : List.copyOf(permissions);
  }
}
