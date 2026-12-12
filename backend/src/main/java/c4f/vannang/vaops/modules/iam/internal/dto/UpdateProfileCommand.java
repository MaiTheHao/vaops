package c4f.vannang.vaops.modules.iam.internal.dto;

import java.util.UUID;

public record UpdateProfileCommand(UUID userId, String displayName, String avatarUrl) {}
