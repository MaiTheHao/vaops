package c4f.vannang.vaops.core.security;

import java.util.UUID;

public interface UserAvailabilityChecker {

  void checkAvailable(UUID userId);
}
