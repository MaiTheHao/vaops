package c4f.vannang.vaops.modules.iam.port.dto;

public record RegisterRequest(
    String accountName,
    String rawPassword,
    String displayName,
    String avatarUrl
) {}
