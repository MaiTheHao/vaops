package c4f.vannang.vaops.modules.authentication.internal.dto;

public record LogoutCommand(String refreshToken, String accessToken) {}
