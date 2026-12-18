package c4f.vannang.vaops.core.env;

import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import c4f.vannang.vaops.core.constant.AppConstant;

@Data
@Slf4j
@Component
@Validated
@ConfigurationProperties(prefix = "vaops.auth")
public class AuthProperties {

    @Valid
    @NotNull
    private Jwt jwt = new Jwt();

    @NotBlank(message = "vaops.auth.default-role-code is required")
    private String defaultRoleCode = "USER";

    private long refreshGraceWindowSeconds = 30L;

    @PostConstruct
    private void logging() {
        log.debug("AuthProperties: {}", this);
    }

    @Data
    public static class Jwt {
        
        @NotBlank(message = "vaops.auth.jwt.access-secret is required")
        @ToString.Exclude
        private String accessSecret;

        @NotNull(message = "vaops.auth.jwt.access-expiration-ms is required")
        private long accessExpirationMs;

        @NotBlank(message = "vaops.auth.jwt.refresh-secret is required")
        @ToString.Exclude
        private String refreshSecret;

        @NotNull(message = "vaops.auth.jwt.refresh-expiration-ms is required")
        private long refreshExpirationMs;
        
        @NotBlank(message = "vaops.auth.jwt.issuer is required")
        private String issuer = AppConstant.ISSUER;

        @NotBlank(message = "vaops.auth.jwt.audience is required")
        private String audience = "vaops-api";

        @NotBlank
        private String accessKeyId = "access-v1";

        @NotBlank
        private String refreshKeyId = "refresh-v1";

        @ToString.Exclude
        private String previousAccessSecret;

        @ToString.Exclude
        private String previousRefreshSecret;

        @AssertTrue(message = "vaops.auth.jwt refresh-secret must differ from access-secret")
        public boolean isSecretSeparationValid() {
            if (accessSecret == null || accessSecret.isBlank() || refreshSecret == null || refreshSecret.isBlank()) {
                return true;
            }
            return !accessSecret.equals(refreshSecret);
        }

        @Override
        public String toString() {
            return "Jwt{" +
                    "accessSecret='***'" +
                    ", accessExpirationMs=" + accessExpirationMs +
                    ", refreshSecret='***'" +
                    ", refreshExpirationMs=" + refreshExpirationMs +
                    ", issuer='" + issuer + '\'' +
                    ", audience='" + audience + '\'' +
                    '}';
        }
    }
}

