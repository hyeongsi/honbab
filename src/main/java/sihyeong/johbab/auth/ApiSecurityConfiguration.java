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
import org.springframework.core.annotation.Order;

@Configuration
public class ApiSecurityConfiguration {
    @Bean
    @Order(0)
    SecurityFilterChain webSecurity(HttpSecurity http) throws Exception {
        http.securityMatcher(sihyeong.johbab.web.WebRoutes::isPublicRequest)
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
    @Bean
    @Order(1)
    SecurityFilterChain registrationSecurity(HttpSecurity http, SecurityAuthenticationEntryPoint authenticationEntryPoint,
            @Value("${app.auth.issuer-uri:}") String issuer,
            @Value("${app.auth.audience:}") String audience,
            @Value("${app.auth.cognito-client-id:}") String clientId) throws Exception {
        http.securityMatcher("/api/v1/auth/registration")
            .exceptionHandling(errors -> errors.authenticationEntryPoint(authenticationEntryPoint))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        if (issuer.isBlank() || audience.isBlank() || clientId.isBlank()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll());
        } else {
            http.authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource.authenticationEntryPoint(authenticationEntryPoint)
                    .jwt(jwt -> jwt.decoder(cognitoDecoder(issuer, audience, clientId))));
        }
        return http.build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain apiSecurity(HttpSecurity http, ExternalIdentityRepository identities, SecurityAuthenticationEntryPoint authenticationEntryPoint,
            @Value("${app.auth.issuer-uri:}") String issuer,
            @Value("${app.auth.audience:}") String audience,
            @Value("${app.auth.cognito-client-id:}") String clientId) throws Exception {
        http.exceptionHandling(errors -> errors.authenticationEntryPoint(authenticationEntryPoint))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
        if (issuer.isBlank() || audience.isBlank() || clientId.isBlank()) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().denyAll());
        } else {
            JwtDecoder decoder = cognitoDecoder(issuer, audience, clientId);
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
    static JwtDecoder cognitoDecoder(String issuer, String audience, String clientId) {
        var decoder = NimbusJwtDecoder.withIssuerLocation(issuer).build();
        decoder.setJwtValidator(cognitoValidators(issuer, audience, clientId));
        return decoder;
    }
    static OAuth2TokenValidator<Jwt> cognitoValidators(String issuer, String audience, String clientId) {
        OAuth2TokenValidator<Jwt> usage = token ->
            token.getExpiresAt() != null && token.getSubject() != null && !token.getSubject().isBlank()
                && "access".equals(token.getClaimAsString("token_use")) && clientId.equals(token.getClaimAsString("client_id"))
                ? OAuth2TokenValidatorResult.success()
                : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Invalid token usage or client", null));
        return new DelegatingOAuth2TokenValidator<>(validators(issuer, audience), usage);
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
