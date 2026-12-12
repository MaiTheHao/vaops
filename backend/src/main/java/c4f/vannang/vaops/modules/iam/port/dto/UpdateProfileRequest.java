package c4f.vannang.vaops.modules.iam.port.dto;

import java.util.UUID;

public record UpdateProfileRequest(
    UUID userId,
    String displayName,
    String avatarUrl
) {}
