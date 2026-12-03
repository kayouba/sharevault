package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class IpHasherTest {

    private static final String SALT = "test-salt-with-at-least-32-characters";

    private final IpHasher hasher = new IpHasher(SALT);

    @Test
    void sameIpGivesSameHash() {
        assertThat(hasher.hash("203.0.113.7")).isEqualTo(hasher.hash("203.0.113.7"));
    }

    @Test
    void hashIsHexAndNeverContainsTheIp() {
        assertThat(hasher.hash("203.0.113.7")).matches("[0-9a-f]{64}").doesNotContain("203.0.113.7");
    }

    @Test
    void differentSaltGivesDifferentHash() {
        IpHasher other = new IpHasher("another-salt-with-at-least-32-characters");
        assertThat(other.hash("203.0.113.7")).isNotEqualTo(hasher.hash("203.0.113.7"));
    }

    @Test
    void rejectsMissingOrShortSalt() {
        assertThatThrownBy(() -> new IpHasher("short")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> new IpHasher(null)).isInstanceOf(IllegalStateException.class);
    }
}
