package c4f.vannang.vaops.module.iam.internal.dto;

import java.util.Set;
import java.util.UUID;

public record CreateUserCommand(
    String accountName,
    String rawPassword,
    String displayName,
    String avatarUrl,
    Set<UUID> roleIds,
    Boolean active,
    UUID actorId
) {}
