package c4f.vannang.vaops.module.iam.internal.dto;

public record CreatePermissionCommand(
    String resource,
    String action,
    String description
) {}
