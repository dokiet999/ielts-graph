package com.ielts.backend.security;

import com.ielts.backend.entity.Users;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;

/**
 * Issues and verifies the access tokens (HS256). The key comes from JWT_SECRET (NFR-02: never in the code).
 * Without it a random key is generated at startup: fine for local runs, but every token is lost on restart.
 */
@Slf4j
@Service
public class JwtTokenService {

    public static final String ISSUER = "ielts-graph";
    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_VERSION = "ver";

    /** HS256 needs a key of at least 256 bits. */
    private static final int MIN_SECRET_BYTES = 32;

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Duration ttl;

    public JwtTokenService(@Value("${app.security.jwt.secret:}") String secret,
                           @Value("${app.security.jwt.ttl:PT8H}") Duration ttl,
                           @Value("${app.security.jwt.allow-random-secret:false}") boolean allowRandomSecret) {
        SecretKey key = new SecretKeySpec(keyBytes(secret, allowRandomSecret), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        NimbusJwtDecoder nimbusDecoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        // Checks exp/nbf (60 s clock skew) and the issuer
        nimbusDecoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(ISSUER));
        this.decoder = nimbusDecoder;
        this.ttl = ttl;
    }

    public IssuedToken issue(Users user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(user.getUsername())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .claim(CLAIM_ROLE, user.getRole().name())
                .claim(CLAIM_VERSION, user.getTokenVersion())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, ttl.toSeconds());
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    private static byte[] keyBytes(String secret, boolean allowRandomSecret) {
        if (secret == null || secret.isBlank()) {
            // Stop at startup: a deployment that forgot the key would otherwise run, and log everyone out on each restart
            if (!allowRandomSecret) {
                throw new IllegalStateException("JWT_SECRET is not set. Set it (at least " + MIN_SECRET_BYTES
                        + " bytes), or set JWT_ALLOW_RANDOM_SECRET=true for a throwaway local run");
            }
            log.warn("JWT_SECRET is not set: using a random key, tokens will not survive a restart");
            byte[] random = new byte[MIN_SECRET_BYTES];
            new SecureRandom().nextBytes(random);
            return random;
        }
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_BYTES + " bytes");
        }
        return bytes;
    }

    public record IssuedToken(String value, long expiresInSeconds) {
    }
}
