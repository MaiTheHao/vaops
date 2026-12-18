package c4f.vannang.vaops.module.iam.internal.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import c4f.vannang.vaops.module.iam.internal.domain.RefreshToken;
import c4f.vannang.vaops.module.iam.internal.repository.RefreshTokenQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.RefreshTokenWriteRepository;
import c4f.vannang.vaops.module.iam.internal.repository.RevokedAccessTokenQueryRepository;
import c4f.vannang.vaops.module.iam.internal.repository.RevokedAccessTokenWriteRepository;

@ExtendWith(MockitoExtension.class)
class TokenRevocationServiceTest {

  @Mock private RevokedAccessTokenQueryRepository revokedAccessTokenQueryRepository;
  @Mock private RevokedAccessTokenWriteRepository revokedAccessTokenWriteRepository;
  @Mock private RefreshTokenQueryRepository refreshTokenQueryRepository;
  @Mock private RefreshTokenWriteRepository refreshTokenWriteRepository;

  @InjectMocks private TokenRevocationServiceImpl service;

  @Test
  void revoke_ShouldNotTouchRepository_WhenJtiIsBlank() {
    service.revoke("  ", UUID.randomUUID(), Instant.now().plusSeconds(900));

    verifyNoInteractions(revokedAccessTokenQueryRepository);
    verifyNoInteractions(revokedAccessTokenWriteRepository);
  }

  @Test
  void revoke_ShouldUseIdempotentInsert_WhenJtiPresent() {
    String jti = UUID.randomUUID().toString();
    UUID userId = UUID.randomUUID();
    Instant expiresAt = Instant.now().plusSeconds(900);

    service.revoke(jti, userId, expiresAt);

    verify(revokedAccessTokenWriteRepository)
        .insertIfAbsent(eq(jti), eq(userId), eq(expiresAt), any(Instant.class));
    verify(revokedAccessTokenQueryRepository, never()).existsByJti(any());
  }

  @Test
  void revoke_ShouldNotThrow_WhenJtiAlreadyExists() {
    String jti = UUID.randomUUID().toString();
    UUID userId = UUID.randomUUID();
    Instant expiresAt = Instant.now().plusSeconds(900);
    when(revokedAccessTokenWriteRepository.insertIfAbsent(
            eq(jti), eq(userId), eq(expiresAt), any(Instant.class)))
        .thenReturn(0);

    assertThatNoException().isThrownBy(() -> service.revoke(jti, userId, expiresAt));
  }

  @Test
  void isRevoked_ShouldReturnTrue_WhenJtiExists() {
    String jti = UUID.randomUUID().toString();
    when(revokedAccessTokenQueryRepository.existsByJti(jti)).thenReturn(true);

    assertThat(service.isRevoked(jti)).isTrue();
  }

  @Test
  void isRevoked_ShouldReturnFalse_WhenJtiIsAbsent() {
    String jti = UUID.randomUUID().toString();
    when(revokedAccessTokenQueryRepository.existsByJti(jti)).thenReturn(false);

    assertThat(service.isRevoked(jti)).isFalse();
  }

  @Test
  void revokeAllForUser_ShouldRevokeEveryValidToken_WhenUserHasTokens() {
    UUID userId = UUID.randomUUID();
    RefreshToken first = RefreshToken.create(userId, "hash-1", Instant.now().plusSeconds(3600));
    RefreshToken second = RefreshToken.create(userId, "hash-2", Instant.now().plusSeconds(3600));

    when(refreshTokenQueryRepository.findValidRefreshTokensByUserId(userId))
        .thenReturn(List.of(first, second));

    service.revokeAllForUser(userId);

    assertThat(first.isRevoked()).isTrue();
    assertThat(second.isRevoked()).isTrue();
    verify(refreshTokenWriteRepository).saveAll(List.of(first, second));
  }
}
