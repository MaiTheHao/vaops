package c4f.vannang.vaops.modules.iam.internal.dto;

public record RegisterCommand(
    String accountName,
    String password,
    String displayName,
    String avatarUrl
) {}
