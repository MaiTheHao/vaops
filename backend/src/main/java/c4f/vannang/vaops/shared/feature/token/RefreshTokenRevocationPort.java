package c4f.vannang.vaops.shared.feature.token;

import java.util.UUID;

public interface RefreshTokenRevocationPort {

  void revokeAllForUser(UUID userId);
}
