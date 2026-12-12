package c4f.vannang.vaops.modules.iam.port.dto;

import java.util.UUID;

public record ToggleUserStatusRequest(
    UUID userId,
    boolean active
) {}
