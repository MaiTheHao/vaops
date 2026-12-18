package c4f.vannang.vaops.shared.feature.token.provider;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.shared.feature.token.claims.RefreshTokenClaims;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JwtRefreshTokenProviderTest {

  private static final String SECRET = "1234567890123456789012345678901234567890";

  private JwtRefreshTokenProvider provider;

  @BeforeEach
  void setUp() {
    AuthProperties properties = new AuthProperties();
    AuthProperties.Jwt jwt = new AuthProperties.Jwt();
    jwt.setRefreshSecret(SECRET);
    jwt.setRefreshExpirationMs(604800000L);
    jwt.setIssuer("vaops-test");
    jwt.setAudience("vaops-api");
    jwt.setRefreshKeyId("refresh-v1");
    properties.setJwt(jwt);

    provider = new JwtRefreshTokenProvider(properties);
  }

  private Claims parseClaims(String token) {
    return Jwts.parser()
        .verifyWith(Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8)))
        .build()
        .parseSignedClaims(token)
        .getPayload();
  }

  @Test
  @DisplayName("Should generate distinct refresh tokens with non-blank jti when called consecutively")
  void generate_ShouldReturnDistinctTokensWithJti_WhenCalledConsecutively() {
    UUID userId = UUID.randomUUID();
    RefreshTokenClaims claims = new RefreshTokenClaims(userId);

    String first = provider.generate(claims);
    String second = provider.generate(claims);

    assertNotEquals(first, second);
    assertEquals(userId, provider.validate(first).userId());
    assertEquals(userId, provider.validate(second).userId());

    Claims firstClaims = parseClaims(first);
    Claims secondClaims = parseClaims(second);
    assertNotNull(firstClaims.getId());
    assertFalse(firstClaims.getId().isBlank());
    assertNotEquals(firstClaims.getId(), secondClaims.getId());
  }
}
