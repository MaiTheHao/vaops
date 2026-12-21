package c4f.vannang.vaops.module.iam.infrastructure.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Request body for updating user profile information")
public record PutUpdateProfileWebRequest(

    @Schema(description = "User display name", example = "John Doe")
    @NotBlank(message = "Display name is required")
    @Size(max = 256, message = "Display name must not exceed 256 characters")
    String displayName,

    @Schema(description = "User avatar image URL; null or blank clears the avatar", example = "https://example.com/avatar.jpg")
    @Size(max = 1024, message = "Avatar URL must not exceed 1024 characters")
    String avatarUrl) {}
