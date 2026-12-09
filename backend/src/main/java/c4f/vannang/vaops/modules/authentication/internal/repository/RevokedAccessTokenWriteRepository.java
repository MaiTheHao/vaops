package c4f.vannang.vaops.modules.authentication.internal.repository;

import java.util.UUID;

import c4f.vannang.vaops.modules.authentication.internal.domain.RevokedAccessToken;
import c4f.vannang.vaops.shared.repository.BaseWriteRepository;
import java.time.Instant;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RevokedAccessTokenWriteRepository
    extends BaseWriteRepository<RevokedAccessToken, UUID> {

  @Modifying
  @Query(
      value =
          "INSERT INTO revoked_access_tokens (id, jti, user_id, expires_at, revoked_at) VALUES (gen_random_uuid(), :jti, :userId, :expiresAt, :revokedAt) ON CONFLICT (jti) DO NOTHING",
      nativeQuery = true)
  int insertIfAbsent(
      @Param("jti") String jti,
      @Param("userId") UUID userId,
      @Param("expiresAt") Instant expiresAt,
      @Param("revokedAt") Instant revokedAt);
}
