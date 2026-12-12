package c4f.vannang.vaops.modules.iam.internal.dto;

public record CreatePermissionCommand(
    String resource,
    String action,
    String description
) {}
