package romance.planet.project.security.principal;

import java.util.HashSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import romance.planet.project.domain.user.UserStatus;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;

class LocalUserPrincipalTests {
    private static final String HASH = "$2a$10$" + "a".repeat(53);

    @ParameterizedTest
    @EnumSource(UserStatus.class)
    void mapsAccountStateWithoutAddingPermissions(UserStatus status) {
        UUID id = UUID.randomUUID();
        var principal = new LocalUserPrincipal(id, "test@example.com", HASH, status);
        assertThat(principal.getId()).isEqualTo(id);
        assertThat(principal.getEmail()).isEqualTo("test@example.com");
        assertThat(principal.getUsername()).isEqualTo("test@example.com");
        assertThat(principal.getPassword()).isEqualTo(HASH);
        assertThat(principal.isEnabled()).isEqualTo(status != UserStatus.DELETED);
        assertThat(principal.isAccountNonLocked()).isEqualTo(status != UserStatus.BLOCKED);
        assertThat(principal.isAccountNonExpired()).isTrue();
        assertThat(principal.isCredentialsNonExpired()).isTrue();
        assertThat(principal.getAuthorities()).isEmpty();
    }

    @Test
    void jsonAndToStringDoNotExposeCredentials() {
        var principal = new LocalUserPrincipal(UUID.randomUUID(), "test@example.com", HASH, UserStatus.ACTIVE);
        var mapper = JsonMapper.builder().build();
        String json = mapper.writeValueAsString(principal);
        assertThat(json).doesNotContain(HASH, "password", "passwordHash");
        assertThat(principal.toString()).doesNotContain(HASH, "password");
        assertThat(principal.getPassword()).isEqualTo(HASH);
    }

    @Test
    void credentialErasurePreservesIdentityAndEquality() {
        UUID id = UUID.randomUUID();
        var first = new LocalUserPrincipal(id, "test@example.com", HASH, UserStatus.ACTIVE);
        var sameUser = new LocalUserPrincipal(id, "test@example.com", "$2a$10$" + "b".repeat(53), UserStatus.ACTIVE);
        var otherUser = new LocalUserPrincipal(UUID.randomUUID(), "test@example.com", HASH, UserStatus.ACTIVE);
        var set = new HashSet<LocalUserPrincipal>();
        set.add(first);
        int hashCode = first.hashCode();
        String description = first.toString();
        assertThat(first).isEqualTo(sameUser).isNotEqualTo(otherUser);
        assertThat(first.hashCode()).isEqualTo(sameUser.hashCode());
        first.eraseCredentials();
        first.eraseCredentials();
        assertThat(first.getPassword()).isNull();
        assertThat(first).isEqualTo(sameUser);
        assertThat(first.hashCode()).isEqualTo(hashCode);
        assertThat(set).contains(first, sameUser);
        assertThat(first.toString()).isEqualTo(description);
        assertThat(first.getId()).isEqualTo(id);
        assertThat(first.getEmail()).isEqualTo("test@example.com");
    }
}
