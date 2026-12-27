package sihyeong.johbab.auth;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
class ApiSecurityConfigurationTest {
    private Jwt token(String issuer, String audience, Instant expiry) {
        return Jwt.withTokenValue("test").header("alg","RS256").issuer(issuer).subject("subject").audience(List.of(audience)).issuedAt(expiry.minusSeconds(3600)).expiresAt(expiry).build();
    }
    @Test void validatesIssuerAudienceAndExpiration() {
        var validator=ApiSecurityConfiguration.validators("https://issuer.example", "johbab-api");
        assertFalse(validator.validate(token("https://issuer.example","johbab-api",Instant.now().plusSeconds(60))).hasErrors());
        assertTrue(validator.validate(token("https://other.example","johbab-api",Instant.now().plusSeconds(60))).hasErrors());
        assertTrue(validator.validate(token("https://issuer.example","other-api",Instant.now().plusSeconds(60))).hasErrors());
        assertTrue(validator.validate(token("https://issuer.example","johbab-api",Instant.now().minusSeconds(120))).hasErrors());
    }
}
