package com.khalid.auth.service;

import com.khalid.auth.AuthProperties;
import com.khalid.auth.domain.RefreshToken;
import com.khalid.auth.domain.RotationResult;
import com.khalid.auth.domain.RotationResult.Reason;
import com.khalid.auth.domain.TokenHasher;
import com.khalid.auth.dto.IssuedRefreshToken;
import com.khalid.auth.repository.RefreshTokenRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);

    private final RefreshTokenRepository tokens;
    private final AuthProperties props;
    private final Clock clock;
    private final Counter reuseDetected;

    public RefreshTokenService(RefreshTokenRepository tokens, AuthProperties props, Clock clock,
            MeterRegistry meters) {
        this.tokens = tokens;
        this.props = props;
        this.clock = clock;
        this.reuseDetected = Counter.builder("auth.refresh.reuse.detected")
                .description("Reuso de refresh token já revogado (revoga todos os tokens do usuário)")
                .register(meters);
    }

    @Transactional
    public IssuedRefreshToken issue(UUID userId) {
        Instant now = clock.instant();
        String raw = TokenHasher.newRawToken();
        Instant expiresAt = now.plus(props.refreshTokenTtl());
        tokens.save(RefreshToken.issue(UUID.randomUUID(), userId, TokenHasher.sha256Hex(raw), now, expiresAt));
        return new IssuedRefreshToken(raw, expiresAt);
    }

    @Transactional
    public RotationResult rotate(String rawToken) {
        Instant now = clock.instant();
        Optional<RefreshToken> found = tokens.findByTokenHash(TokenHasher.sha256Hex(rawToken));
        if (found.isEmpty()) {
            return new RotationResult.Rejected(Reason.NOT_FOUND);
        }
        RefreshToken current = found.get();
        if (current.isExpiredAt(now)) {
            return new RotationResult.Rejected(Reason.EXPIRED);
        }

        UUID newId = UUID.randomUUID();
        if (tokens.revokeIfActive(current.getId(), now, newId) == 1) {
            String raw = TokenHasher.newRawToken();
            Instant expiresAt = now.plus(props.refreshTokenTtl());
            tokens.save(RefreshToken.issue(newId, current.getUserId(), TokenHasher.sha256Hex(raw), now, expiresAt));
            return new RotationResult.Rotated(current.getUserId(), raw, expiresAt);
        }

        tokens.revokeAllActive(current.getUserId(), now);
        reuseDetected.increment();
        log.warn("Reuso de refresh token detectado; tokens do usuário {} revogados", current.getUserId());
        return new RotationResult.Rejected(Reason.REUSE_DETECTED);
    }

    @Transactional
    public void revoke(String rawToken) {
        tokens.findByTokenHash(TokenHasher.sha256Hex(rawToken))
                .ifPresent(token -> tokens.revokeIfActive(token.getId(), clock.instant(), null));
    }
}
