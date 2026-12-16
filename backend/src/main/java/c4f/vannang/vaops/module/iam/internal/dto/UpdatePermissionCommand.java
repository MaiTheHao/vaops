package c4f.vannang.vaops.module.iam.internal.dto;

import java.util.UUID;

public record UpdatePermissionCommand(
    UUID id,
    String resource,
    String action,
    String description
) {}
