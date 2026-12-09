package c4f.vannang.vaops.modules.authentication.internal.service.impl;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import c4f.vannang.vaops.modules.authentication.internal.domain.RefreshToken;
import c4f.vannang.vaops.modules.authentication.internal.repository.RefreshTokenQueryRepository;
import c4f.vannang.vaops.modules.authentication.internal.repository.RefreshTokenWriteRepository;
import c4f.vannang.vaops.modules.authentication.internal.repository.RevokedAccessTokenQueryRepository;
import c4f.vannang.vaops.modules.authentication.internal.repository.RevokedAccessTokenWriteRepository;
import c4f.vannang.vaops.shared.feature.token.AccessTokenDenylist;
import c4f.vannang.vaops.shared.feature.token.RefreshTokenRevocationPort;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class TokenRevocationServiceImpl
    implements AccessTokenDenylist, RefreshTokenRevocationPort {

  private final RevokedAccessTokenQueryRepository revokedAccessTokenQueryRepository;
  private final RevokedAccessTokenWriteRepository revokedAccessTokenWriteRepository;
  private final RefreshTokenQueryRepository refreshTokenQueryRepository;
  private final RefreshTokenWriteRepository refreshTokenWriteRepository;

  @Override
  @Transactional(readOnly = true)
  public boolean isRevoked(String jti) {
    return revokedAccessTokenQueryRepository.findByJti(jti).isPresent();
  }

  @Override
  public void revoke(String jti, UUID userId, Instant expiresAt) {
    if (jti == null || jti.isBlank()) {
      return;
    }
    revokedAccessTokenWriteRepository.insertIfAbsent(jti, userId, expiresAt, Instant.now());
  }

  @Override
  public void revokeAllForUser(UUID userId) {
    List<RefreshToken> activeTokens =
        refreshTokenQueryRepository.findValidRefreshTokensByUserId(userId);
    activeTokens.forEach(RefreshToken::revoke);
    refreshTokenWriteRepository.saveAll(activeTokens);
  }
}
