package pro.kayouba.sharevault.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TokenGeneratorTest {

    private static final int DRAWS = 10_000;

    private final TokenGenerator generator = new TokenGenerator();

    @Test
    void tokenEncodes32BytesWithoutPadding() {
        assertThat(generator.generate()).hasSize(43);
    }

    @Test
    void tokenUsesOnlyUrlSafeCharacters() {
        assertThat(generator.generate()).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void noDuplicateOverTenThousandDraws() {
        Set<String> tokens = new HashSet<>();
        for (int i = 0; i < DRAWS; i++) {
            tokens.add(generator.generate());
        }
        assertThat(tokens).hasSize(DRAWS);
    }
}
