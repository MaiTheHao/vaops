package c4f.vannang.vaops.modules.authentication.internal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import c4f.vannang.vaops.modules.authentication.internal.repository.RefreshTokenQueryRepository;
import c4f.vannang.vaops.modules.authentication.internal.repository.RevokedAccessTokenQueryRepository;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TokenCleanupServiceTest {

  @Mock private RefreshTokenQueryRepository refreshTokenQueryRepository;
  @Mock private RevokedAccessTokenQueryRepository revokedAccessTokenQueryRepository;

  @InjectMocks private TokenCleanupService service;

  @Test
  void purgeExpiredTokens_ShouldDeleteWithExpectedCutoff() {
    Instant before = Instant.now();
    when(refreshTokenQueryRepository.deleteExpiredBefore(any(Instant.class))).thenReturn(0);
    when(revokedAccessTokenQueryRepository.deleteExpiredBefore(any(Instant.class))).thenReturn(0);

    service.purgeExpiredTokens();

    ArgumentCaptor<Instant> cutoffCaptor = ArgumentCaptor.forClass(Instant.class);
    verify(refreshTokenQueryRepository).deleteExpiredBefore(cutoffCaptor.capture());
    Instant cutoff = cutoffCaptor.getValue();
    assertThat(Duration.between(cutoff, before))
        .isGreaterThanOrEqualTo(Duration.ofDays(7))
        .isLessThan(Duration.ofDays(7).plusMinutes(1));
  }

  @Test
  void purgeExpiredTokens_ShouldDeleteRevokedAccessTokensWithNow() {
    Instant before = Instant.now();
    when(refreshTokenQueryRepository.deleteExpiredBefore(any(Instant.class))).thenReturn(1);
    when(revokedAccessTokenQueryRepository.deleteExpiredBefore(any(Instant.class))).thenReturn(2);

    int total = service.purgeExpiredTokens();

    assertThat(total).isEqualTo(3);
    ArgumentCaptor<Instant> cutoffCaptor = ArgumentCaptor.forClass(Instant.class);
    verify(revokedAccessTokenQueryRepository).deleteExpiredBefore(cutoffCaptor.capture());
    Instant cutoff = cutoffCaptor.getValue();
    assertThat(Duration.between(cutoff, Instant.now())).isLessThan(Duration.ofMinutes(1));
    assertThat(cutoff).isBeforeOrEqualTo(Instant.now());
    assertThat(cutoff).isAfterOrEqualTo(before.minus(Duration.ofMinutes(1)));
  }
}
