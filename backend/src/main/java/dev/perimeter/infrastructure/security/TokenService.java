package dev.perimeter.infrastructure.security;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import dev.perimeter.core.entity.Role;
import dev.perimeter.core.entity.User;
import dev.perimeter.infrastructure.properties.AppProperties;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.stereotype.Component;

@Component
public class TokenService {

    public static final String ROLE_CLAIM = "role";
    private static final int MIN_SECRET_BYTES = 32;
    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Duration ttl;
    private final Clock clock;

    public TokenService(AppProperties properties, Clock clock) throws IOException {
        SecretKey key = readKey(properties.jwtSecretFile());
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(key));
        this.decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        this.ttl = properties.tokenTtl();
        this.clock = clock;
    }

    public String issue(User user) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.username())
                .claim(ROLE_CLAIM, user.role().name())
                .issuedAt(now)
                .expiresAt(now.plus(ttl))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    public long ttlSeconds() {
        return ttl.toSeconds();
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    public static User toUser(Jwt jwt) {
        return new User(jwt.getSubject(), Role.valueOf(jwt.getClaimAsString(ROLE_CLAIM)));
    }

    private static SecretKey readKey(String file) throws IOException {
        if (file == null || file.isBlank()) {
            throw new IllegalStateException("JWT_SECRET_FILE is not set");
        }
        byte[] secret = Files.readString(Path.of(file)).strip().getBytes(StandardCharsets.UTF_8);
        if (secret.length < MIN_SECRET_BYTES) {
            throw new IllegalStateException("The JWT secret must be at least " + MIN_SECRET_BYTES + " bytes");
        }
        return new SecretKeySpec(secret, HMAC_ALGORITHM);
    }
}
