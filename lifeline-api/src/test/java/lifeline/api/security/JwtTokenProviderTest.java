package lifeline.api.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;

class JwtTokenProviderTest {

    private static final String SECRET = "LifeLineRaktSetuSecretKeyMustBeAtLeast256BitsLongForHMACSHA256Security2026";

    @Test
    @DisplayName("SRS AUTH-2: Default JWT lifetime from application.yml is 2 hours (7,200,000 ms)")
    void defaultExpirationIsTwoHours() {
        JwtTokenProvider provider = new JwtTokenProvider(SECRET, JwtTokenProvider.DEFAULT_EXPIRATION_MS);
        assertThat(provider.getExpirationMs()).isEqualTo(7_200_000L);

        String token = provider.generateToken("staff_central", "BANK_STAFF");
        assertThat(provider.validateToken(token)).isTrue();
        Date iat = provider.getIssuedAtFromToken(token);
        Date exp = provider.getExpirationFromToken(token);
        assertThat(exp.getTime() - iat.getTime()).isEqualTo(7_200_000L);
    }

    @Test
    @DisplayName("JWT lifetime is configurable and rejects expired tokens")
    void configurableLifetimeAndExpiryValidation() {
        JwtTokenProvider custom = new JwtTokenProvider(SECRET, 300_000L);
        String token = custom.generateToken("donor_arjun", "DONOR");
        Date iat = custom.getIssuedAtFromToken(token);
        Date exp = custom.getExpirationFromToken(token);
        assertThat(exp.getTime() - iat.getTime()).isEqualTo(300_000L);

        JwtTokenProvider expired = new JwtTokenProvider(SECRET, -1_000L);
        String expiredToken = expired.generateToken("donor_arjun", "DONOR");
        assertThat(expired.validateToken(expiredToken)).isFalse();
    }

    @Nested
    @SpringBootTest(classes = JwtTokenProvider.class)
    @TestPropertySource(properties = {
        "lifeline.jwt.expiration-ms=3600000"
    })
    class SpringConfigurablePropertyTest {

        @Autowired
        private JwtTokenProvider provider;

        @Test
        @DisplayName("Spring Boot property lifeline.jwt.expiration-ms overrides default")
        void springPropertyOverridesDefault() {
            assertThat(provider.getExpirationMs()).isEqualTo(3_600_000L);
        }
    }
}
