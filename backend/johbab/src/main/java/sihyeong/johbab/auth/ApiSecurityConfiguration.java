package sihyeong.johbab.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import java.util.List;

@Configuration
public class ApiSecurityConfiguration {
    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, ExternalIdentityRepository identities, SecurityAuthenticationEntryPoint authenticationEntryPoint,
            @Value("${app.auth.issuer-uri:}") String issuer,
            @Value("${app.auth.audience:}") String audience) throws Exception {
        http.exceptionHandling(errors -> errors.authenticationEntryPoint(authenticationEntryPoint))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        if (issuer.isBlank() || audience.isBlank()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll());
        } else {
            JwtDecoder decoder = decoder(issuer, audience);
            http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource.authenticationEntryPoint(authenticationEntryPoint).jwt(jwt -> jwt.decoder(decoder).jwtAuthenticationConverter(token -> {
                    String iss = token.getClaimAsString("iss");
                    String sub = token.getSubject();
                    if (iss == null || sub == null || sub.isBlank()) throw new org.springframework.security.authentication.BadCredentialsException("Invalid identity");
                    var identity = identities.findByIssuerAndSubject(iss, sub).orElseThrow(() -> new org.springframework.security.authentication.BadCredentialsException("Unknown identity"));
                    return new JwtAuthenticationToken(token, List.of(), identity.getMember().getId().toString());
                })));
        }
        return http.build();
    }
    static JwtDecoder decoder(String issuer, String audience) {
        var decoder = NimbusJwtDecoder.withIssuerLocation(issuer).build();
        decoder.setJwtValidator(validators(issuer, audience));
        return decoder;
    }
    static OAuth2TokenValidator<Jwt> validators(String issuer, String audience) {
        OAuth2TokenValidator<Jwt> recipient = token -> token.getAudience() != null && token.getAudience().contains(audience)
            ? OAuth2TokenValidatorResult.success()
            : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid audience", null));
        return new DelegatingOAuth2TokenValidator<>(JwtValidators.createDefaultWithIssuer(issuer), recipient);
    }
}
