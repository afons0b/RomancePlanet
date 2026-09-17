package romance.planet.project.security.token;

import java.util.Arrays;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class RefreshTokenHasherTests {
    private final RefreshTokenHasher hasher = new RefreshTokenHasher();

    @Test
    void matchesKnownSha256Vector() {
        // Public SHA-256 test vector, not a usable refresh credential.
        byte[] expected = HexFormat.of().parseHex("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        byte[] actual = hasher.hash("abc");
        assertThat(actual.length).isEqualTo(32);
        assertThat(Arrays.equals(actual, expected)).as("vetor SHA-256 conhecido").isTrue();
    }

    @Test
    void doesNotTrimChangeCaseOrNormalizeUnicode() {
        assertThat(Arrays.equals(hasher.hash("abc"), hasher.hash(" abc "))).isFalse();
        assertThat(Arrays.equals(hasher.hash("abc"), hasher.hash("ABC"))).isFalse();
        assertThat(Arrays.equals(hasher.hash("é"), hasher.hash("e\u0301"))).isFalse();
    }

    @Test
    void returnedArraysAreIndependent() {
        byte[] first = hasher.hash("abc");
        byte[] expected = first.clone();
        Arrays.fill(first, (byte) 0);
        assertThat(Arrays.equals(hasher.hash("abc"), expected)).isTrue();
    }

    @Test
    void nullInputHasGenericMessage() {
        assertThatNullPointerException().isThrownBy(() -> hasher.hash(null)).withMessage("Refresh token é obrigatório");
    }
}
