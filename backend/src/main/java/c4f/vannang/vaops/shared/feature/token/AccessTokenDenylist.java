package c4f.vannang.vaops.shared.feature.token;

import java.time.Instant;
import java.util.UUID;

public interface AccessTokenDenylist {

  boolean isRevoked(String jti);

  void revoke(String jti, UUID userId, Instant expiresAt);
}
