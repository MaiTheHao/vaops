package c4f.vannang.vaops.core.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class PasswordEncoderConfigTest {

  @Test
  void argon2EncodesAndMatches() {
    PasswordEncoder encoder = new PasswordEncoderConfig().passwordEncoder();

    String hash = encoder.encode("P@ssw0rd123");

    assertThat(hash).startsWith("$argon2");
    assertThat(encoder.matches("P@ssw0rd123", hash)).isTrue();
  }
}
