package c4f.vannang.vaops.modules.authentication.internal.domain;

import java.time.Instant;
import java.util.UUID;

import c4f.vannang.vaops.shared.base.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "revoked_access_tokens",
    uniqueConstraints = @UniqueConstraint(name = "uq_revoked_access_tokens_jti", columnNames = "jti"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RevokedAccessToken extends BaseEntity {

  @Column(name = "jti", nullable = false, length = 64)
  private String jti;

  @Column(name = "user_id", nullable = false)
  private UUID userId;

  @Column(name = "expires_at", nullable = false)
  private Instant expiresAt;

  @Column(name = "revoked_at", nullable = false)
  private Instant revokedAt;

  public static RevokedAccessToken create(String jti, UUID userId, Instant expiresAt) {
    RevokedAccessToken token = new RevokedAccessToken();
    token.jti = jti;
    token.userId = userId;
    token.expiresAt = expiresAt;
    token.revokedAt = Instant.now();
    return token;
  }

  public boolean isExpired() {
    return Instant.now().isAfter(this.expiresAt);
  }
}
