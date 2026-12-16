package c4f.vannang.vaops.module.iam.internal.dto;

import java.util.UUID;

public record SoftDeleteUserCommand(UUID userId, UUID deletedBy) {}
