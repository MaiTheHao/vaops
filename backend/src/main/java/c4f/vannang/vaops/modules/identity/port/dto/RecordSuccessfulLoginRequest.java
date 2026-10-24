package c4f.vannang.vaops.modules.identity.port.dto;

import java.util.UUID;

public record RecordSuccessfulLoginRequest(
    UUID userId
) {}
