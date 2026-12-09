package c4f.vannang.vaops.shared.feature.token.provider;

import c4f.vannang.vaops.core.env.AuthProperties;
import c4f.vannang.vaops.shared.exception.TokenExpiredException;
import c4f.vannang.vaops.shared.exception.UnauthenticatedException;
import c4f.vannang.vaops.shared.feature.token.claims.AccessTokenClaims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtAccessTokenProviderTest {

  private static final String SECRET = "1234567890123456789012345678901234567890";

  private JwtAccessTokenProvider provider;

  @BeforeEach
  void setUp() {
    AuthProperties properties = new AuthProperties();
    AuthProperties.Jwt jwt = new AuthProperties.Jwt();
    jwt.setAccessSecret(SECRET); // 40+ chars secret
    jwt.setAccessExpirationMs(3600000L);
    jwt.setIssuer("vaops-test");
    jwt.setAudience("vaops-api");
    jwt.setAccessKeyId("access-v1");
    properties.setJwt(jwt);

    provider = new JwtAccessTokenProvider(properties);
  }

  private JwtAccessTokenProvider buildProvider(
      String accessSecret, String previousAccessSecret, long expirationMs) {
    AuthProperties properties = new AuthProperties();
    AuthProperties.Jwt jwt = new AuthProperties.Jwt();
    jwt.setAccessSecret(accessSecret);
    jwt.setAccessExpirationMs(expirationMs);
    jwt.setIssuer("vaops-test");
    jwt.setAudience("vaops-api");
    jwt.setAccessKeyId("access-v1");
    jwt.setPreviousAccessSecret(previousAccessSecret);
    properties.setJwt(jwt);
    return new JwtAccessTokenProvider(properties);
  }

  @Test
  @DisplayName("Should generate token with roles and permissions and parse them back")
  void testGenerateAndValidateWithRolesAndPermissions() {
    UUID userId = UUID.randomUUID();
    List<String> roles = List.of("ADMIN", "USER");
    List<String> permissions = List.of("USER:READ", "USER:WRITE");
    AccessTokenClaims claims = new AccessTokenClaims(userId, "john.doe", roles, permissions);

    String token = provider.generate(claims);
    assertNotNull(token);

    AccessTokenClaims validatedClaims = provider.validate(token);
    assertEquals(userId, validatedClaims.userId());
    assertEquals("john.doe", validatedClaims.accountName());
    assertEquals(roles, validatedClaims.roles());
    assertEquals(permissions, validatedClaims.permissions());
  }

  @Test
  @DisplayName("Should embed jti and audience when invoked")
  void generate_ShouldEmbedJtiAndAudience_WhenInvoked() {
    Instant before = Instant.now();
    AccessTokenClaims claims = new AccessTokenClaims(UUID.randomUUID(), "john.doe");

    String token = provider.generate(claims);

    AccessTokenClaims validated = provider.validate(token);
    assertNotNull(validated.jti());
    assertFalse(validated.jti().isBlank());
    assertNotNull(validated.expiresAt());
    assertTrue(!validated.expiresAt().isBefore(before.plusMillis(3600000L).minusSeconds(60)));
  }

  @Test
  @DisplayName("Should throw when audience differs")
  void validate_ShouldThrow_WhenAudienceDiffers() {
    SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    Instant now = Instant.now();
    String foreign = Jwts.builder()
        .issuer("vaops-test")
        .subject("john.doe")
        .id(UUID.randomUUID().toString())
        .audience().add("other-api").and()
        .claim("userId", UUID.randomUUID().toString())
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plusSeconds(600)))
        .signWith(key)
        .compact();

    assertThrows(UnauthenticatedException.class, () -> provider.validate(foreign));
  }

  @Test
  @DisplayName("Should throw when issuer differs")
  void validate_ShouldThrow_WhenIssuerDiffers() {
    SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    Instant now = Instant.now();
    String foreign = Jwts.builder()
        .issuer("foreign-issuer")
        .subject("john.doe")
        .id(UUID.randomUUID().toString())
        .audience().add("vaops-api").and()
        .claim("userId", UUID.randomUUID().toString())
        .issuedAt(Date.from(now))
        .expiration(Date.from(now.plusSeconds(600)))
        .signWith(key)
        .compact();

    assertThrows(UnauthenticatedException.class, () -> provider.validate(foreign));
  }

  @Test
  @DisplayName("Should set kid header to configured access key id")
  void generate_ShouldSetKidHeader() {
    AccessTokenClaims claims = new AccessTokenClaims(UUID.randomUUID(), "john.doe");

    String token = provider.generate(claims);

    SecretKey key = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));
    String kid =
        Jwts.parser()
            .verifyWith(key)
            .build()
            .parseSignedClaims(token)
            .getHeader()
            .getKeyId();
    assertEquals("access-v1", kid);
  }

  @Test
  @DisplayName("Should accept token signed with previous key when configured")
  void validate_ShouldAcceptTokenSignedWithPreviousKey() {
    String oldSecret = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";
    String newSecret = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
    JwtAccessTokenProvider oldProvider = buildProvider(oldSecret, null, 3600000L);
    JwtAccessTokenProvider rotatedProvider = buildProvider(newSecret, oldSecret, 3600000L);

    String token =
        oldProvider.generate(new AccessTokenClaims(UUID.randomUUID(), "john.doe"));

    AccessTokenClaims validated = rotatedProvider.validate(token);
    assertNotNull(validated);
    assertEquals("john.doe", validated.accountName());
  }

  @Test
  @DisplayName("Should reject token signed with unknown key when no previous key configured")
  void validate_ShouldRejectTokenSignedWithUnknownKey() {
    String unknownSecret = "cccccccccccccccccccccccccccccccccccccccc";
    JwtAccessTokenProvider unknownProvider = buildProvider(unknownSecret, null, 3600000L);

    String token =
        unknownProvider.generate(new AccessTokenClaims(UUID.randomUUID(), "john.doe"));

    assertThrows(UnauthenticatedException.class, () -> provider.validate(token));
  }

  @Test
  @DisplayName("Should keep TokenExpiredException for expired previous-key token")
  void validate_ShouldKeepTokenExpiredException_WhenPreviousKeyTokenIsExpired() {
    String oldSecret = "dddddddddddddddddddddddddddddddddddddddd";
    String newSecret = "eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee";
    JwtAccessTokenProvider expiredOldProvider = buildProvider(oldSecret, null, -1000L);
    JwtAccessTokenProvider rotatedProvider = buildProvider(newSecret, oldSecret, 3600000L);

    String token =
        expiredOldProvider.generate(new AccessTokenClaims(UUID.randomUUID(), "john.doe"));

    assertThrows(TokenExpiredException.class, () -> rotatedProvider.validate(token));
  }
}