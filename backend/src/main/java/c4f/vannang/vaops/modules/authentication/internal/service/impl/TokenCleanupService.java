package c4f.vannang.vaops.modules.authentication.internal.service.impl;

import c4f.vannang.vaops.modules.authentication.internal.repository.RefreshTokenQueryRepository;
import c4f.vannang.vaops.modules.authentication.internal.repository.RevokedAccessTokenQueryRepository;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class TokenCleanupService {

  private static final Duration REFRESH_TOKEN_RETENTION = Duration.ofDays(7);

  private final RefreshTokenQueryRepository refreshTokenQueryRepository;
  private final RevokedAccessTokenQueryRepository revokedAccessTokenQueryRepository;

  @Scheduled(
      fixedDelayString = "${vaops.jobs.token-cleanup.interval-ms:3600000}",
      initialDelayString = "${vaops.jobs.token-cleanup.initial-delay-ms:60000}")
  @Transactional
  public int purgeExpiredTokens() {
    Instant now = Instant.now();
    int refreshDeleted =
        refreshTokenQueryRepository.deleteExpiredBefore(now.minus(REFRESH_TOKEN_RETENTION));
    int revokedDeleted = revokedAccessTokenQueryRepository.deleteExpiredBefore(now);
    int total = refreshDeleted + revokedDeleted;
    log.info(
        "Purged {} expired tokens (refresh={}, revokedAccess={})",
        total,
        refreshDeleted,
        revokedDeleted);
    return total;
  }
}
