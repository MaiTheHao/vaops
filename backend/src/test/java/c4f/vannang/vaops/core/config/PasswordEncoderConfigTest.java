package c4f.vannang.vaops.core.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordEncoderConfigTest {

  @Test
  void encodeUsesArgon2Prefix_andDoesNotUpgrade() {
    PasswordEncoder encoder = new PasswordEncoderConfig().passwordEncoder();

    String hash = encoder.encode("P@ssw0rd123");

    assertThat(hash).startsWith("{argon2}$argon2id$");
    assertThat(encoder.matches("P@ssw0rd123", hash)).isTrue();
    assertThat(encoder.upgradeEncoding(hash)).isFalse();
  }

  @Test
  void matchesLegacyUnprefixedBcrypt_andUpgradeRequired() {
    PasswordEncoder encoder = new PasswordEncoderConfig().passwordEncoder();
    String legacyHash = new BCryptPasswordEncoder().encode("P@ssw0rd123");

    assertThat(legacyHash).startsWith("$2a$10$");
    assertThat(encoder.matches("P@ssw0rd123", legacyHash)).isTrue();
    assertThat(encoder.upgradeEncoding(legacyHash)).isTrue();
  }

  @Test
  void matchesPrefixedBcrypt_andUpgradeRequired() {
    PasswordEncoder encoder = new PasswordEncoderConfig().passwordEncoder();
    String bcryptHash = "{bcrypt}" + new BCryptPasswordEncoder().encode("P@ssw0rd123");

    assertThat(encoder.matches("P@ssw0rd123", bcryptHash)).isTrue();
    assertThat(encoder.upgradeEncoding(bcryptHash)).isTrue();
  }
}
