package c4f.vannang.vaops.module.iam.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;
import java.util.UUID;

@Schema(description = "Request body for creating a user account")
public record CreateUserWebRequestDto(
    @Schema(description = "Unique account username", example = "nguyen.van.a")
    @NotBlank(message = "accountName is required")
    @Size(max = 256, message = "accountName must not exceed 256 characters")
    String accountName,

    @Schema(description = "Initial password", example = "User@123")
    @NotBlank(message = "password is required")
    @Size(min = 8, max = 256, message = "password must be between 8 and 256 characters")
    String password,

    @Schema(description = "Display name", example = "Nguyễn Văn A")
    @Size(max = 256, message = "displayName must not exceed 256 characters")
    String displayName,

    @Schema(description = "Avatar image URL", example = "https://example.com/avatar.jpg")
    @Size(max = 1024, message = "avatarUrl must not exceed 1024 characters")
    String avatarUrl,

    @Schema(description = "Optional role IDs to assign; omitted or empty assigns the default USER role")
    Set<UUID> roleIds,

    @Schema(description = "Whether the account is active; omitted defaults to true", example = "true")
    Boolean active
) {}
