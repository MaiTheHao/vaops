package c4f.vannang.vaops.shared.feature.token.claims;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AccessTokenClaims(
    UUID userId,
    String accountName,
    List<String> roles,
    List<String> permissions,
    String jti,
    Instant expiresAt
) implements TokenClaims {

  public AccessTokenClaims {
    roles = roles == null ? List.of() : roles;
    permissions = permissions == null ? List.of() : permissions;
  }

  public AccessTokenClaims(UUID userId, String accountName, List<String> roles, List<String> permissions) {
    this(userId, accountName, roles, permissions, null, null);
  }

  public AccessTokenClaims(UUID userId, String accountName) {
    this(userId, accountName, List.of(), List.of());
  }
}