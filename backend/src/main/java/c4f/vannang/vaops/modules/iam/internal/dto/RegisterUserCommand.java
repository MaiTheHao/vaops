package c4f.vannang.vaops.modules.iam.internal.dto;

public record RegisterUserCommand(
    String accountName,
    String rawPassword,
    String displayName,
    String avatarUrl
) {}
