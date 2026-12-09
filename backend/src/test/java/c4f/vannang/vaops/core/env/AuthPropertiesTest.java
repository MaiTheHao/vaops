package c4f.vannang.vaops.core.env;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AuthPropertiesTest {

    private AuthProperties.Jwt jwt(String accessSecret, String refreshSecret) {
        AuthProperties.Jwt jwt = new AuthProperties.Jwt();
        jwt.setAccessSecret(accessSecret);
        jwt.setRefreshSecret(refreshSecret);
        return jwt;
    }

    @Test
    void isSecretSeparationValid_ShouldFail_WhenSecretsAreEqual() {
        String secret = "XAYszf4TlHIjVGNDWEaKKb1e6ven3vJF4CJBqid0545";

        assertThat(jwt(secret, secret).isSecretSeparationValid()).isFalse();
    }

    @Test
    void isSecretSeparationValid_ShouldPass_WhenSecretsDiffer() {
        assertThat(
                        jwt(
                                        "XAYszf4TlHIjVGNDWEaKKb1e6ven3vJF4CJBqid0545",
                                        "YBYszf4TlHIjVGNDWEaKKb1e6ven3vJF4CJBqid0546")
                                .isSecretSeparationValid())
                .isTrue();
    }

    @Test
    void isSecretSeparationValid_ShouldPass_WhenSecretMissing() {
        assertThat(jwt("XAYszf4TlHIjVGNDWEaKKb1e6ven3vJF4CJBqid0545", null).isSecretSeparationValid())
                .isTrue();
    }
}
