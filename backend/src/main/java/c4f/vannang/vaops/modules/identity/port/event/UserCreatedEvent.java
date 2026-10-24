package c4f.vannang.vaops.modules.identity.port.event;

import java.util.UUID;

public record UserCreatedEvent(
    UUID userId,
    String accountName
) {}
