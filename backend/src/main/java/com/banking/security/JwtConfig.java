package com.banking.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Duration;
import java.util.HexFormat;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;

@Configuration
class JwtConfig {
    @Bean
    SecretKey signingKey(@Value("${app.jwt.secret}") String secret) {
        if (!secret.matches("[a-fA-F0-9]{64}")) {
            throw new IllegalStateException("JWT_SECRET must contain 32 random bytes encoded as hex");
        }
        return new SecretKeySpec(HexFormat.of().parseHex(secret), "HmacSHA256");
    }

    @Bean
    JwtEncoder encoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder decoder(SecretKey key, @Value("${app.jwt.issuer}") String issuer,
                       @Value("${app.jwt.audience}") String audience) {
        var decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(issuer),
                new JwtClaimValidator<Object>("exp", value -> value != null),
                new JwtClaimValidator<java.util.List<String>>("aud", list -> list != null && list.contains(audience)),
                new JwtClaimValidator<String>("sub", JwtConfig::validId)));
        return decoder;
    }

    private static boolean validId(String subject) {
        try {
            return Long.parseLong(subject) > 0;
        } catch (NumberFormatException invalid) {
            return false;
        }
    }
}
