package c4f.vannang.vaops.modules.identity.port.dto;

import java.util.UUID;

public record UpdateProfileRequest(
    UUID userId,
    String displayName,
    String avatarUrl
) {}
