package c4f.vannang.vaops.modules.identity.port.dto;

public record RegisterRequest(
    String accountName,
    String rawPassword,
    String displayName,
    String avatarUrl
) {}
