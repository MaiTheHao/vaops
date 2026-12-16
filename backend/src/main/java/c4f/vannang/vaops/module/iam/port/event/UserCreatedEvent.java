package c4f.vannang.vaops.module.iam.port.event;

import java.util.UUID;

public record UserCreatedEvent(
    UUID userId,
    String accountName
) {}
