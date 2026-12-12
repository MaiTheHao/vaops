package c4f.vannang.vaops.modules.iam.internal.dto;

import java.util.UUID;

public record RegisterCommandResult(
    UUID id,
    String accountName,
    String displayName,
    String avatarUrl
) {}
