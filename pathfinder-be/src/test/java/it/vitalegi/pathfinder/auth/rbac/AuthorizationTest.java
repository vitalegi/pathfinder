package it.vitalegi.pathfinder.auth.rbac;

import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import jakarta.ws.rs.ForbiddenException;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthorizationTest {

    private static final Map<String, List<Permission>> CONFIG = Map.of(
            "READERS", List.of(Permission.VIEW_MEDIA, Permission.DOWNLOAD_MEDIA),
            "OTHERS", List.of(Permission.VIEW_MEDIA));

    private static Authorization authorization(Map<String, List<Permission>> config, String... groups) {
        RbacConfig rbac = () -> config;
        SecurityIdentity identity = QuarkusSecurityIdentity.builder()
                .setPrincipal(new QuarkusPrincipal("u")).addRoles(Set.of(groups)).build();
        return new Authorization(rbac, identity);
    }

    @Test
    void given_aGroupInTheConfiguration_when_askingPermissions_then_onlyItsPermissionsAreGranted() {
        // given
        Authorization authorization = authorization(CONFIG, "READERS");

        // when / then
        assertThat(authorization.permissions())
                .containsExactlyInAnyOrder(Permission.VIEW_MEDIA, Permission.DOWNLOAD_MEDIA);
        assertThat(authorization.has(Permission.EDIT_MEDIA)).isFalse();
    }

    @Test
    void given_severalGroups_when_askingPermissions_then_theyAreTheUnionWithoutDuplicates() {
        // given
        Authorization authorization = authorization(CONFIG, "READERS", "OTHERS");

        // when / then
        assertThat(authorization.permissions())
                .containsExactlyInAnyOrder(Permission.VIEW_MEDIA, Permission.DOWNLOAD_MEDIA);
    }

    @Test
    void given_theAdminGroup_when_askingPermissions_then_everythingIsGrantedEvenIfNotConfigured() {
        // given
        Authorization authorization = authorization(Map.of(), Authorization.ADMIN_GROUP);

        // when / then
        assertThat(authorization.permissions()).containsExactlyInAnyOrder(Permission.values());
    }

    @Test
    void given_aGroupNotInTheConfiguration_when_askingPermissions_then_nothingIsGranted() {
        // given
        Authorization authorization = authorization(CONFIG, "SCONOSCIUTO");

        // when / then
        assertThat(authorization.permissions()).isEmpty();
    }

    @Test
    void given_anAnonymousUser_when_askingPermissions_then_nothingIsGranted() {
        // given
        Authorization authorization = new Authorization(() -> CONFIG,
                QuarkusSecurityIdentity.builder().setAnonymous(true).build());

        // when / then
        assertThat(authorization.permissions()).isEmpty();
    }

    @Test
    void given_missingPermission_when_required_then_forbidden() {
        // given
        Authorization authorization = authorization(CONFIG, "OTHERS");

        // when / then
        assertThatThrownBy(() -> authorization.require(Permission.DOWNLOAD_MEDIA))
                .isInstanceOf(ForbiddenException.class);
        assertThatCode(() -> authorization.require(Permission.VIEW_MEDIA)).doesNotThrowAnyException();
    }
}
