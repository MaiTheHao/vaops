package c4f.vannang.vaops.modules.authentication.internal.repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import c4f.vannang.vaops.modules.authentication.internal.domain.RevokedAccessToken;
import c4f.vannang.vaops.shared.repository.BaseQueryRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RevokedAccessTokenQueryRepository
    extends BaseQueryRepository<RevokedAccessToken, UUID> {

  Optional<RevokedAccessToken> findByJti(String jti);

  @Modifying
  @Query("DELETE FROM RevokedAccessToken r WHERE r.expiresAt < :cutoff")
  int deleteExpiredBefore(@Param("cutoff") Instant cutoff);
}
