package c4f.vannang.vaops.modules.iam.port.dto;

import java.util.UUID;

public record ChangePasswordRequest(
    UUID userId,
    String oldPassword,
    String newPassword
) {}
