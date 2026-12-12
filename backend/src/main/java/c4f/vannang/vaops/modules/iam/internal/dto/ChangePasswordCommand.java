package c4f.vannang.vaops.modules.iam.internal.dto;

import java.util.UUID;

public record ChangePasswordCommand(UUID userId, String oldPassword, String newPassword) {}
