package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import pro.kayouba.sharevault.domain.AccessOutcome;

class AccessEvaluatorTest {

    private static final Instant NOW = Instant.parse("2026-11-30T12:00:00Z");
    private static final PasswordEncoder ENCODER = new BCryptPasswordEncoder(4);
    private static final String PASSWORD_HASH = ENCODER.encode("s3cret");

    private final AccessEvaluator evaluator = new AccessEvaluator(Clock.fixed(NOW, ZoneOffset.UTC), ENCODER);

    private static LinkSnapshot link(boolean revoked, Instant expiresAt, Integer maxViews, int viewCount,
                                     String passwordHash) {
        return new LinkSnapshot(revoked, expiresAt, maxViews, viewCount, passwordHash);
    }

    private static LinkSnapshot unconstrained() {
        return link(false, null, null, 0, null);
    }

    @Test
    void grantsValidLinkWithoutConstraint() {
        assertThat(evaluator.evaluate(unconstrained(), null)).isEqualTo(AccessOutcome.GRANTED);
    }

    @Test
    void refusesLinkExpiredOneSecondAgo() {
        LinkSnapshot link = link(false, NOW.minusSeconds(1), null, 0, null);
        assertThat(evaluator.evaluate(link, null)).isEqualTo(AccessOutcome.EXPIRED);
    }

    @Test
    void refusesLinkExpiringExactlyNow() {
        LinkSnapshot link = link(false, NOW, null, 0, null);
        assertThat(evaluator.evaluate(link, null)).isEqualTo(AccessOutcome.EXPIRED);
    }

    @Test
    void grantsLinkExpiringInOneSecond() {
        LinkSnapshot link = link(false, NOW.plusSeconds(1), null, 0, null);
        assertThat(evaluator.evaluate(link, null)).isEqualTo(AccessOutcome.GRANTED);
    }

    @Test
    void refusesWhenQuotaExactlyReached() {
        LinkSnapshot link = link(false, null, 3, 3, null);
        assertThat(evaluator.evaluate(link, null)).isEqualTo(AccessOutcome.QUOTA_EXCEEDED);
    }

    @Test
    void grantsWhenOneViewRemains() {
        LinkSnapshot link = link(false, null, 3, 2, null);
        assertThat(evaluator.evaluate(link, null)).isEqualTo(AccessOutcome.GRANTED);
    }

    @Test
    void refusesRevokedLink() {
        LinkSnapshot link = link(true, null, null, 0, null);
        assertThat(evaluator.evaluate(link, null)).isEqualTo(AccessOutcome.REVOKED);
    }

    @Test
    void grantsWithCorrectPassword() {
        LinkSnapshot link = link(false, null, null, 0, PASSWORD_HASH);
        assertThat(evaluator.evaluate(link, "s3cret")).isEqualTo(AccessOutcome.GRANTED);
    }

    @Test
    void refusesWithWrongPassword() {
        LinkSnapshot link = link(false, null, null, 0, PASSWORD_HASH);
        assertThat(evaluator.evaluate(link, "wrong")).isEqualTo(AccessOutcome.BAD_PASSWORD);
    }

    @Test
    void refusesWithMissingPasswordOnProtectedLink() {
        LinkSnapshot link = link(false, null, null, 0, PASSWORD_HASH);
        assertThat(evaluator.evaluate(link, null)).isEqualTo(AccessOutcome.BAD_PASSWORD);
    }

    @Test
    void revocationTakesPrecedenceOverExpiration() {
        LinkSnapshot link = link(true, NOW.minusSeconds(60), null, 0, null);
        assertThat(evaluator.evaluate(link, null)).isEqualTo(AccessOutcome.REVOKED);
    }

    @Test
    void quotaIsCheckedBeforePassword() {
        LinkSnapshot link = link(false, null, 1, 1, PASSWORD_HASH);
        assertThat(evaluator.evaluate(link, "wrong")).isEqualTo(AccessOutcome.QUOTA_EXCEEDED);
    }

    @Test
    void refusesUnknownToken() {
        assertThat(evaluator.evaluate(null, null)).isEqualTo(AccessOutcome.NOT_FOUND);
    }
}
