package io.github.ajaygodbole7.jnanoid;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import java.security.SecureRandom;
import java.util.Locale;
import org.junit.jupiter.api.Test;

/** The shared default random source. */
class DefaultSourceTest {

    @Test
    void isNativePrngOnLinuxAndMacOs() {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        assumeThat(os.contains("linux") || os.contains("mac")).isTrue();

        assertThat(DefaultSource.get().getAlgorithm()).isEqualTo("NativePRNG");
    }

    @Test
    void isOneSharedInstance() {
        assertThat(DefaultSource.get()).isSameAs(DefaultSource.get());
    }

    @Test
    void requestsNativePrngByName() {
        assertThat(DefaultSource.ALGORITHM).isEqualTo("NativePRNG");
    }

    @Test
    void createReturnsTheRequestedAlgorithm() {
        assertThat(DefaultSource.create("SHA1PRNG").getAlgorithm()).isEqualTo("SHA1PRNG");
    }

    @Test
    void createFallsBackToTheJvmDefaultWhenTheAlgorithmIsMissing() {
        assertThat(DefaultSource.create("NoSuchAlgorithm").getAlgorithm()).isEqualTo(new SecureRandom().getAlgorithm());
    }
}
