package c4f.vannang.vaops.modules.iam.internal.dto;

import java.util.UUID;

public record SoftDeleteUserCommand(UUID userId, UUID deletedBy) {}
