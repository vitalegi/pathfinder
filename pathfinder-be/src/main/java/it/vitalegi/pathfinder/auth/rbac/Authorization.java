package it.vitalegi.pathfinder.auth.rbac;

import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.ws.rs.ForbiddenException;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Permessi dell'utente corrente (RBAC): i gruppi Cognito ({@code cognito:groups}, mappati sui ruoli dell'identità) si
 * traducono in permessi con la configurazione {@link RbacConfig}. L'amministratore ({@link #ADMIN_GROUP}) può tutto.
 */
@ApplicationScoped
public class Authorization {

    /** Gruppo Cognito degli amministratori: ha tutti i permessi, anche quelli aggiunti in futuro. */
    public static final String ADMIN_GROUP = "PATHFINDER_ADMIN";

    private final Map<String, List<Permission>> rbac;
    private final SecurityIdentity identity;

    public Authorization(RbacConfig config, SecurityIdentity identity) {
        this.rbac = Map.copyOf(config.rbac());
        this.identity = identity;
    }

    public Set<Permission> permissions() {
        Set<Permission> result = EnumSet.noneOf(Permission.class);
        if (identity.isAnonymous()) {
            return result;
        }
        for (String group : identity.getRoles()) {
            if (ADMIN_GROUP.equals(group)) {
                result.addAll(Arrays.asList(Permission.values()));
            }
            result.addAll(rbac.getOrDefault(group, List.of()));
        }
        return result;
    }

    public boolean has(Permission permission) {
        return permissions().contains(permission);
    }

    /** @throws ForbiddenException (403) se l'utente non ha il permesso */
    public void require(Permission permission) {
        if (!has(permission)) {
            throw new ForbiddenException("Permesso mancante: " + permission);
        }
    }
}
