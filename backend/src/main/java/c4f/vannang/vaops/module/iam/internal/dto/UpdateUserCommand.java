package c4f.vannang.vaops.module.iam.internal.dto;

import java.util.Set;
import java.util.UUID;

public record UpdateUserCommand(
    UUID userId,
    String displayName,
    String avatarUrl,
    Boolean active,
    Set<UUID> roleIds,
    UUID actorId
) {}
