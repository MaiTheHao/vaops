package c4f.vannang.vaops.module.iam.internal.dto;

public record RegisterUserCommand(
    String accountName,
    String rawPassword,
    String displayName,
    String avatarUrl
) {}
